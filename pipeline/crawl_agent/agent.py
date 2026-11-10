"""
The agent loop: for every bar -> visit site -> find deal/event pages (and specials images/PDFs)
-> LLM -> validate -> save.
"""
import hashlib
import re
from datetime import date, datetime, timezone

from . import config
from .llm import Extractor
from .places import BarSite
from .scraper import PoliteFetcher, find_deal_links, find_deal_media, html_to_text
from .storage import Storage
from .validate import clean_deals, clean_events, clean_hours, dedupe, dedupe_events, merge_hours

# Cheap pre-check: skip the LLM for pages that obviously have no deals or events.
HINTS = (
    "$", "special", "happy hour", "half off", "half-price", "deal", "pitcher", "% off", "bogo",
    "trivia", "karaoke", "live music", "band", "dj", "bingo", "open mic", "comedy", "event",
    "watch party", "line danc", "hours", "open daily", "closed",
)
_CLOCK = re.compile(r"\b\d{1,2}(:\d{2})?\s*(am|pm|a\.m\.|p\.m\.)", re.IGNORECASE)  # "4pm", "11:30 a.m."


def looks_like_deals(text: str) -> bool:
    """True if the page mentions anything that could be a deal or an event."""
    lower = text.lower()
    return any(hint in lower for hint in HINTS) or bool(_CLOCK.search(text))


def _norm(url: str) -> str:
    """So http://x.com/a/ and https://www.x.com/a count as the same page."""
    return url.split("://", 1)[-1].removeprefix("www.").rstrip("/").lower()


def collect_pages(bar: BarSite, fetcher: PoliteFetcher, home_html: str,
                  start_url: str | None = None, extra_urls: list[str] | None = None) -> list[tuple[str, str]]:
    """
    Start page (the bar's homepage unless start_url is given), plus extra_urls
    (default: bars.csv extra_urls), plus deal/event-looking links followed up to
    MAX_LINK_DEPTH clicks deep (e.g. home -> /specials -> /specials/downtown).
    Stops at MAX_PAGES_PER_BAR pages. Returns [(url, html), ...].
    """
    start_url = start_url or bar.website
    extra_urls = bar.extra_urls if extra_urls is None else extra_urls
    pages = [(start_url, home_html)]
    seen = {_norm(start_url)}
    to_visit = [(url, 1) for url in extra_urls]
    to_visit += [(url, 1) for url in find_deal_links(home_html, start_url)]

    while to_visit and len(pages) < config.MAX_PAGES_PER_BAR:
        url, depth = to_visit.pop(0)  # breadth-first: closest pages first
        if _norm(url) in seen:
            continue
        seen.add(_norm(url))
        html = fetcher.get(url)
        if not html:
            continue
        pages.append((url, html))
        if depth < config.MAX_LINK_DEPTH:
            to_visit += [(link, depth + 1) for link in find_deal_links(html, url) if _norm(link) not in seen]
    return pages


def read_media(bar: BarSite, media_url: str, fetcher: PoliteFetcher, extractor: Extractor,
               storage: Storage, stats: dict) -> str:
    """
    Text written in a specials image/PDF. Gemini copies it out once; the result is cached by
    the file's fingerprint, so an unchanged flyer is never sent to Gemini again.
    """
    fetched = fetcher.get_media(media_url)
    if fetched is None:
        return ""
    data, mime = fetched
    file_hash = hashlib.sha256(data).hexdigest()
    ocr_key = f"ocr-{config.OCR_VERSION}"
    cached = storage.get_extraction(media_url, file_hash, extractor.model_name, ocr_key)
    if cached is not None:
        stats["cache_hits"] += 1
        return cached.get("text", "")
    text = extractor.transcribe(bar.name, data, mime)[: config.MAX_PAGE_CHARS]
    stats["llm_calls"] += 1
    stats["media_read"] += 1
    storage.save_extraction(media_url, file_hash, extractor.model_name, ocr_key, {"text": text})
    return text


def _as_extraction(raw) -> dict:
    """Cached answers from before events/hours existed were just a list of deals."""
    if isinstance(raw, list):
        return {"deals": raw, "events": [], "hours": []}
    return {"deals": raw.get("deals", []), "events": raw.get("events", []), "hours": raw.get("hours", [])}


