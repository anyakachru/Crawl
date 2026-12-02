"""
Step 3 of the agent: the LLM reads a page's text and returns its deals AND events as JSON.

We don't build or train an LLM; we call Google's Gemini API and give it
(1) instructions and (2) a JSON schema it must follow. Swapping to another
provider (Claude, OpenAI) only means writing another class with the same
extract() method.
"""
import base64
import json
import re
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
- Each special or event is ONE entry with all its fields filled in (never split one special's start and
  end time, or its days, into separate entries).
- "days" must be full weekday names (e.g. "Thursday") or ["Daily"].
- start_time / end_time are 24-hour "HH:MM" like "17:00" (no seconds, no time zone), or null if the page doesn't say.
- price is the main dollar amount as a number (e.g. 2 for "$2"), or null.
- "evidence" must be text copied EXACTLY from the page that shows this item (max 200 characters).
- If the page covers several locations of this bar, only include items for the location at the
  bar address above, or items the page says apply to all locations.

DEALS: recurring drink/food specials and happy hours (e.g. "Taco Tuesday $2 tacos").
Do not list regular menu items or kids' meals as deals.
- ONE entry per price: when a day lists several specials with their own prices (e.g. "$2.50 16oz beers,
  $4.00 bomb shots, $4.00 doubles"), make a separate entry for each one. Never combine them into one
  entry like "Thursday Drink Specials".
- Start the title with the price exactly as the page shows it: "$2.50 16oz Beers", "$4 Bomb Shots",
  "50¢ Wings", "2 for 1 on All Drinks". Name what is on special, not the day.
- "evidence" is the text of THIS special's own line(s), not the whole day's list.
- If a schedule splits a day into parts like "Afternoon" and "Night" without clock times, leave
  start_time and end_time null and say which part in the description (e.g. "Thursday night").

EVENTS: things happening at the bar, e.g. trivia, karaoke, live music, DJ nights,
game-day watch parties, line dancing, bingo, open mic, comedy.
- Recurring events (e.g. "Trivia every Tuesday"): set "days", and set "date" to null.
- One-time events (e.g. "Live music Nov 14"): set "date" as "YYYY-MM-DD" using today's date
  to work out the year, and set "days" to []. Skip events that already happened.
- "type" is one of: trivia, karaoke, live_music, dj, watch_party, dancing, bingo, open_mic, comedy, other.
- price is the cover charge / ticket price, or null if free or not stated.

If something is both (e.g. "Trivia Tuesday with $3 pints"), list the event AND the deal.

If the page has neither, return {{"deals": [], "events": []}}.

Page text:
\"\"\"
{page_text}
\"\"\"
"""

OCR_PROMPT = """This image or PDF comes from the website of a bar called {bar_name}.
Copy out ALL the text in it exactly as written, line by line: names, prices, days, times,
small print. Do not describe pictures, fix spelling, summarize, or add anything that is
not written. If there is no readable text, answer with nothing."""

LINK_PROMPT = """These are the links on the website of a bar called {bar_name}.
Pick the links most likely to lead to a page listing the bar's drink or food specials,
happy hours, or events (trivia, karaoke, live music, weekly lineup, calendar).
Choose at most {max_links}, best first. Only choose from the list. If none fit, choose none.

Links (text | url):
{links}"""

# The app's categories (BarCategory), minus Happy Hour, which comes from the bar's deals.
BAR_CATEGORIES = ["dive", "sports", "dance", "live_music", "rooftop", "patio"]

PROFILE_PROMPT = """Describe a bar for a bar-crawl app. Search Google for "{bar_name} {city}" to learn what
the bar is like (e.g. a rooftop, patio, dance floor, live music, sports on TV, dive bar), and use the
website text and Google's place types below too.

Bar: {bar_name}
Address: {address}
Google's place types: {types}
Text from the bar's website (may be empty):
\"\"\"
{page_text}
\"\"\"

Answer with ONLY this JSON, nothing else:
{{"description": "...", "categories": ["..."]}}

- "description": ONE short sentence (at most 20 words) saying what kind of bar it is and what it's
  known for. Only state things you found; never invent specials, prices, history or awards.
- "categories": 1 to 3 from exactly this list, best fit first: {categories}.
  Every bar gets at least one. "rooftop" only if the bar really has a rooftop."""

LINK_SCHEMA = {
    "type": "OBJECT",
    "properties": {"urls": {"type": "ARRAY", "items": {"type": "STRING"}}},
    "required": ["urls"],
}

SEARCH_PROMPT = """Search Google for "{bar_name} {city} deals", "{bar_name} {city} drink specials" and
"{bar_name} {city} happy hour" to find web pages that list the current drink specials, happy hour
deals, or weekly events (trivia, karaoke, live music) of the bar "{bar_name}" at {address}.
The website Google Maps lists for the bar may be old or wrong, so also look for its real current website.
Give up to 6 pages, from as many different websites as you can: the bar's own website(s), then local
news, campus papers, city guides or event listings from the past year that list its specials.
Skip Facebook, Instagram, TikTok, X, Yelp and TripAdvisor.
Answer with the full URL of each page, one per line, and nothing else."""


def city_of(address: str) -> str:
    """"529 N Lake St, Madison, WI 53703, USA" -> "Madison" (the whole address if there's no city)."""
    match = re.search(r"([^,]+),\s*[A-Z]{2}\b(?:\s+\d{5})?(?:,|$)", address or "")
    return match.group(1).strip() if match else (address or "")


class GeminiQuotaError(RuntimeError):
    """Gemini said no (error 429) and retrying won't help, e.g. Google Search on a free-tier key."""

_URL_IN_TEXT = re.compile(r"https?://[^\s<>()\"']+")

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
                    "title": {"type": "STRING", "description": "Price first, then what's on special, e.g. '$2.50 16oz Beers'"},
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
    },
    "required": ["deals", "events"],
}


