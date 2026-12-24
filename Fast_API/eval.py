import statistics
import time

from db_loader import load_movies
from app.recommender import Recommender

rec = Recommender(load_movies())
by_title = {m["title"].lower(): m["id"] for m in rec._meta}


def mid(title):
    return by_title.get(title.lower())

SIMILAR = [
    ("The Dark Knight", "The Dark Knight Rises"),
    ("The Dark Knight Rises", "Batman Begins"),
    ("Toy Story", "Toy Story 2"),
    ("Toy Story 2", "Toy Story 3"),
    ("The Matrix", "The Matrix Reloaded"),
    ("The Matrix Reloaded", "The Matrix Revolutions"),
    ("Spider-Man", "Spider-Man 2"),
    ("Spider-Man 2", "Spider-Man 3"),
    ("Iron Man", "Iron Man 2"),
    ("Iron Man 2", "Iron Man 3"),
    ("The Lord of the Rings: The Fellowship of the Ring", "The Lord of the Rings: The Two Towers"),
    ("The Lord of the Rings: The Two Towers", "The Lord of the Rings: The Return of the King"),
]

SEARCH = [
    ("a space adventure with a robot", "wall"),
    ("a young wizard goes to a magic school", "harry potter"),
    ("a shark terrorizes a beach town", "jaws"),
    ("toys come to life when humans leave", "toy story"),
    ("dinosaurs escape in a theme park", "jurassic park"),
]


def report(name, hits, n):
    print(f"{name}: {hits}/{n} = {hits / n:.0%}")


hits = n = 0
for a, b in SIMILAR:
    ia, ib = mid(a), mid(b)
    if ia is None or ib is None:
        print("skip (not in dataset):", a, "/", b)
        continue
    n += 1
    found = ib in [m["id"] for m in rec.similar(ia, 10)]
    hits += found
    print(("  hit  " if found else "  miss ") + f"{a} -> {b}")
report("similar hit@10", hits, n)

hits = 0
for q, word in SEARCH:
    titles = [m["title"] for m in rec.search(q, 5)]
    found = any(word in t.lower() for t in titles)
    hits += found
    print(("  hit  " if found else "  miss ") + f"{q!r} -> {titles}")
report("search hit@5", hits, len(SEARCH))

profile = [(mid("The Dark Knight"), 5), (mid("Toy Story"), 4), (mid("The Matrix"), None)]
times = []
for _ in range(100):
    t = time.perf_counter()
    rec.recommend(profile, 10)
    times.append((time.perf_counter() - t) * 1000)
q = statistics.quantiles(times, n=20)
print(f"recommend latency (100 runs): p50={statistics.median(times):.1f} ms, p95={q[18]:.1f} ms")