from __future__ import annotations

import json
from pathlib import Path
from typing import Any

import numpy as np
import pandas as pd
from sklearn.feature_extraction.text import CountVectorizer, TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity, linear_kernel

class MovieNotFound(KeyError):
    pass

def parse_list(cell: Any) -> list:
    if not isinstance(cell, str) or not cell:
        return []
    try:
        value = json.loads(cell)
    except ValueError:
        return []
    return value if isinstance(value, list) else []

def get_list(x: list) -> list:
    names = [i["name"] for i in x if isinstance(i, dict) and "name" in i]
    return names[:3]

def clean_data(x):
    if isinstance(x, list):
        return [str.lower(i.replace(" ", "")) for i in x]
    if isinstance(x, str):
        return str.lower(x.replace(" ", ""))
    return ""

def create_soup(x) -> str:
    return " ".join(x["keywords"]) + " " + " ".join(x["genres"])

def weighted_rating(vote_count, vote_avg, min_votes, mean_rating):
    return (vote_count / (vote_count + min_votes)) * vote_avg + (min_votes / (min_votes + vote_count)) * mean_rating

class Recommender:
    def __init__(self,movies_csv: Path) -> None:
        df2 = pd.read_csv(movies_csv)
        df2 = df2.drop_duplicates(subset='id').reset_index(drop=True)

        parsed = {f: df2[f].apply(parse_list) for f in ("keywords","genres")}
        genres_full = parsed["genres"].apply(lambda g: [i["name"] for i in g if isinstance(i,dict) and "name" in i])
        for feature in ("keywords","genres"):
            df2[feature] = parsed[feature].apply(get_list)
            df2[feature]= df2[feature].apply(clean_data)
        df2["soup"] = df2.apply(create_soup,axis=1)

        df2["overview"]= df2["overview"].fillna("")
        self._tfidf = TfidfVectorizer(stop_words="english")
        self._tfidf_matrix = self._tfidf.fit_transform(df2["overview"])

        self._count = CountVectorizer(stop_words="english")
        self._count_matrix = self._count.fit_transform(df2["soup"])
        years = pd.to_datetime(df2["release_date"],errors="coerce").dt.year
        self._meta = [
            {
                "id": int(movie_id),
                "title": title,
                "year": None if pd.isna(year) else int(year),
                "genres": genres,
                "vote_average" : None if pd.isna(vote) else float(vote),
            }
            for movie_id,title,year,genres,vote in zip(
                df2["id"],df2["title"],years,genres_full,df2["vote_average"]
            )
        ]
        self._row_by_id = {m["id"]: i for i,m in enumerate(self._meta)}

        c=df2["vote_average"].mean()
        m = df2["vote_count"].quantile(0.9)
        rating = weighted_rating(df2["vote_count"],df2["vote_average"],m,c)
        self._rating_score = rating.where(df2["vote_count"]>=m,-1).to_numpy()
        self._popularity_score = df2["popularity"].fillna(0).to_numpy()

    def _index(self,movie_id: int) ->int:
        try:
            return self._row_by_id[movie_id]
        except KeyError:
            raise MovieNotFound(movie_id) from None
        
    def _top(self,scores: np.ndarray, limit: int) -> list[dict]:
        limit = min(limit,len(scores))
        best = np.argpartition(-scores,limit-1)[:limit]
        best = best[np.argsort(-scores[best])]
        return [{**self._meta[i],"score":round(float(scores[i]),4)} for i in best if scores[i]>0]

    @property
    def size(self) ->int:
        return len(self._meta)

    @property
    def n_features(self) ->int:
        return int(self._count_matrix.shape[1])
    
    def get(self,movie_id:int)->dict:
        return self._meta[self._index(movie_id)]

    def popular(self,limit: int=10,sort:str="popularity") -> list[dict]:
        scores = self._rating_score if sort=="rating" else self._popularity_score
        return self._top(scores.copy(),limit)

    def similar(self,movie_id:int, limit:int =10)->list[dict]:
        i = self._index(movie_id)
        scores = cosine_similarity(self._count_matrix[i], self._count_matrix).ravel()
        scores[i] = -1
        return self._top(scores,limit)

    def recommend(self,items:list[tuple[int,int|None]],limit:int=10)->dict:
        seen: set[int] = set()
        unknown :list[int] = []
        weight_of: dict[int,float]={}
        rated: set[int] =set()

        for movie_id,rating in items:
            row= self._row_by_id.get(movie_id)
            if row is None:
                unknown.append(movie_id)
                continue
            seen.add(row)
            if rating is None:
                if row not in rated:
                    weight_of[row]=1.0
            else:
                weight_of[row]=(rating-2)/3 if rating>=3 else 0.0
                rated.add(row)
        liked_rows = [r for r,w in weight_of.items() if w>0]
        weights =[weight_of[r] for r in liked_rows]

        if not liked_rows:
            scores = self._rating_score.copy()
            scores[list(seen)] = -1
            return {"strategy": "popular", "items": self._top(scores, limit), "unknown_ids": unknown}

        sims = cosine_similarity(self._count_matrix[liked_rows],self._count_matrix)
        w = np.asarray(weights)
        scores = np.zeros(sims.shape[1])
        for i in range(len(weights)):
            scores += weights[i] * sims[i]
        scores /= sum(weights)
        scores[list(seen)] = -1
        results = self._top(scores,limit)

        for result in results:
            closest = int(sims[:,self._row_by_id[result["id"]]].argmax())
            result["based_on"]=self._meta[liked_rows[closest]]
        return {"strategy": "content","items": results,"unknown_ids":unknown}

    def search(self,query:str,limit: int=10)->list[dict]:
        query_vec = self._tfidf.transform([query])
        if query_vec.nnz == 0:
            return []
        scores = linear_kernel(query_vec,self._tfidf_matrix).ravel()
        return self._top(scores,limit)