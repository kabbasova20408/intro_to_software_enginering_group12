import asyncio
import json

import httpx
from fastapi.testclient import TestClient

from app.gemini import GeminiExplainer
from app.main import app
from db_loader import load_movies
from app.recommender import Recommender

REC = {"id": 1, "title": "A", "genres": ["Action"]}
LIKED = {"id": 2, "title": "B", "genres": ["Drama"]}

def make(handler, monkeypatch):
    monkeypatch.setenv("GEMINI_API_KEY", "test")
    g = GeminiExplainer()
    g._client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
    return g

def ok(items):
    return httpx.Response(200, json={"candidates": [{"content": {"parts": [{"text": json.dumps(items)}]}}]})

def test_success_then_cache(monkeypatch):
    calls = []

    def handler(req):
        calls.append(1)
        return ok([{"id": 1, "explanation": "Both are exciting."}])

    g = make(handler, monkeypatch)

    async def run():
        first = await g.explain([(REC, LIKED)])
        second = await g.explain([(REC, LIKED)])
        return first, second

    first, second = asyncio.run(run())
    assert first == second == {1: "Both are exciting."}
    assert len(calls) == 1

def test_rate_limit_falls_back(monkeypatch):
    g = make(lambda req: httpx.Response(429), monkeypatch)
    assert asyncio.run(g.explain([(REC, LIKED)])) == {}
    assert g.status()["failures"] == 1 and g.status()["last_error"] == "HTTP 429"

def test_bad_json_falls_back(monkeypatch):
    bad = httpx.Response(200, json={"candidates": [{"content": {"parts": [{"text": "not json"}]}}]})
    g = make(lambda req: bad, monkeypatch)
    assert asyncio.run(g.explain([(REC, LIKED)])) == {}

def test_unrequested_id_rejected(monkeypatch):
    g = make(lambda req: ok([{"id": 99, "explanation": "Wrong movie."}]), monkeypatch)
    assert asyncio.run(g.explain([(REC, LIKED)])) == {}

def test_too_long_sentence_rejected(monkeypatch):
    g = make(lambda req: ok([{"id": 1, "explanation": "word " * 60}]), monkeypatch)
    assert asyncio.run(g.explain([(REC, LIKED)])) == {}

def test_failure_rate_needs_minimum_calls(monkeypatch):
    g = make(lambda req: httpx.Response(429), monkeypatch)

    async def run(n):
        for i in range(n):
            await g.explain([({"id": 100 + i, "title": "X", "genres": []}, LIKED)])

    asyncio.run(run(1))
    assert g.status()["failure_rate_10m"] is None
    asyncio.run(run(5))
    assert g.status()["failure_rate_10m"] == 1.0


def test_5xx_is_counted(monkeypatch):
    with TestClient(app, raise_server_exceptions=False) as c:

        model = Recommender(load_movies())

        monkeypatch.setattr(app.state, "model", model)

        monkeypatch.setattr(
            app.state.model,
            "recommend",
            lambda *a, **k: 1 / 0
        )

        before = c.get("/stats").json()["errors_5xx_last_5m"]

        assert c.post(
            "/recommend",
            json={"items": []}
        ).status_code == 500

        assert c.get("/stats").json()["errors_5xx_last_5m"] == before + 1
