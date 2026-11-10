"""
Step 3 of the agent: the LLM reads a page's text and returns its deals AND events as JSON.

We don't build or train an LLM; we call Google's Gemini API and give it
(1) instructions and (2) a JSON schema it must follow. Swapping to another
provider (Claude, OpenAI) only means writing another class with the same
extract() method.
"""
import base64
import json
import time
from datetime import date
from typing import Protocol

import requests

from . import config

PROMPT = """You read a bar's web page and extract (1) drink/food specials and (2) events.

Bar: {bar_name}
Bar address: {address}
Page URL: {url}
Today's date: {today}

General rules:
- Only include things clearly stated on the page. Never guess or invent.
- Each special or event is ONE entry with all its fields filled in (never split one into several entries).
- "days" must be full weekday names (e.g. "Thursday") or ["Daily"].
- start_time / end_time are 24-hour "HH:MM" like "17:00" (no seconds, no time zone), or null if the page doesn't say.
- price is the main dollar amount as a number (e.g. 2 for "$2"), or null.
- "evidence" must be text copied EXACTLY from the page that shows this item (max 200 characters).
- If the page covers several locations of this bar, only include items for the location at the
  bar address above, or items the page says apply to all locations.

DEALS: recurring drink/food specials and happy hours (e.g. "Taco Tuesday $2 tacos").
Do not list regular menu items or kids' meals as deals.

EVENTS: things happening at the bar, e.g. trivia, karaoke, live music, DJ nights,
game-day watch parties, line dancing, bingo, open mic, comedy.
- Recurring events (e.g. "Trivia every Tuesday"): set "days", and set "date" to null.
- One-time events (e.g. "Live music Nov 14"): set "date" as "YYYY-MM-DD" using today's date
  to work out the year, and set "days" to []. Skip events that already happened.
- "type" is one of: trivia, karaoke, live_music, dj, watch_party, dancing, bingo, open_mic, comedy, other.
- price is the cover charge / ticket price, or null if free or not stated.

If something is both (e.g. "Trivia Tuesday with $3 pints"), list the event AND the deal.

HOURS: the bar's regular opening hours, if the page lists them.
- One entry per weekday (expand "Mon-Thu 4pm-2am" into Monday, Tuesday, Wednesday, Thursday).
- open / close are 24-hour "HH:MM". A bar closing after midnight closes at e.g. "02:00".
- If a day says "Closed", set closed to true and open/close to null.
- Only the bar's opening hours: NOT happy hour, kitchen-only hours, or holiday/special-event hours.
- "evidence" is the exact text from the page that shows that day's hours.
- If the page doesn't list opening hours, return "hours": [].

If the page has none of these, return {{"deals": [], "events": [], "hours": []}}.

Page text:
\"\"\"
{page_text}
\"\"\"
"""

OCR_PROMPT = """This image or PDF comes from the website of a bar called {bar_name}.
Copy out ALL the text in it exactly as written, line by line: names, prices, days, times,
small print. Do not describe pictures, fix spelling, summarize, or add anything that is
not written. If there is no readable text, answer with nothing."""

_TIME = {"type": "STRING", "nullable": True, "description": "24-hour time like '17:00', or null"}
_DAYS = {"type": "ARRAY", "items": {"type": "STRING"},
         "description": "Full weekday names like 'Tuesday', or ['Daily']"}

