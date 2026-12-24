from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.recommender import Recommender
from db_loader import load_movies

AVATAR,DARK_KNIGHT = 19995,155

@pytest.fixture(scope="module")
def client():
    with TestClient(app) as c:
        c.app.state.model = Recommender(load_movies())
        yield c
        
def test_health(client):
    r = client.get("/health")
    assert r.status_code == 200 and r.json()["status"]=="ok"

def test_popular(client):
    for sort in ("popularity","rating"):
        items = client.get("/popular",params = {"limit":3,"sort":sort}).json()["items"]
        assert len(items) ==3
    assert client.get("/popular",params = {"sort":"x"}).status_code==422

def test_similar(client):
    r= client.get(f"/movies/{DARK_KNIGHT}/similar",params = {"limit":5})
    items = r.json()["items"]
    assert r.status_code ==200 and len(items)==5
    assert DARK_KNIGHT not in [m["id"] for m in items]

def test_similar_unknown_movie(client):
    assert client.get("/movies/1/similar").status_code==404

def test_search(client):
    r=client.get("/search",params ={"q":"a space adventure with a robot"})
    assert r.status_code ==200 and r.json()["items"]

def test_search_unknown(client):
    assert client.get("/search",params={"q":"zzzxqv qqqwww"}).json()["items"]==[]

def test_recommend_content(client):
    body = {"items": [{"movie_id": DARK_KNIGHT, "rating": 5}, {"movie_id": AVATAR, "rating": 1}], "limit": 5}
    r = client.post("/recommend", json=body).json()
    ids = [m["id"] for m in r["items"]]
    assert r["strategy"] == "content" and len(ids) == 5
    assert DARK_KNIGHT not in ids and AVATAR not in ids  
    assert r["items"][0]["based_on"]["id"] == DARK_KNIGHT
    assert r["items"][0]["explanation"] is None

def test_recommend_new_user_gets_popular(client):
    r = client.post("/recommend", json={"items": []}).json()
    assert r["strategy"] == "popular" and r["items"]

def test_recommend_validation(client):
    assert client.post("/recommend", json={"items": [{"movie_id": AVATAR, "rating": 9}]}).status_code == 422

def test_recommend_duplicate_movie_counts_once(client):
    one = {"items": [{"movie_id": DARK_KNIGHT, "rating": 5}], "limit": 5}
    dup = {"items": [{"movie_id": DARK_KNIGHT, "rating": 5}, {"movie_id": DARK_KNIGHT}], "limit": 5}
    a = client.post("/recommend", json=one).json()["items"]
    b = client.post("/recommend", json=dup).json()["items"]
    assert [m["id"] for m in a] == [m["id"] for m in b]

def test_low_rating_beats_list_entry(client):
    body = {"items": [{"movie_id": AVATAR, "rating": 1}, {"movie_id": AVATAR}], "limit": 5}
    r = client.post("/recommend", json=body).json()
    assert r["strategy"] == "popular"

def test_stats(client):
    client.post("/recommend", json={"items": []})
    s = client.get("/stats").json()
    assert isinstance(s["errors_5xx_last_5m"], int)
    assert s["recommend_latency_ms_avg_5m"] is not None
    assert s["recommend_popular_share_24h"] is not None
    assert s["gemini"]["enabled"] in (True, False)
    assert "failure_rate_10m" in s["gemini"]