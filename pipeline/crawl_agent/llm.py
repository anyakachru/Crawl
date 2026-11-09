"""
Step 3 of the agent: the LLM reads a page's text and returns the deals as JSON.

We don't build or train an LLM; we call Google's Gemini API and give it
(1) instructions and (2) a JSON schema it must follow. Swapping to another
provider (Claude, OpenAI) only means writing another class with the same
extract_deals() method.
"""
import json
import time
from typing import Protocol

import requests

from . import config

PROMPT = """You extract drink and food specials from a bar's web page.

Bar: {bar_name}
Page URL: {url}

Rules:
- Only include specials that are clearly stated on the page. Never guess or invent.
- Include recurring weekly specials (e.g. "Taco Tuesday $2 tacos") and happy hours.
- Each special is ONE entry with all its fields filled in (never split a special into several entries).
- "days" must be full weekday names (e.g. "Thursday") or ["Daily"].
- start_time / end_time are 24-hour "HH:MM" like "17:00" (no seconds, no time zone), or null if the page doesn't say.
- price is the main dollar amount as a number (e.g. 2 for "$2"), or null.
- "evidence" must be text copied EXACTLY from the page that shows this special (max 200 characters).
- If the page has no specials, return {{"deals": []}}.

Page text:
\"\"\"
{page_text}
\"\"\"
"""

DEALS_SCHEMA = {
    "type": "OBJECT",
    "properties": {
        "deals": {
            "type": "ARRAY",
            "description": "One entry per special. Never split one special into several entries.",
            "items": {
                "type": "OBJECT",
                "properties": {
                    "title": {"type": "STRING", "description": "Short name, e.g. '$2 Tacos'"},
                    "description": {"type": "STRING", "description": "One sentence, or empty string"},
                    "days": {"type": "ARRAY", "items": {"type": "STRING"},
                             "description": "Full weekday names like 'Tuesday', or ['Daily']"},
                    "start_time": {"type": "STRING", "nullable": True,
                                   "description": "24-hour time like '17:00', or null"},
                    "end_time": {"type": "STRING", "nullable": True,
                                 "description": "24-hour time like '21:00', or null"},
                    "price": {"type": "NUMBER", "nullable": True,
                              "description": "Main dollar amount, e.g. 2 for '$2', or null"},
                    "evidence": {"type": "STRING", "description": "Exact text copied from the page"},
                },
                # Requiring every field makes the model fill in ONE complete entry per
                # deal, instead of splitting start/end time into separate entries.
                "required": ["title", "description", "days", "start_time", "end_time", "price", "evidence"],
                "propertyOrdering": ["title", "description", "days", "start_time", "end_time", "price", "evidence"],
            },
        }
    },
    "required": ["deals"],
}


class DealExtractor(Protocol):
    """Anything with this method can be the agent's LLM (real or fake for tests)."""

    model_name: str

    def extract_deals(self, bar_name: str, url: str, page_text: str) -> list[dict]: ...


class GeminiExtractor:
    URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"

    def __init__(self, api_key: str, model: str = config.GEMINI_MODEL, max_retries: int = 3):
        if not api_key:
            raise RuntimeError("GEMINI_API_KEY is missing from .env")
        self.api_key = api_key
        self.model_name = model
        self.max_retries = max_retries
        self._last_call = 0.0

    def extract_deals(self, bar_name: str, url: str, page_text: str) -> list[dict]:
        body = {
            "contents": [{"parts": [{"text": PROMPT.format(bar_name=bar_name, url=url, page_text=page_text)}]}],
            "generationConfig": {
                "temperature": 0,  # same input -> same answer; no creativity wanted
                "responseMimeType": "application/json",
                "responseSchema": DEALS_SCHEMA,
            },
        }
        headers = {"x-goog-api-key": self.api_key, "Content-Type": "application/json"}

        for attempt in range(self.max_retries):
            # Free tier allows only so many requests per minute: space them out.
            wait = config.LLM_SECONDS_BETWEEN_CALLS - (time.monotonic() - self._last_call)
            if wait > 0:
                time.sleep(wait)
            self._last_call = time.monotonic()
            try:
                resp = requests.post(self.URL.format(model=self.model_name), json=body, headers=headers,
                                     timeout=config.LLM_TIMEOUT_SECONDS)
            except (requests.Timeout, requests.ConnectionError):
                # Slow model or flaky network: wait and try again instead of crashing
                time.sleep(2 ** (attempt + 1))
                continue
            if resp.status_code == 429 or resp.status_code >= 500:
                # Rate limit or busy server: wait longer each time (10s, 20s, 40s)
                time.sleep(10 * 2 ** attempt)
                continue
            if resp.status_code != 200:
                raise RuntimeError(f"Gemini API error {resp.status_code}: {resp.text[:300]}")
            return parse_gemini_response(resp.json())

        raise RuntimeError(
            f"Gemini didn't answer after {self.max_retries} tries (timeouts or rate limits). "
            "Try again in a minute, or raise LLM_TIMEOUT_SECONDS in config.py."
        )
def parse_gemini_response(data: dict) -> list[dict]:
    """Pulls the JSON deals list out of a Gemini response."""
    try:
        text = data["candidates"][0]["content"]["parts"][0]["text"]
        deals = json.loads(text).get("deals", [])
    except (KeyError, IndexError, json.JSONDecodeError, AttributeError):
        return []  # blocked/empty/garbled answer -> treat as no deals
    return [d for d in deals if isinstance(d, dict)]