class Extractor(Protocol):
    """Anything with this method can be the agent's LLM (real or fake for tests)."""

    model_name: str

    def extract(self, bar_name: str, url: str, page_text: str, address: str = "") -> dict:
        """Returns {"deals": [...], "events": [...]}."""
        ...

    def transcribe(self, bar_name: str, data: bytes, mime: str) -> str:
        """Returns the text written in an image or PDF (specials flyers, menus)."""
        ...

    def pick_links(self, bar_name: str, links: list[tuple[str, str]]) -> list[str]:
        """Returns the links (from `links`) most likely to show specials or events."""
        ...

    def search_pages(self, bar_name: str, address: str) -> list[str]:
        """Returns URLs of web pages (found with Google Search) that may list the bar's specials."""
        ...


class GeminiExtractor:
    URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"

    def __init__(self, api_key: str, model: str = config.GEMINI_MODEL, max_retries: int = 3,
                 search_model: str = config.GEMINI_SEARCH_MODEL):
        if not api_key:
            raise RuntimeError("GEMINI_API_KEY is missing from .env")
        self.api_key = api_key
        self.model_name = model
        self.search_model = search_model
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

    def describe_bar(self, bar_name: str, address: str, types: list[str], page_text: str) -> dict:
        """One-sentence description and 1-3 categories: {"description": ..., "categories": [...]}."""
        prompt = PROFILE_PROMPT.format(bar_name=bar_name, city=city_of(address), address=address or "unknown",
                                       types=", ".join(types) or "unknown", page_text=page_text,
                                       categories=", ".join(BAR_CATEGORIES))
        body = {"contents": [{"parts": [{"text": prompt}]}], "generationConfig": {"temperature": 0}}
        try:   # with Google Search, so it can learn things the website doesn't say (e.g. a rooftop)
            data = self._generate({**body, "tools": [{"google_search": {}}]}, model=self.search_model)
        except GeminiQuotaError:   # this key can't search: answer from the website and types only
            data = self._generate(body)
        match = re.search(r"\{.*\}", response_text(data) or "", re.S)
        try:
            answer = json.loads(match.group(0)) if match else {}
        except json.JSONDecodeError:
            answer = {}
        return answer if isinstance(answer, dict) else {}

    def pick_links(self, bar_name: str, links: list[tuple[str, str]]) -> list[str]:
        """Gemini chooses which of the homepage's links lead to specials/events pages."""
        listing = "\n".join(f"{text or '(no text)'} | {url}" for text, url in links)
        data = self._generate({
            "contents": [{"parts": [{"text": LINK_PROMPT.format(
                bar_name=bar_name, max_links=config.MAX_PICKED_LINKS, links=listing)}]}],
            "generationConfig": {"temperature": 0, "responseMimeType": "application/json",
                                 "responseSchema": LINK_SCHEMA},
        })
        try:
            picked = json.loads(response_text(data)).get("urls") or []
        except (json.JSONDecodeError, AttributeError):
            return []
        offered = {url for _, url in links}
        return [u for u in picked if u in offered][: config.MAX_PICKED_LINKS]   # never a made-up link

    def search_pages(self, bar_name: str, address: str) -> list[str]:
        """Gemini runs a Google search for the bar's specials pages and returns the pages it found."""
        prompt = SEARCH_PROMPT.format(bar_name=bar_name, city=city_of(address), address=address or "unknown")
        data = self._generate({
            "contents": [{"parts": [{"text": prompt}]}],
            "tools": [{"google_search": {}}],
            "generationConfig": {"temperature": 0},
        }, model=self.search_model)
        return search_result_urls(data)

    def _generate(self, body: dict, model: str | None = None) -> dict:
        """POSTs to Gemini with spacing between calls and retries; returns the response JSON."""
        headers = {"x-goog-api-key": self.api_key, "Content-Type": "application/json"}
        last_429 = ""
        for attempt in range(self.max_retries):
            # Free tier allows only so many requests per minute: space them out.
            wait = config.LLM_SECONDS_BETWEEN_CALLS - (time.monotonic() - self._last_call)
            if wait > 0:
                time.sleep(wait)
            self._last_call = time.monotonic()
            try:
                resp = requests.post(self.URL.format(model=model or self.model_name), json=body, headers=headers,
                                     timeout=config.LLM_TIMEOUT_SECONDS)
            except (requests.Timeout, requests.ConnectionError):
                # Slow model or flaky network: wait and try again instead of crashing
                time.sleep(2 ** (attempt + 1))
                continue
            if resp.status_code == 429:
                last_429 = resp.text[:300]
                if "limit: 0" in resp.text or "requires an active paid billing" in resp.text:
                    # Not "slow down" but "not allowed on this key": waiting won't help
                    raise GeminiQuotaError(f"Gemini API error 429: {last_429}")
            if resp.status_code == 429 or resp.status_code >= 500:
                # Rate limit or busy server: wait longer each time (10s, 20s, 40s)
                time.sleep(10 * 2 ** attempt)
                continue
            if resp.status_code != 200:
                raise RuntimeError(f"Gemini API error {resp.status_code}: {resp.text[:300]}")
            return resp.json()

        if last_429:
            raise GeminiQuotaError(f"Gemini API error 429 after {self.max_retries} tries: {last_429}")
        raise RuntimeError(
            f"Gemini didn't answer after {self.max_retries} tries (timeouts or rate limits). "
            "Try again in a minute, or raise LLM_TIMEOUT_SECONDS in config.py."
        )