def process_bar(
        bar: BarSite,
        fetcher: PoliteFetcher,
        extractor: Extractor | None,
        storage: Storage,
        stats: dict,
        today: date | None = None,
) -> dict:
    result = {
        "place_id": bar.place_id,
        "name": bar.name,
        "address": bar.address,
        "website": bar.website,
        "status": "",
        "pages_checked": [],
        "media_checked": [],
        "sources_used": [],
        "deals": [],
        "events": [],
        "hours": [],
        "dropped": [],
    }
    # Where to look, in order: the bar's website (with extra_urls), then each backup_url.
    # A backup is only tried if everything before it found no deals or events.
    sources = ([(bar.website, bar.extra_urls)] if bar.website else []) + [(u, []) for u in bar.backup_urls]
    if not sources:
        result["status"] = "no_website"
        return result

    all_deals: list[dict] = []
    all_events: list[dict] = []
    all_hours: list[dict] = []

    def read(text_url: str, text: str, source_url: str) -> None:
        """LLM (or cache) -> validate -> collect, for one page or one transcribed image/PDF."""
        page_hash = storage.save_page(text_url, text)
        if extractor is None or not looks_like_deals(text):
            return
        raw = storage.get_extraction(text_url, page_hash, extractor.model_name, config.PROMPT_VERSION)
        if raw is not None:
            stats["cache_hits"] += 1
        else:
            raw = extractor.extract(bar.name, text_url, text, bar.address)
            stats["llm_calls"] += 1
            storage.save_extraction(text_url, page_hash, extractor.model_name, config.PROMPT_VERSION, raw)
        raw = _as_extraction(raw)

        kept, dropped = clean_deals(raw["deals"], text, source_url)
        all_deals.extend(kept)
        result["dropped"].extend(dropped)
        kept_events, dropped_events = clean_events(raw["events"], text, source_url, today)
        all_events.extend(kept_events)
        result["dropped"].extend(dropped_events)
        kept_hours, dropped_hours = clean_hours(raw["hours"], text, source_url)
        all_hours.extend(kept_hours)
        result["dropped"].extend(dropped_hours)

    reached_any = False
    for start_url, extra_urls in sources:
        if extractor is not None and (all_deals or all_events):
            break  # found something already: no need for backups
        start_html = fetcher.get(start_url)
        if start_html is None:
            result["dropped"].append(f"couldn't open {start_url}")
            continue
        reached_any = True
        result["sources_used"].append(start_url)
        pages = collect_pages(bar, fetcher, start_html, start_url, extra_urls)

        media: list[tuple[str, str]] = []  # (image/PDF url, page it was on)
        for url, html in pages:
            if url in result["pages_checked"]:
                continue
            result["pages_checked"].append(url)
            read(url, html_to_text(html), url)
            for media_url in find_deal_media(html, url):
                if all(media_url != m for m, _ in media) and media_url not in result["media_checked"]:
                    media.append((media_url, url))

        if extractor is not None:
            for media_url, page_url in media[: config.MAX_MEDIA_PER_BAR]:
                try:
                    text = read_media(bar, media_url, fetcher, extractor, storage, stats)
                except Exception as e:  # one unreadable flyer shouldn't lose the bar's other deals
                    result["dropped"].append(f"couldn't read image/PDF {media_url}: {e}")
                    continue
                if text:
                    result["media_checked"].append(media_url)
                    read(media_url, text, page_url)

    if not reached_any:
        result["status"] = "blocked_or_unreachable"
        return result

    result["deals"] = dedupe(all_deals)
    result["events"] = dedupe_events(all_events)
    result["hours"] = merge_hours(all_hours)
    if extractor is None:
        result["status"] = "fetched_only"
    else:
        result["status"] = "ok" if (result["deals"] or result["events"]) else "no_deals_found"
    return result


def run_agent(
        bars: list[BarSite],
        fetcher: PoliteFetcher,
        extractor: Extractor | None,
        storage: Storage,
        log=print,
        today: date | None = None,
) -> dict:
    stats = {"bars": len(bars), "bars_with_deals": 0, "deals": 0, "events": 0, "dropped": 0,
             "llm_calls": 0, "cache_hits": 0, "media_read": 0, "bars_with_hours": 0}
    results = []
    for i, bar in enumerate(bars, 1):
        log(f"[{i}/{len(bars)}] {bar.name} ...")
        try:
            r = process_bar(bar, fetcher, extractor, storage, stats, today)
        except Exception as e:  # one bad site or API hiccup shouldn't stop the whole run
            r = {"place_id": bar.place_id, "name": bar.name, "address": bar.address, "website": bar.website,
                 "status": f"error: {e}", "pages_checked": [], "media_checked": [], "sources_used": [], "deals": [], "events": [], "hours": [],
                 "dropped": []}
        log(f"      {r['status']}: {len(r['deals'])} deals, {len(r['events'])} events, "
            f"hours for {len(r.get('hours', []))}/7 days, "
            f"{len(r['dropped'])} dropped")
        stats["deals"] += len(r["deals"])
        stats["events"] += len(r["events"])
        stats["bars_with_hours"] += 1 if r.get("hours") else 0
        stats["dropped"] += len(r["dropped"])
        stats["bars_with_deals"] += 1 if (r["deals"] or r["events"]) else 0
        results.append(r)

    return {
        "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "model": extractor.model_name if extractor else None,
        "prompt_version": config.PROMPT_VERSION,
        "stats": stats,
        "bars": results,
    }