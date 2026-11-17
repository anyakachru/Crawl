"""
Run the Crawl deals agent.

    python run.py --bars-only      # just list Madison bars + websites (no scraping, no LLM)
    python run.py --no-llm         # visit sites and save page text, no LLM calls
    python run.py --limit 3        # full run on the first 3 bars (good first test)
    python run.py                  # full run -> output/deals.json
    python run.py --bars-file bars.csv   # use your own bar list instead of Google Places
    python run.py --bars-file bars.csv --publish   # also upload the deals to Firestore
"""
import argparse
import json

from crawl_agent import config
from crawl_agent.agent import run_agent
from crawl_agent.llm import GeminiExtractor
from crawl_agent.places import find_bars_near, load_bars_csv, merge_bar_lists
from crawl_agent.scraper import PoliteFetcher
from crawl_agent.storage import Storage


def main() -> None:
    parser = argparse.ArgumentParser(description="Find Madison bar deals with an LLM.")
    parser.add_argument("--limit", type=int, help="only process the first N bars")
    parser.add_argument("--bars-only", action="store_true", help="list bars + websites and stop")
    parser.add_argument("--no-llm", action="store_true", help="fetch pages but don't call the LLM")
    parser.add_argument("--bars-file", help="CSV of bars (bar_id,name,address,website) instead of Google Places")
    parser.add_argument("--add-nearby", action="store_true",
                            help="with --bars-file: also add every bar Google Places finds near SEARCH_CENTER")
    parser.add_argument("--publish", action="store_true", help="also upload the deals to Firebase Firestore")
    args = parser.parse_args()


    if args.bars_file:
        bars = load_bars_csv(args.bars_file)
        if args.add_nearby:
            bars = merge_bar_lists(bars, find_bars_near(config.GOOGLE_PLACES_API_KEY))
    else:
        bars = find_bars_near(config.GOOGLE_PLACES_API_KEY)
    if args.limit:
        bars = bars[: args.limit]
    print(f"Found {len(bars)} bars.\n")

    if args.bars_only:
        for b in bars:
            print(f"- {b.name:35} {b.website or '(no website)'}")
        return

    extractor = None if args.no_llm else GeminiExtractor(config.GEMINI_API_KEY)
    storage = Storage(config.CACHE_DB_PATH)
    try:
        output = run_agent(bars, PoliteFetcher(), extractor, storage)
    finally:
        storage.close()

    config.OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    config.OUTPUT_PATH.write_text(json.dumps(output, indent=2))

    s = output["stats"]
    print(
        f"\nDone: {s['deals']} deals and {s.get('events', 0)} events from {s['bars_with_deals']}/{s['bars']} bars, "
        f"{s['dropped']} dropped by validation, {s.get('media_read', 0)} images/PDFs read, "
        f"{s['llm_calls']} LLM calls ({s.get('link_picks', 0)} link picks, {s.get('web_searches', 0)} web searches), "
        f"{s['cache_hits']} cache hits."
    )
    print(f"Saved to {config.OUTPUT_PATH}")

    if args.publish:
        from crawl_agent.publish import publish_to_firestore
        print("Publishing to Firestore...", publish_to_firestore(output))


if __name__ == "__main__":
    main()