def search_result_urls(data: dict) -> list[str]:
    """URLs from a Google-Search answer: the search results Gemini used, then any URLs it wrote."""
    urls: list[str] = []
    try:
        chunks = data["candidates"][0].get("groundingMetadata", {}).get("groundingChunks", [])
    except (KeyError, IndexError, AttributeError, TypeError):
        chunks = []
    for chunk in chunks:
        uri = (chunk.get("web") or {}).get("uri") if isinstance(chunk, dict) else None
        if uri and uri not in urls:
            urls.append(uri)
    for url in _URL_IN_TEXT.findall(response_text(data)):
        url = url.rstrip(".,;")
        if url not in urls:
            urls.append(url)
    return urls


def response_text(data: dict) -> str:
    """All the text parts of a Gemini answer joined together ('' if blocked/empty)."""
    try:
        parts = data["candidates"][0]["content"]["parts"]
    except (KeyError, IndexError, TypeError):
        return ""
    return "\n".join(p["text"] for p in parts if isinstance(p, dict) and isinstance(p.get("text"), str)).strip()


def parse_gemini_response(data: dict) -> dict:
    """Pulls {"deals": [...], "events": [...]} out of a Gemini response."""
    empty = {"deals": [], "events": []}
    try:
        text = data["candidates"][0]["content"]["parts"][0]["text"]
        parsed = json.loads(text)
    except (KeyError, IndexError, json.JSONDecodeError, TypeError):
        return empty  # blocked/empty/garbled answer -> treat as nothing found
    if not isinstance(parsed, dict):
        return empty
    return {
        key: [item for item in parsed.get(key) or [] if isinstance(item, dict)]
        for key in ("deals", "events")
    }