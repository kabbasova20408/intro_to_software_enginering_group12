
from __future__ import annotations

from typing import Any

import numpy as np
import pandas as pd

from sklearn.feature_extraction.text import CountVectorizer, TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity, linear_kernel


class MovieNotFound(KeyError):
    pass


def clean_data(x: list[str]) -> list[str]:
    return [
        value.lower().replace(" ", "")
        for value in x
        if isinstance(value, str)
    ]


def create_soup(x) -> str:
    return " ".join(x["keywords"]) + " " + " ".join(x["genres"])


def weighted_rating(vote_count, vote_avg, min_votes, mean_rating):
    return (
        (vote_count / (vote_count + min_votes)) * vote_avg
        + (min_votes / (min_votes + vote_count)) * mean_rating
    )


class Recommender:

    def __init__(self, movies: list[dict[str, Any]]) -> None:
        self.replace_movies(movies)

    def replace_movies(self, movies: list[dict[str, Any]]) -> None:

        if not movies:
            raise ValueError("The movie catalogue cannot be empty.")

        df = pd.DataFrame.from_records(movies)

        required_fields = {
            "id",
            "title",
            "overview",
            "genres",
            "keywords",
            "vote_average",
            "vote_count",
            "popularity",
        }

        missing = required_fields - set(df.columns)

        if missing:
            raise ValueError(
                f"Movie catalogue is missing fields: {sorted(missing)}"
            )

        # Remove duplicate movies.
        df = df.drop_duplicates(subset="id").reset_index(drop=True)

        # Normalize genre and keyword lists received from Java.
        for field in ("genres", "keywords"):
            df[field] = df[field].apply(
                lambda values: values
                if isinstance(values, list)
                else []
            )

        genres_full = df["genres"].apply(
            lambda values: [
                str(value) for value in values
                if value is not None
            ]
        )

        # Prepare text features.
        df["genres"] = df["genres"].apply(clean_data)
        df["keywords"] = df["keywords"].apply(clean_data)

        df["soup"] = df.apply(create_soup, axis=1)

        df["overview"] = df["overview"].fillna("").astype(str)

        # Prepare numeric fields.
        for field in ("vote_average", "vote_count", "popularity"):
            df[field] = pd.to_numeric(
                df[field], errors="coerce"
            )

        df["vote_average"] = df["vote_average"].fillna(0)
        df["vote_count"] = df["vote_count"].fillna(0)
        df["popularity"] = df["popularity"].fillna(0)

        # Build the overview TF-IDF matrix.
        self._tfidf = TfidfVectorizer(stop_words="english")

        self._tfidf_matrix = self._tfidf.fit_transform(
            df["overview"]
        )

        # Build the genre and keyword CountVectorizer matrix.
        self._count = CountVectorizer(stop_words="english")

        self._count_matrix = self._count.fit_transform(
            df["soup"]
        )

        # Build movie metadata.
        if "year" in df.columns:
            years = pd.to_numeric(
                df["year"], errors="coerce"
            )
        else:
            release_dates = df.get(
                "release_date",
                pd.Series([None] * len(df))
            )

            years = pd.to_datetime(
                release_dates, errors="coerce"
            ).dt.year

        self._meta = [
            {
                "id": int(movie_id),
                "title": title,
                "year": None if pd.isna(year) else int(year),
                "genres": genres,
                "vote_average": (
                    None if pd.isna(vote) else float(vote)
                ),
            }
            for movie_id, title, year, genres, vote in zip(
                df["id"],
                df["title"],
                years,
                genres_full,
                df["vote_average"],
            )
        ]

        self._row_by_id = {
            movie["id"]: index
            for index, movie in enumerate(self._meta)
        }

        # Calculate weighted movie ratings.
        mean_rating = df["vote_average"].mean()
        min_votes = df["vote_count"].quantile(0.9)

        if min_votes > 0:
            rating = weighted_rating(
                df["vote_count"],
                df["vote_average"],
                min_votes,
                mean_rating,
            )

            self._rating_score = rating.where(
                df["vote_count"] >= min_votes,
                -1
            ).to_numpy()
        else:
            self._rating_score = np.zeros(len(df))

        self._popularity_score = df[
            "popularity"
        ].to_numpy()

    def _index(self, movie_id: int) -> int:
        try:
            return self._row_by_id[movie_id]
        except KeyError:
            raise MovieNotFound(movie_id) from None

    def _top(self, scores: np.ndarray, limit: int) -> list[dict]:
        limit = min(limit, len(scores))

        if limit == 0:
            return []

        best = np.argpartition(-scores, limit - 1)[:limit]
        best = best[np.argsort(-scores[best])]

        return [
            {
                **self._meta[index],
                "score": round(float(scores[index]), 4),
            }
            for index in best
            if scores[index] > 0
        ]

    @property
    def size(self) -> int:
        return len(self._meta)

    @property
    def n_features(self) -> int:
        return int(self._count_matrix.shape[1])

    def get(self, movie_id: int) -> dict:
        return self._meta[self._index(movie_id)]

    def popular(
        self,
        limit: int = 10,
        sort: str = "popularity"
    ) -> list[dict]:

        scores = (
            self._rating_score
            if sort == "rating"
            else self._popularity_score
        )

        return self._top(scores.copy(), limit)

    def similar(
        self,
        movie_id: int,
        limit: int = 10
    ) -> list[dict]:

        index = self._index(movie_id)

        scores = cosine_similarity(
            self._count_matrix[index],
            self._count_matrix
        ).ravel()

        scores[index] = -1

        return self._top(scores, limit)

    def recommend(
        self,
        items: list[tuple[int, int | None]],
        limit: int = 10
    ) -> dict:

        seen: set[int] = set()
        unknown: list[int] = []
        weight_of: dict[int, float] = {}
        rated: set[int] = set()

        for movie_id, rating in items:

            row = self._row_by_id.get(movie_id)

            if row is None:
                unknown.append(movie_id)
                continue

            seen.add(row)

            if rating is None:
                if row not in rated:
                    weight_of[row] = 1.0

            else:
                weight_of[row] = (
                    (rating - 2) / 3 if rating >= 3 else 0.0
                )

                rated.add(row)

        liked_rows = [
            row for row, weight in weight_of.items()
            if weight > 0
        ]

        weights = [
            weight_of[row] for row in liked_rows
        ]

        if not liked_rows:

            scores = self._rating_score.copy()
            scores[list(seen)] = -1

            return {
                "strategy": "popular",
                "items": self._top(scores, limit),
                "unknown_ids": unknown,
            }

        similarities = cosine_similarity(
            self._count_matrix[liked_rows],
            self._count_matrix,
        )

        weights_array = np.asarray(weights)
        scores = np.zeros(similarities.shape[1])

        for index in range(len(weights)):
            scores += weights_array[index] * similarities[index]

        scores /= sum(weights)
        scores[list(seen)] = -1

        results = self._top(scores, limit)

        for result in results:

            closest = int(
                similarities[
                    :,
                    self._row_by_id[result["id"]]
                ].argmax()
            )

            result["based_on"] = self._meta[
                liked_rows[closest]
            ]

        return {
            "strategy": "content",
            "items": results,
            "unknown_ids": unknown,
        }

    def search(
        self,
        query: str,
        limit: int = 10
    ) -> list[dict]:

        query_vector = self._tfidf.transform([query])

        if query_vector.nnz == 0:
            return []

        scores = linear_kernel(
            query_vector,
            self._tfidf_matrix
        ).ravel()

        return self._top(scores, limit)
