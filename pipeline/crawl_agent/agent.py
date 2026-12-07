"""
The agent loop: for every bar -> visit site -> find deal/event pages (and specials images/PDFs)
-> LLM -> validate -> save.
"""
import hashlib
import re
from datetime import date, datetime, timezone
from urllib.parse import urlparse

from . import config
from .llm import BAR_CATEGORIES, Extractor, GeminiQuotaError, city_of
from .places import BarSite
from .scraper import (PoliteFetcher, all_site_links, find_deal_links, find_deal_media, find_social_links,
                      html_to_text, is_unreadable, other_site_links)
from .storage import Storage
from .validate import clean_deals, clean_events, dedupe, dedupe_events

# Cheap pre-check: skip the LLM for pages that obviously have no deals or events.
HINTS = (
    "$", "special", "happy hour", "half off", "half-price", "deal", "pitcher", "% off", "bogo",
    "trivia", "karaoke", "live music", "band", "dj", "bingo", "open mic", "comedy", "event",
    "watch party", "line danc",
)


def looks_like_deals(text: str) -> bool:
    """True if the page mentions anything that could be a deal or an event."""
    lower = text.lower()
    return any(hint in lower for hint in HINTS)


def _norm(url: str) -> str:
    """So http://x.com/a/ and https://www.x.com/a count as the same page."""
    return url.split("://", 1)[-1].removeprefix("www.").rstrip("/").lower()


def collect_pages(bar: BarSite, fetcher: PoliteFetcher, home_html: str,
                  start_url: str | None = None, extra_urls: list[str] | None = None,
                  max_pages: int | None = None) -> list[tuple[str, str]]:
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

    max_pages = max_pages or config.MAX_PAGES_PER_BAR
    while to_visit and len(pages) < max_pages:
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


def same_file_on_site(file_url: str, page_url: str) -> str | None:
    """
    The same file on the website that linked to it, e.g. a PDF linked as
    https://bar.wpenginepowered.com/wp-content/x.pdf from https://bar.com/menus -> https://bar.com/wp-content/x.pdf.
    None if the file is already on that website.
    """
    file, page = urlparse(file_url), urlparse(page_url)
    if not page.netloc or file.netloc.removeprefix("www.") == page.netloc.removeprefix("www."):
        return None
    return f"{page.scheme}://{page.netloc}{file.path}" + (f"?{file.query}" if file.query else "")


def read_media(bar: BarSite, media_url: str, fetcher: PoliteFetcher, extractor: Extractor,
               storage: Storage, stats: dict, page_url: str = "") -> str:
    """
    Text written in a specials image/PDF. Gemini copies it out once; the result is cached by
    the file's fingerprint, so an unchanged flyer is never sent to Gemini again.
    """
    fetched = fetcher.get_media(media_url)
    if fetched is None and page_url:
        # Files linked from the bar's hosting address are often blocked to bots there (robots.txt)
        # but also served by the bar's own site, which allows them: try the same file there.
        mirror = same_file_on_site(media_url, page_url)
        if mirror:
            fetched = fetcher.get_media(mirror)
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


GENERIC_NAME_WORDS = {"the", "bar", "pub", "grill", "grille", "tavern", "saloon", "lounge", "club", "and",
                      "madison", "sports", "restaurant", "tap", "house", "company", "co"}


def name_on_page(bar_name: str, text: str) -> bool:
    """True if the page mentions the bar (by a distinctive word of its name, e.g. "Red Rock")."""
    words = [w for w in re.findall(r"[a-z0-9']+", bar_name.lower()) if w not in GENERIC_NAME_WORDS and len(w) >= 3]
    lower = text.lower()
    return any(w in lower for w in words) if words else bar_name.lower() in lower


def about_this_bar(bar: BarSite, text: str) -> bool:
    """True if a page names the bar and (when we know it) the bar's city, e.g. KK Madison, not KK Minneapolis."""
    city = city_of(bar.address)
    city_known = bool(city) and city != bar.address
    return name_on_page(bar.name, text) and (not city_known or city.lower() in text.lower())


