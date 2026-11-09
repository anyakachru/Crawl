"""
Step 5: local storage for the LLM (Jay's note).

A small SQLite file (cache.db) that remembers:
  pages        - the text of every page we fetched + a hash (fingerprint) of it
  extractions  - the LLM's answer for that exact page text

If a page hasn't changed since last run, we reuse the saved answer instead of
calling the LLM again: faster, free, and the same result every time.
cache.db is gitignored; delete it any time to start fresh.
"""
import hashlib
import json
import sqlite3
from datetime import datetime, timezone
from pathlib import Path


def content_hash(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def _now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


class Storage:
    def __init__(self, path: str | Path = ":memory:"):
        self.db = sqlite3.connect(str(path))
        self.db.executescript(
            """
            CREATE TABLE IF NOT EXISTS pages (
                url          TEXT PRIMARY KEY,
                content_hash TEXT NOT NULL,
                text         TEXT NOT NULL,
                fetched_at   TEXT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS extractions (
                url            TEXT NOT NULL,
                content_hash   TEXT NOT NULL,
                model          TEXT NOT NULL,
                prompt_version TEXT NOT NULL,
                deals_json     TEXT NOT NULL,
                created_at     TEXT NOT NULL,
                PRIMARY KEY (url, content_hash, model, prompt_version)
            );
            """
        )

    def save_page(self, url: str, text: str) -> str:
        h = content_hash(text)
        self.db.execute(
            "INSERT OR REPLACE INTO pages (url, content_hash, text, fetched_at) VALUES (?, ?, ?, ?)",
            (url, h, text, _now()),
        )
        self.db.commit()
        return h

    def get_extraction(self, url: str, page_hash: str, model: str, prompt_version: str) -> list[dict] | None:
        row = self.db.execute(
            "SELECT deals_json FROM extractions WHERE url=? AND content_hash=? AND model=? AND prompt_version=?",
            (url, page_hash, model, prompt_version),
        ).fetchone()
        return json.loads(row[0]) if row else None

    def save_extraction(self, url: str, page_hash: str, model: str, prompt_version: str, deals: list[dict]) -> None:
        self.db.execute(
            "INSERT OR REPLACE INTO extractions VALUES (?, ?, ?, ?, ?, ?)",
            (url, page_hash, model, prompt_version, json.dumps(deals), _now()),
        )
        self.db.commit()

    def close(self) -> None:
        self.db.close()