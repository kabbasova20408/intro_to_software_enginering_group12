from __future__ import annotations

import json
import logging
import os
import time
from collections import deque

import httpx

log = logging.getLogger("cinematch.gemini")

API_URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
CACHE_LIMIT = 2000
MAX_WORDS = 30      
MAX_CHARS = 250
MIN_CALLS_FOR_RATE = 5

class GeminiExplainer:
    def __init__(self)->None:
        self.api_key = os.getenv("GEMINI_API_KEY","").strip()
        self.model = os.getenv("GEMINI_MODEL","gemini-3.5-flash-lite")
        self.timeout= float(os.getenv("GEMINI_TIMEOUT_SECONDS","3"))
        self._cache : dict[tuple[int,int],str] = {}
        self._client: httpx.AsyncClient | None = None

        self.calls = 0
        self.failures = 0
        self.consecutive_failures = 0
        self.last_error: str | None = None
        self.last_success_at: float | None = None
        self._events: deque[tuple[float, bool, float]] = deque(maxlen=2000)

    @property
    def enabled(self)->bool:
        return bool(self.api_key)

    async def close(self) -> None:
        if self._client is not None:
            await self._client.aclose()

    async def explain(self, pairs: list[tuple[dict, dict]]) -> dict[int, str]:
        if not self.enabled or not pairs:
            return {}

        result: dict[int, str] = {}
        missing: list[tuple[dict, dict]] = []
        for rec, liked in pairs:
            cached = self._cache.get((rec["id"], liked["id"]))
            if cached:
                result[rec["id"]] = cached
            else:
                missing.append((rec, liked))
        if not missing:
            return result

        fresh = await self._call(missing)
        for rec, liked in missing:
            text = fresh.get(rec["id"])
            if text:
                result[rec["id"]] = text
                if len(self._cache) >= CACHE_LIMIT:
                    self._cache.pop(next(iter(self._cache)))
                self._cache[(rec["id"], liked["id"])] = text
        return result

    async def _call(self,pairs: list[tuple[dict,dict]]) ->dict[int,str]:
        lines = [
            f'- id {rec["id"]}: recommended "{rec["title"]}" ({", ".join(rec["genres"]) or "no genres"}); '
            f'the user liked "{liked["title"]}" ({", ".join(liked["genres"]) or "no genres"})'
            for rec, liked in pairs
        ]

        prompt = ("For each item, write ONE friendly sentence (max 25 words) explaining why someone "
            "who liked the second movie might enjoy the first. Use only the titles and genres given. "
            'Reply with JSON only: [{"id": <number>, "explanation": "<sentence>"}].\n' + "\n".join(lines))
        body = {
            "contents": [{"parts": [{"text": prompt}]}],
            "generationConfig": {"responseMimeType": "application/json", "temperature": 0.7},
        }

        self.calls += 1
        started = time.perf_counter()
        try:
            if self._client is None:
                self._client = httpx.AsyncClient(timeout=self.timeout)
            response = await self._client.post(
                API_URL.format(model=self.model),
                headers={"x-goog-api-key": self.api_key},
                json=body,
            )
            response.raise_for_status()
            text = response.json()["candidates"][0]["content"]["parts"][0]["text"]
            wanted = {rec["id"] for rec, _ in pairs}
            parsed: dict[int, str] = {}
            for item in json.loads(text):
                rid = int(item["id"])
                sentence = " ".join(str(item["explanation"]).split())
                if rid in wanted and 0 < len(sentence.split()) <= MAX_WORDS and len(sentence) <= MAX_CHARS:
                    parsed[rid] = sentence
            if not parsed:
                raise ValueError("no valid explanations")
        except httpx.HTTPStatusError as exc:  
            self._record_failure(f"HTTP {exc.response.status_code}", started)
            return {}
        except Exception as exc:  
            self._record_failure(type(exc).__name__, started)
            return {}
        self.consecutive_failures = 0
        self.last_success_at = time.time()
        self._events.append((time.time(), True, (time.perf_counter() - started) * 1000))
        return parsed
    
    def _record_failure(self, reason: str, started: float) -> None:
        self.failures += 1
        self.consecutive_failures += 1
        self.last_error = reason
        self._events.append((time.time(), False, (time.perf_counter() - started) * 1000))
        log.warning("Gemini call failed: %s", reason)

    def status(self) -> dict:
        cutoff = time.time() - 600
        recent = [(ok, ms) for t, ok, ms in self._events if t >= cutoff]
        calls_10m = len(recent)
        failures_10m = sum(1 for ok, _ in recent if not ok)
        return {
            "enabled": self.enabled,
            "model": self.model if self.enabled else None,
            "calls": self.calls,
            "failures": self.failures,
            "consecutive_failures": self.consecutive_failures,
            "calls_10m": calls_10m,
            "failures_10m": failures_10m,
            "failure_rate_10m": round(failures_10m / calls_10m, 3) if calls_10m >= MIN_CALLS_FOR_RATE else None,
            "latency_ms_avg_10m": round(sum(ms for _, ms in recent) / calls_10m, 1) if calls_10m else None,
            "last_error": self.last_error,
            "last_success_at": self.last_success_at,
        }