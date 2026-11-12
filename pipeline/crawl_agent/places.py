"""
Step 1 of the agent: find Madison bars and their websites with the
Google Places API (New), so nobody has to type in a list of bars.
"""
import csv
from dataclasses import dataclass, field
from pathlib import Path

import requests

from . import config

SEARCH_URL = "https://places.googleapis.com/v1/places:searchText"
FIELDS = "places.id,places.displayName,places.formattedAddress,places.websiteUri,nextPageToken"


@dataclass
class BarSite:
    place_id: str
    name: str
    address: str
    website: str | None  # None if Google has no website for the bar
    extra_urls: list[str] = field(default_factory=list)   # pages to always check (from bars.csv)
    backup_urls: list[str] = field(default_factory=list)  # tried in order only if nothing was found


def find_madison_bars(api_key: str, max_pages: int = 3) -> list[BarSite]:
    """Returns bars inside the downtown Madison box (up to 20 per page, 60 max)."""
    if not api_key:
        raise RuntimeError("GOOGLE_PLACES_API_KEY is missing from .env")

    (sw_lat, sw_lng), (ne_lat, ne_lng) = config.MADISON_SOUTHWEST, config.MADISON_NORTHEAST
    body = {
        "textQuery": "bars",
        "includedType": "bar",
        "pageSize": 20,
        "locationRestriction": {
            "rectangle": {
                "low": {"latitude": sw_lat, "longitude": sw_lng},
                "high": {"latitude": ne_lat, "longitude": ne_lng},
            }
        },
    }
    headers = {"X-Goog-Api-Key": api_key, "X-Goog-FieldMask": FIELDS}

    bars: list[BarSite] = []
    for _ in range(max_pages):
        resp = requests.post(SEARCH_URL, json=body, headers=headers, timeout=config.REQUEST_TIMEOUT_SECONDS)
        if resp.status_code != 200:
            raise RuntimeError(f"Places API error {resp.status_code}: {resp.text[:300]}")
        data = resp.json()
        for place in data.get("places", []):
            bars.append(
                BarSite(
                    place_id=place["id"],
                    name=place.get("displayName", {}).get("text", "Unknown bar"),
                    address=place.get("formattedAddress", ""),
                    website=place.get("websiteUri"),
                )
            )
        token = data.get("nextPageToken")
        if not token:
            break
        body["pageToken"] = token
    return bars


def load_bars_csv(path: str | Path) -> list[BarSite]:
    """
    No Places key? List bars by hand in a CSV instead:
        bar_id,name,address,website,extra_urls,backup_urls
        kk,Kollege Klub,529 N Lake St,https://example.com,https://example.com/specials/downtown,
    Use the same bar_id as MockData.kt so deals line up with the app's bars.
    Leave website blank if the bar has none. extra_urls is optional: pages the agent
    should always read (separate several with spaces), for sites where it can't
    find the deals by following links on its own.
    backup_urls is optional too (separate with spaces): only if the website + extra_urls
    found no deals or events, the agent tries the first backup, then the next, and so on,
    stopping at the first one that has something.
    """
    bars: list[BarSite] = []
    with open(path, newline="", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            bar_id = (row.get("bar_id") or "").strip()
            name = (row.get("name") or "").strip()
            if not bar_id or not name:
                continue  # skip blank/incomplete rows
            bars.append(BarSite(
                place_id=bar_id,
                name=name,
                address=(row.get("address") or "").strip(),
                website=(row.get("website") or "").strip() or None,
                extra_urls=(row.get("extra_urls") or "").split(),
                backup_urls=(row.get("backup_urls") or "").split(),
            ))
    return bars