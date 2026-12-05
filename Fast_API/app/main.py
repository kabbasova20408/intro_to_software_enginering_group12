from __future__ import annotations

import os
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Literal

from fastapi import FastAPI, HTTPException, Query, Request
from pydantic import BaseModel

from .recommender import MovieNotFound, Recommender

DATA_DIR = Path(os.getenv("DATA_DIR", Path(__file__).resolve().parent.parent / "data"))
MOVIES_CSV = DATA_DIR / "tmdb_5000_movies.csv"

class Movie(BaseModel):
    id: int
    title: str
    year: int |None = None
    genres: list[str] =[]
    vote_average:float| None=None

class ScoredMovie(Movie):
    score: float

@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.model = Recommender(MOVIES_CSV)
    yield

app = FastAPI(title="CineMatch AI Service",version ="1.0.0",lifespan = lifespan)

@app.get("/health", tags= ["monitoring"])
def health(request: Request):
    return {"status": "ok","movies": request.app.state.model.size}

@app.get("/popular",tags=["recommendations"])
def popular(request:Request,limit: int = Query(10,ge=1,le=50),
            sort:Literal["popularity","rating"] =Query("popularity",description="TMDB popularity, or IMDB weighted rating")
)-> dict[str,list[ScoredMovie]]:
    return {"items": request.app.state.model.popular(limit,sort)}

@app.get("/movies/{movie_id}/similar", tags= ["recommendations"])
def similar(request:Request,movie_id:int,limit:int = Query(10,ge=1,le=50))->dict[str,list[ScoredMovie]]:
    try:
        return {"items":request.app.state.model.similar(movie_id,limit)}
    except MovieNotFound:
        raise HTTPException(404,f"Movie {movie_id} not found")

@app.get("/search", tags = ["recommendations"])
def search(request:Request,q:str=Query(...,min_length = 3, max_length =300),
           limit:int = Query(10,ge=1,le=50)) -> dict[str,list[ScoredMovie]]:
    return {"items": request.app.state.model.search(q,limit)}