def _same_site(url: str, other: str | None) -> bool:
    return bool(other) and urlparse(url).netloc.removeprefix("www.") == urlparse(other).netloc.removeprefix("www.")


# Google place type -> app category, used when Gemini can't answer (and added to its answer)
TYPE_CATEGORIES = {
    "sports_bar": "sports", "night_club": "dance", "dance_hall": "dance", "live_music_venue": "live_music",
    "concert_hall": "live_music", "beer_garden": "patio",
}


def bar_profile(bar: BarSite, home_text: str, extractor, storage: Storage, stats: dict) -> dict:
    """
    {"description": one sentence, "categories": 1-3 of BAR_CATEGORIES} for every bar, so the app
    can show and filter it. Gemini searches Google and reads the homepage (cached until the homepage
    changes); Google's place types fill in if Gemini can't answer.
    """
    answer: dict = {}
    if extractor is not None and hasattr(extractor, "describe_bar"):
        text = home_text[:config.PROFILE_TEXT_CHARS]
        key, kind = f"profile:{bar.place_id}", f"profile-{config.PROFILE_VERSION}"
        fingerprint = storage.save_page(key, f"{bar.name}|{bar.address}|{','.join(bar.types)}|{text}")
        cached = storage.get_extraction(key, fingerprint, extractor.model_name, kind)
        if cached is not None:
            stats["cache_hits"] += 1
            answer = cached
        else:
            try:
                answer = extractor.describe_bar(bar.name, bar.address, bar.types, text)
                stats["llm_calls"] += 1
                storage.save_extraction(key, fingerprint, extractor.model_name, kind, answer)
            except Exception:   # a Gemini hiccup: fall back to Google's types
                answer = {}
    categories = [c for c in answer.get("categories") or [] if c in BAR_CATEGORIES]
    categories += [TYPE_CATEGORIES[t] for t in bar.types if t in TYPE_CATEGORIES]
    categories = list(dict.fromkeys(categories))[:3]
    description = " ".join(str(answer.get("description") or "").split())[:200]
    return {"description": description, "categories": categories}


def gemini_pick_links(bar: BarSite, home_url: str, home_html: str, extractor, storage: Storage, stats: dict) -> list[str]:
    """Gemini picks the homepage links that lead to specials/events (cached until the links change)."""
    links = all_site_links(home_html, home_url)
    if not links:
        return []
    key = storage.save_page(f"links:{home_url}", "\n".join(f"{t} | {u}" for t, u in links))
    cached = storage.get_extraction(f"links:{home_url}", key, extractor.model_name, f"links-{config.SEARCH_VERSION}")
    if cached is not None:
        stats["cache_hits"] += 1
        return cached.get("urls", [])
    urls = extractor.pick_links(bar.name, links)
    stats["llm_calls"] += 1
    stats["link_picks"] += 1
    storage.save_extraction(f"links:{home_url}", key, extractor.model_name, f"links-{config.SEARCH_VERSION}",
                            {"urls": urls})
    return urls


def gemini_search(bar: BarSite, fetcher, extractor, storage: Storage, stats: dict, today: date) -> list[str]:
    """Pages Gemini finds with Google Search. Searched at most once a week per bar (cached)."""
    year, week, _ = today.isocalendar()
    key, kind = f"search:{bar.place_id}", f"search-{config.SEARCH_VERSION}"
    cached = storage.get_extraction(key, f"{year}-W{week}", extractor.model_name, kind)
    if cached is not None:
        stats["cache_hits"] += 1
        return cached.get("urls", [])
    found = extractor.search_pages(bar.name, bar.address)
    stats["llm_calls"] += 1
    stats["web_searches"] += 1
    urls: list[str] = []
    for url in found:
        real = getattr(fetcher, "resolve", lambda u: u)(url)   # Google gives redirect links
        if real and not is_unreadable(real) and real not in urls:
            urls.append(real)
    urls = urls[: config.MAX_SEARCH_RESULTS]
    storage.save_extraction(key, f"{year}-W{week}", extractor.model_name, kind, {"urls": urls})
    return urls


