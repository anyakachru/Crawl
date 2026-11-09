"""
The agent loop: for every bar -> visit site -> find deal pages -> LLM -> validate -> save.
"""
from datetime import datetime, timezone

from . import config
from .llm import DealExtractor
from .places import BarSite
from .scraper import PoliteFetcher, find_deal_links, html_to_text
from .storage import Storage
from .validate import clean_deals, dedupe

# Cheap pre-check: skip the LLM for pages that obviously have no deals.
DEAL_HINTS = ("$", "special", "happy hour", "half off", "half-price", "deal", "pitcher", "% off", "bogo")


def looks_like_deals(text: str) -> bool:
    lower = text.lower()
    return any(hint in lower for hint in DEAL_HINTS)


def process_bar(
        bar: BarSite,
        fetcher: PoliteFetcher,
        extractor: DealExtractor | None,
        storage: Storage,
        stats: dict,
) -> dict:
    result = {
        "place_id": bar.place_id,
        "name": bar.name,
        "address": bar.address,
        "website": bar.website,
        "status": "",
        "pages_checked": [],
        "deals": [],
        "dropped": [],
    }
    if not bar.website:
        result["status"] = "no_website"
        return result

    home_html = fetcher.get(bar.website)
    if home_html is None:
        result["status"] = "blocked_or_unreachable"
        return result

    pages = [(bar.website, home_html)]
    for link in find_deal_links(home_html, bar.website):
        html = fetcher.get(link)
        if html:
            pages.append((link, html))

    all_deals: list[dict] = []
    for url, html in pages:
        text = html_to_text(html)
        result["pages_checked"].append(url)
        page_hash = storage.save_page(url, text)

        if extractor is None or not looks_like_deals(text):
            continue

        raw = storage.get_extraction(url, page_hash, extractor.model_name, config.PROMPT_VERSION)
        if raw is not None:
            stats["cache_hits"] += 1
        else:
            raw = extractor.extract_deals(bar.name, url, text)
            stats["llm_calls"] += 1
            storage.save_extraction(url, page_hash, extractor.model_name, config.PROMPT_VERSION, raw)

        kept, dropped = clean_deals(raw, text, url)
        all_deals.extend(kept)
        result["dropped"].extend(dropped)

    result["deals"] = dedupe(all_deals)
    if extractor is None:
        result["status"] = "fetched_only"
    else:
        result["status"] = "ok" if result["deals"] else "no_deals_found"
    return result


def run_agent(
        bars: list[BarSite],
        fetcher: PoliteFetcher,
        extractor: DealExtractor | None,
        storage: Storage,
        log=print,
) -> dict:
    stats = {"bars": len(bars), "bars_with_deals": 0, "deals": 0, "dropped": 0, "llm_calls": 0, "cache_hits": 0}
    results = []
    for i, bar in enumerate(bars, 1):
        log(f"[{i}/{len(bars)}] {bar.name} ...")
        try:
            r = process_bar(bar, fetcher, extractor, storage, stats)
        except Exception as e:  # one bad site or API hiccup shouldn't stop the whole run
            r = {"place_id": bar.place_id, "name": bar.name, "address": bar.address, "website": bar.website,
                 "status": f"error: {e}", "pages_checked": [], "deals": [], "dropped": []}
        log(f"      {r['status']}: {len(r['deals'])} deals, {len(r['dropped'])} dropped")
        stats["deals"] += len(r["deals"])
        stats["dropped"] += len(r["dropped"])
        stats["bars_with_deals"] += 1 if r["deals"] else 0
        results.append(r)

    return {
        "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "model": extractor.model_name if extractor else None,
        "prompt_version": config.PROMPT_VERSION,
        "stats": stats,
        "bars": results,
    }