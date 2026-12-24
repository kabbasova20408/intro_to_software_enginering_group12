import os

import psycopg
from psycopg.rows import dict_row
from dotenv import load_dotenv

load_dotenv()

QUERY = """
SELECT m.id, m.title, m.overview, m.year,
       m.vote_average::float AS vote_average, m.vote_count,
       m.popularity::float AS popularity,
       ARRAY(SELECT g.name FROM movie_genres mg JOIN genres g ON g.id = mg.genre_id
             WHERE mg.movie_id = m.id ORDER BY g.id) AS genres,
       ARRAY(SELECT k.name FROM movie_keywords mk JOIN keywords k ON k.id = mk.keyword_id
             WHERE mk.movie_id = m.id ORDER BY k.id) AS keywords
FROM movies m
ORDER BY m.id
"""


def load_movies() -> list[dict]:
    url = os.getenv("DB_URL", "jdbc:postgresql://localhost:5432/cinematch")
    with psycopg.connect(
        url.removeprefix("jdbc:"),
        user=os.getenv("DB_USERNAME", "postgres"),
        password=os.getenv("DB_PASSWORD"),
        row_factory=dict_row,
    ) as connection:
        movies = connection.execute(QUERY).fetchall()
    if not movies:
        raise SystemExit("The movies table is empty. Run the backend once to import the data.")
    return movies