def _as_extraction(raw) -> dict:
    """Cached answers from before events existed were just a list of deals."""
    if isinstance(raw, list):
        return {"deals": raw, "events": []}
    return {"deals": raw.get("deals", []), "events": raw.get("events", [])}


def process_bar(
        bar: BarSite,
        fetcher: PoliteFetcher,
        extractor: Extractor | None,
        storage: Storage,
        stats: dict,
        today: date | None = None,
) -> dict:
    today = today or date.today()
    result = {
        "place_id": bar.place_id,
        "name": bar.name,
        "address": bar.address,
        "website": bar.website,
        "latitude": bar.latitude,
        "longitude": bar.longitude,
        "hours": bar.hours,
        "rating": bar.rating,
        "rating_count": bar.rating_count,
        "status": "",
        "found_by": None,        # "website", "gemini_link_pick" or "gemini_web_search"
        "pages_checked": [],
        "media_checked": [],
        "sources_used": [],
        "deals": [],
        "events": [],
        "socials": {},           # {"instagram": url, ...} linked on the bar's own website
        "dropped": [],
    }
    # Where to look, in order: the bar's website (with extra_urls), then each backup_url.
    # A backup is only tried if everything before it found no deals or events.
    sources = ([(bar.website, bar.extra_urls)] if bar.website and not is_unreadable(bar.website) else [])
    sources += [(u, []) for u in bar.backup_urls]
    can_search = extractor is not None and config.GEMINI_WEB_SEARCH and hasattr(extractor, "search_pages")
    if not sources and not can_search:
        result["status"] = "no_website"
        return result

    all_deals: list[dict] = []
    all_events: list[dict] = []
    media_left = [config.MAX_MEDIA_PER_BAR]

    def found_something() -> bool:
        return bool(all_deals or all_events)

    def read(text_url: str, text: str, source_url: str, note: str = "") -> None:
        """LLM (or cache) -> validate -> collect, for one page or one transcribed image/PDF."""
        page_hash = storage.save_page(text_url, text)
        if extractor is None or not looks_like_deals(text):
            return
        raw = storage.get_extraction(text_url, page_hash, extractor.model_name, config.PROMPT_VERSION)
        if raw is not None:
            stats["cache_hits"] += 1
        else:
            raw = extractor.extract(bar.name, text_url, note + text, bar.address)
            stats["llm_calls"] += 1
            storage.save_extraction(text_url, page_hash, extractor.model_name, config.PROMPT_VERSION, raw)
        raw = _as_extraction(raw)

        kept, dropped = clean_deals(raw["deals"], text, source_url)    # evidence must be on the real page
        all_deals.extend(kept)
        result["dropped"].extend(dropped)
        kept_events, dropped_events = clean_events(raw["events"], text, source_url, today)
        all_events.extend(kept_events)
        result["dropped"].extend(dropped_events)

    def check_page(url: str, html: str, note: str = "") -> None:
        """Read one page's text, then any specials images/PDFs on it."""
        if any(_norm(url) == _norm(done) for done in result["pages_checked"]):
            return   # same page (http/https, www or not)
        result["pages_checked"].append(url)
        if not note:   # the bar's own site (not a guide site that links to other bars' pages)
            for name, link in find_social_links(html, url).items():
                result["socials"].setdefault(name, link)
        read(url, html_to_text(html), url, note)
        if extractor is None:
            return
        for media_url in find_deal_media(html, url):
            if media_left[0] <= 0 or media_url in result["media_checked"]:
                continue
            media_left[0] -= 1
            try:
                text = read_media(bar, media_url, fetcher, extractor, storage, stats, page_url=url)
            except Exception as e:  # one unreadable flyer shouldn't lose the bar's other deals
                result["dropped"].append(f"couldn't read image/PDF {media_url}: {e}")
                continue
            if text:
                result["media_checked"].append(media_url)
                read(media_url, text, url, note)

    # 1. The bar's website (and backups): homepage + deal-looking links, like before
    home: tuple[str, str] | None = None
    reached_any = False
    linked_sites: set[str] = set()   # other websites a landing page pointed to
    for start_url, extra_urls in sources:
        if extractor is not None and found_something():
            break  # found something already: no need for backups
        start_html = fetcher.get(start_url)
        if start_html is None:
            result["dropped"].append(f"couldn't open {start_url}")
            continue
        start_text = html_to_text(start_html)
        if start_url in linked_sites and not about_this_bar(bar, start_text):
            result["dropped"].append(f"{start_url} (linked from the bar's site) isn't about {bar.name} in its city")
            continue
        reached_any = True
        if home is None or not all_site_links(home[1], home[0]):
            home = (start_url, start_html)   # the page Gemini picks links from: the real site, not a landing page
        result["sources_used"].append(start_url)
        for url, html in collect_pages(bar, fetcher, start_html, start_url, extra_urls):
            check_page(url, html)
        # A landing page ("Enter website"): the real site is on another domain, so check those too
        if start_url not in linked_sites and len(start_text) < config.LANDING_PAGE_MAX_CHARS:
            for link in other_site_links(start_html, start_url):
                if all(_norm(link) != _norm(u) for u, _ in sources):
                    linked_sites.add(link)
                    sources.append((link, []))
    if found_something():
        result["found_by"] = "website"

    # 2. Gemini looks at ALL the homepage's links and picks deal pages we haven't read yet,
    #    even if we found some deals already (e.g. food specials on the menu, drinks on another page)
    if (extractor is not None and home and config.GEMINI_PICKS_LINKS
            and hasattr(extractor, "pick_links")):
        try:
            picked = gemini_pick_links(bar, home[0], home[1], extractor, storage, stats)
        except Exception as e:   # a Gemini hiccup here shouldn't lose the bar
            picked = []
            result["dropped"].append(f"Gemini couldn't pick links: {e}")
        for url in picked:
            if url in result["pages_checked"]:
                continue
            html = fetcher.get(url)
            if html:
                check_page(url, html)
        if found_something() and not result["found_by"]:
            result["found_by"] = "gemini_link_pick"

    def dig_site(url: str, html: str, own_site: bool) -> None:
        """A website the search found: read the page, click its deal links, and let Gemini pick more pages."""
        note = "" if own_site else (
            f"(This page is from {urlparse(url).netloc}, not the bar's own website, and may list many bars. "
            f"Only include specials and events of {bar.name}, and skip anything from an article or list that "
            f"looks more than a year old.)\n")

        def check(page_url: str, page_html: str) -> None:
            # On someone else's site (a guide), only read pages that are about this bar
            if own_site or page_url == url or name_on_page(bar.name, html_to_text(page_html)):
                check_page(page_url, page_html, note)

        result["sources_used"].append(url)
        pages = collect_pages(bar, fetcher, html, url, [], max_pages=config.MAX_PAGES_PER_SEARCH_SITE)
        for page_url, page_html in pages:
            check(page_url, page_html)
        if not (config.GEMINI_PICKS_LINKS and hasattr(extractor, "pick_links")):
            return
        try:
            picked = gemini_pick_links(bar, url, html, extractor, storage, stats)
        except Exception as e:   # a Gemini hiccup here shouldn't lose the bar
            result["dropped"].append(f"Gemini couldn't pick links on {url}: {e}")
            return
        left = config.MAX_PAGES_PER_SEARCH_SITE - len(pages)
        for page_url in picked:
            if left <= 0:
                break
            if any(_norm(page_url) == _norm(done) for done in result["pages_checked"]):
                continue
            page_html = fetcher.get(page_url)
            if page_html:
                left -= 1
                check(page_url, page_html)

    # 3. Still nothing: Gemini searches Google ("{bar} {city} deals") and we dig through every website it finds
    if can_search and not found_something() and not stats.get("search_off"):
        try:
            search_urls = gemini_search(bar, fetcher, extractor, storage, stats, today)
        except GeminiQuotaError as e:   # searching isn't allowed on this key: stop trying for this run
            search_urls = []
            stats["search_off"] = str(e)
            result["dropped"].append(f"Gemini web search failed, so it's off for the rest of this run: {e}")
        except Exception as e:   # e.g. a timeout: keep going without it
            search_urls = []
            result["dropped"].append(f"Gemini web search failed: {e}")
        for url in search_urls:
            if any(_norm(url) == _norm(done) for done in result["pages_checked"]):
                continue
            html = fetcher.get(url)
            if not html:
                result["dropped"].append(f"couldn't open search result {url}")
                continue
            reached_any = True
            if _same_site(url, bar.website):
                dig_site(url, html, own_site=True)
            elif name_on_page(bar.name, html_to_text(html)):
                dig_site(url, html, own_site=False)   # another site about the bar (its other website, a guide...)
            else:
                result["dropped"].append(f"search result {url} doesn't mention {bar.name}")
        if found_something():
            result["found_by"] = "gemini_web_search"

    result["deals"] = dedupe(all_deals)
    result["events"] = dedupe_events(all_events)
    result["_home_text"] = html_to_text(home[1]) if home else ""   # for the bar's description (not saved)
    if extractor is None:
        result["status"] = "fetched_only" if reached_any else ("no_website" if not sources else "blocked_or_unreachable")
    elif found_something():
        result["status"] = "ok"
    elif not reached_any:
        result["status"] = "no_website" if not sources else "blocked_or_unreachable"
    else:
        result["status"] = "no_deals_found"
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
             "llm_calls": 0, "cache_hits": 0, "media_read": 0,
             "link_picks": 0, "web_searches": 0}
    results = []
    for i, bar in enumerate(bars, 1):
        log(f"[{i}/{len(bars)}] {bar.name} ...")
        try:
            r = process_bar(bar, fetcher, extractor, storage, stats, today)
            r.update(bar_profile(bar, r.pop("_home_text", ""), extractor, storage, stats))
        except Exception as e:  # one bad site or API hiccup shouldn't stop the whole run
            r = {"place_id": bar.place_id, "name": bar.name, "address": bar.address, "website": bar.website,
                 "latitude": bar.latitude, "longitude": bar.longitude, "hours": bar.hours,
                 "rating": bar.rating, "rating_count": bar.rating_count,
                 "status": f"error: {e}", "pages_checked": [], "media_checked": [], "sources_used": [], "found_by": None, "deals": [], "events": [],
                 "socials": {}, "dropped": []}
            r.update(bar_profile(bar, "", None, storage, stats))
        how = {"gemini_link_pick": " (Gemini picked the page)",
               "gemini_web_search": " (found with Google search)"}.get(r.get("found_by"), "")
        log(f"      {r['status']}: {len(r['deals'])} deals, {len(r['events'])} events, "
            f"{len(r['dropped'])} dropped{how}")
        stats["deals"] += len(r["deals"])
        stats["events"] += len(r["events"])
        stats["dropped"] += len(r["dropped"])
        stats["bars_with_deals"] += 1 if (r["deals"] or r["events"]) else 0
        results.append(r)

    if stats.get("search_off"):
        log(f"\nNOTE: Gemini's Google search was turned off partway through this run: {stats['search_off']}\n"
            "Gemini 3 models can only use Google Search on a billing-enabled API key. Turn on billing for "
            "your Gemini key's Google Cloud project, or set GEMINI_SEARCH_MODEL in .env to a model your key can "
            "search with.")
    return {
        "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "model": extractor.model_name if extractor else None,
        "prompt_version": config.PROMPT_VERSION,
        "stats": stats,
        "bars": results,
    }