EXTRACTION_SCHEMA = {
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
                    "days": _DAYS,
                    "start_time": _TIME,
                    "end_time": _TIME,
                    "price": {"type": "NUMBER", "nullable": True,
                              "description": "Main dollar amount, e.g. 2 for '$2', or null"},
                    "evidence": {"type": "STRING", "description": "Exact text copied from the page"},
                },
                # Requiring every field makes the model fill in ONE complete entry per
                # item, instead of splitting start/end time into separate entries.
                "required": ["title", "description", "days", "start_time", "end_time", "price", "evidence"],
                "propertyOrdering": ["title", "description", "days", "start_time", "end_time", "price", "evidence"],
            },
        },
        "events": {
            "type": "ARRAY",
            "description": "One entry per event (trivia, live music, karaoke, ...).",
            "items": {
                "type": "OBJECT",
                "properties": {
                    "title": {"type": "STRING", "description": "Short name, e.g. 'Tuesday Trivia'"},
                    "type": {"type": "STRING", "enum": [
                        "trivia", "karaoke", "live_music", "dj", "watch_party", "dancing",
                        "bingo", "open_mic", "comedy", "other"]},
                    "description": {"type": "STRING", "description": "One sentence, or empty string"},
                    "days": {**_DAYS, "description": "Weekdays for recurring events; [] for one-time events"},
                    "date": {"type": "STRING", "nullable": True,
                             "description": "YYYY-MM-DD for one-time events; null for recurring"},
                    "start_time": _TIME,
                    "end_time": _TIME,
                    "price": {"type": "NUMBER", "nullable": True,
                              "description": "Cover charge or ticket price, or null"},
                    "evidence": {"type": "STRING", "description": "Exact text copied from the page"},
                },
                "required": ["title", "type", "description", "days", "date", "start_time", "end_time",
                             "price", "evidence"],
                "propertyOrdering": ["title", "type", "description", "days", "date", "start_time", "end_time",
                                     "price", "evidence"],
            },
        },
        "hours": {
            "type": "ARRAY",
            "description": "Opening hours, one entry per weekday. Empty if the page doesn't list them.",
            "items": {
                "type": "OBJECT",
                "properties": {
                    "day": {"type": "STRING", "description": "Full weekday name, e.g. 'Monday'"},
                    "open": _TIME,
                    "close": _TIME,
                    "closed": {"type": "BOOLEAN", "description": "true if the bar is closed that day"},
                    "evidence": {"type": "STRING", "description": "Exact text copied from the page"},
                },
                "required": ["day", "open", "close", "closed", "evidence"],
                "propertyOrdering": ["day", "open", "close", "closed", "evidence"],
            },
        },
    },
    "required": ["deals", "events", "hours"],
}


class Extractor(Protocol):
    """Anything with this method can be the agent's LLM (real or fake for tests)."""

    model_name: str

    def extract(self, bar_name: str, url: str, page_text: str, address: str = "") -> dict:
        """Returns {"deals": [...], "events": [...], "hours": [...]}."""
        ...

    def transcribe(self, bar_name: str, data: bytes, mime: str) -> str:
        """Returns the text written in an image or PDF (specials flyers, menus)."""
        ...


class GeminiExtractor:
    URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"

    def __init__(self, api_key: str, model: str = config.GEMINI_MODEL, max_retries: int = 3):
        if not api_key:
            raise RuntimeError("GEMINI_API_KEY is missing from .env")
        self.api_key = api_key
        self.model_name = model
        self.max_retries = max_retries
        self._last_call = 0.0

    def extract(self, bar_name: str, url: str, page_text: str, address: str = "") -> dict:
        prompt = PROMPT.format(bar_name=bar_name, address=address or "unknown", url=url,
                               page_text=page_text, today=date.today().isoformat())
        return parse_gemini_response(self._generate({
            "contents": [{"parts": [{"text": prompt}]}],
            "generationConfig": {
                "temperature": 0,  # same input -> same answer; no creativity wanted
                "responseMimeType": "application/json",
                "responseSchema": EXTRACTION_SCHEMA,
            },
        }))

    def transcribe(self, bar_name: str, data: bytes, mime: str) -> str:
        """Gemini reads the image/PDF and copies out its text (then the normal extractor runs on it)."""
        return response_text(self._generate({
            "contents": [{"parts": [
                {"text": OCR_PROMPT.format(bar_name=bar_name)},
                {"inlineData": {"mimeType": mime, "data": base64.b64encode(data).decode("ascii")}},
            ]}],
            "generationConfig": {"temperature": 0},
        }))

    def _generate(self, body: dict) -> dict:
        """POSTs to Gemini with spacing between calls and retries; returns the response JSON."""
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
            return resp.json()

        raise RuntimeError(
            f"Gemini didn't answer after {self.max_retries} tries (timeouts or rate limits). "
            "Try again in a minute, or raise LLM_TIMEOUT_SECONDS in config.py."
        )


def response_text(data: dict) -> str:
    """All the text parts of a Gemini answer joined together ('' if blocked/empty)."""
    try:
        parts = data["candidates"][0]["content"]["parts"]
    except (KeyError, IndexError, TypeError):
        return ""
    return "\n".join(p["text"] for p in parts if isinstance(p, dict) and isinstance(p.get("text"), str)).strip()


def parse_gemini_response(data: dict) -> dict:
    """Pulls {"deals": [...], "events": [...], "hours": [...]} out of a Gemini response."""
    empty = {"deals": [], "events": [], "hours": []}
    try:
        text = data["candidates"][0]["content"]["parts"][0]["text"]
        parsed = json.loads(text)
    except (KeyError, IndexError, json.JSONDecodeError, TypeError):
        return empty  # blocked/empty/garbled answer -> treat as nothing found
    if not isinstance(parsed, dict):
        return empty
    return {
        key: [item for item in parsed.get(key) or [] if isinstance(item, dict)]
        for key in ("deals", "events", "hours")
    }