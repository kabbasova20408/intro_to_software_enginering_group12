from __future__ import annotations

import os,asyncio,time
from collections import deque
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Literal

from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException, Query, Request
from fastapi.concurrency import run_in_threadpool
from pydantic import BaseModel,Field

from .gemini import GeminiExplainer
from .recommender import MovieNotFound, Recommender

load_dotenv()

DATA_DIR = Path(os.getenv("DATA_DIR", Path(__file__).resolve().parent.parent / "data"))
MOVIES_CSV = DATA_DIR / "tmdb_5000_movies.csv"
MAX_EXPLAINED=5
DEMO_DELAY_MS = int(os.getenv("DEMO_DELAY_MS","0"))


class Movie(BaseModel):
    id: int
    title: str
    year: int |None = None
    genres: list[str] =[]
    vote_average:float| None=None

class ScoredMovie(Movie):
    score: float

class Recommendation(ScoredMovie):
    based_on:Movie |None = None
    explanation: str |None= None

class RatedMovie(BaseModel):
    movie_id: int
    rating: int |None = Field(None,ge=1,le=5)

class RecommendRequest(BaseModel):
    items: list[RatedMovie] = Field(default_factory=list,max_length=300)
    limit: int =Field(10,ge=1,le=50)
    explain: bool = False

class RecommendResponse(BaseModel):
    strategy: str
    items:list[Recommendation]


class Window:
    def __init__(self,maxlen:int =5000)->None:
        self.events: deque[tuple[float,float]] = deque(maxlen=maxlen)

    def add(self,value:float=1.0)->None:
        self.events.append((time.time(),value))

    def last(self,seconds:int) ->list[float]:
        cutoff = time.time()-seconds
        return [v for t,v in self.events if t>=cutoff]

class Stats:
    def __init__(self) ->None:
        self.errors_5xx = Window()
        self.recommend_ms = Window()
        self.recommend_total = Window()
        self.recommend_popular= Window()

stats=Stats()

@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.model = Recommender(MOVIES_CSV)
    app.state.gemini= GeminiExplainer()
    yield
    await app.state.gemini.close()

app = FastAPI(title="CineMatch AI Service",version ="1.0.0",lifespan = lifespan)

@app.middleware("http")
async def count_errors(request:Request,call_next):
    status = 500
    try:
        response= await call_next(request)
        status = response.status_code
        return response
    finally:
        if status>=500:
            stats.errors_5xx.add()

@app.get("/health", tags= ["monitoring"])
def health(request: Request):
    return {"status": "ok","movies": request.app.state.model.size}

@app.get("/stats",tags=["monitoring"])
def get_stats(request:Request):
    lat = stats.recommend_ms.last(300)
    total_24h = len(stats.recommend_total.last(86400))
    popular_24h = len(stats.recommend_popular.last(86400))
    return{
        "errors_5xx_last_5m": len(stats.errors_5xx.last(300)),
        "recommend_requests_last_5m": len(lat),
        "recommend_latency_ms_avg_5m": round(sum(lat) / len(lat), 1) if lat else None,
        "recommend_popular_share_24h": round(popular_24h / total_24h, 3) if total_24h else None,
        "gemini": request.app.state.gemini.status(),
    }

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

@app.post("/recommend",response_model=RecommendResponse,tags=["recommendations"])
async def recommend(request:Request,body: RecommendRequest):
    started = time.perf_counter()
    pairs_in = [(i.movie_id, i.rating) for i in body.items]
    result = await run_in_threadpool(request.app.state.model.recommend, pairs_in, body.limit)
    if DEMO_DELAY_MS:
        await asyncio.sleep(DEMO_DELAY_MS / 1000)
    stats.recommend_ms.add((time.perf_counter() - started) * 1000)
    stats.recommend_total.add()
    items = result["items"]
    if result["strategy"] == "popular":
        stats.recommend_popular.add()

    explained: dict[int, str] = {}
    if body.explain and result["strategy"] == "content":
        pairs = [(r, r["based_on"]) for r in items[:MAX_EXPLAINED] if r.get("based_on")]
        explained = await request.app.state.gemini.explain(pairs)
    for item in items:
        item["explanation"] = explained.get(item["id"])

    return {"strategy": result["strategy"], "items": items}
