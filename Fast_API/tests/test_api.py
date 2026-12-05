from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.main import MOVIES_CSV,app

pytestmark = pytest.mark.skipif(not Path(MOVIES_CSV).exists(),reason = "movie CSV not in data/")

DARK_KNIGHT = 155

@pytest.fixture(scope = "module")
def client():
    with TestClient(app) as c:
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