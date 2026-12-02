"""Build data/movies.csv from the raw TMDB 5000 dataset.

Usage: python scripts/prepare_dataset.py
Expects data/tmdb_5000_movies.csv (see README for the download link) and
TMDB_API_KEY in .env for the posters.
"""
import json
import os
import time
import urllib.error
import urllib.request
from pathlib import Path

import pandas as pd
from dotenv import load_dotenv

DATA_DIR = Path(__file__).resolve().parent.parent / "data"
RAW_FILE = DATA_DIR / "tmdb_5000_movies.csv"
OUT_FILE = DATA_DIR / "movies.csv"
# poster_path per movie id, so running the script again doesn't ask TMDB again
POSTERS_FILE = DATA_DIR / "posters.csv"
TMDB_MOVIE_URL = "https://api.themoviedb.org/3/movie/{id}?api_key={key}"

# Shorter overviews ("The 8th installment in the Khiladi series.") say nothing
# about the movie's mood, so they only add noise to retrieval.
MIN_OVERVIEW_WORDS = 10

COLUMNS = [
    "id", "title", "year", "overview", "tagline", "genres", "keywords",
    "runtime", "vote_average", "vote_count", "original_language", "poster_path",
]


def names(json_list: str) -> str:
    """'[{"id": 28, "name": "Action"}, ...]' -> 'Action|...'"""
    return "|".join(item["name"] for item in json.loads(json_list))


def fetch_poster_path(movie_id: int, key: str) -> str:
    """'' when TMDB has no poster or no longer knows the movie."""
    url = TMDB_MOVIE_URL.format(id=movie_id, key=key)
    for attempt in range(3):
        try:
            with urllib.request.urlopen(url, timeout=10) as response:
                return json.load(response).get("poster_path") or ""
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return ""
            if e.code != 429 or attempt == 2:
                raise
            time.sleep(int(e.headers.get("Retry-After", "2")))
    return ""


def poster_paths(ids: list[int]) -> dict[int, str]:
    cached: dict[int, str] = {}
    if POSTERS_FILE.exists():
        posters = pd.read_csv(POSTERS_FILE, keep_default_na=False)
        cached = dict(zip(posters["id"], posters["poster_path"]))

    missing = [movie_id for movie_id in ids if movie_id not in cached]
    if missing:
        key = os.getenv("TMDB_API_KEY")
        if not key:
            raise SystemExit(f"TMDB_API_KEY is not set and {len(missing)} posters are missing")
        print(f"Fetching {len(missing)} posters from TMDB...")
        try:
            for i, movie_id in enumerate(missing, 1):
                cached[movie_id] = fetch_poster_path(movie_id, key)
                if i % 500 == 0:
                    print(f"  {i}/{len(missing)}")
        finally:
            # Keep what was fetched even if a request fails halfway
            pd.DataFrame({"id": list(cached), "poster_path": list(cached.values())}) \
                .sort_values("id").to_csv(POSTERS_FILE, index=False)
    return cached


def main() -> None:
    load_dotenv(DATA_DIR.parent / ".env")

    df = pd.read_csv(RAW_FILE)
    total = len(df)

    df["overview"] = df["overview"].fillna("").str.strip()
    df = df[df["status"] == "Released"]
    df = df[df["overview"].str.split().str.len() >= MIN_OVERVIEW_WORDS]

    df["genres"] = df["genres"].map(names)
    df["keywords"] = df["keywords"].map(names)
    df["year"] = pd.to_datetime(df["release_date"], errors="coerce").dt.year.astype("Int64")
    # TMDB uses 0 for unknown runtime
    df["runtime"] = df["runtime"].where(df["runtime"] > 0).astype("Int64")
    df["tagline"] = df["tagline"].fillna("").str.strip()
    df["poster_path"] = df["id"].map(poster_paths(df["id"].tolist()))

    df = df[COLUMNS].sort_values("id")
    df.to_csv(OUT_FILE, index=False)
    print(f"{len(df)} of {total} movies written to {OUT_FILE.relative_to(DATA_DIR.parent)}")


if __name__ == "__main__":
    main()
