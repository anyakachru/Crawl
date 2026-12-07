"""
Step 1 of the agent: find bars and their websites with the Google Places API (New),
so nobody has to type in a list of bars.

Google returns at most 20 places per search, so the area (a circle around
config.SEARCH_CENTER) is searched in rectangles ("tiles"). A tile that comes back
full is cut into 4 smaller tiles and those are searched too. The app does the same
thing around the user's location (PlacesBarSource.kt).
"""
import csv
import math
import re
from dataclasses import dataclass, field
from pathlib import Path

import requests

from . import config

SEARCH_URL = "https://places.googleapis.com/v1/places:searchText"
FIELDS = ("places.id,places.displayName,places.formattedAddress,places.websiteUri,places.location,"
          "places.primaryType,places.types,places.businessStatus,places.regularOpeningHours,"
          "places.rating,places.userRatingCount")

# Google's main type for places that are mainly bars. Places whose main type is something
# else (restaurant, hotel, bowling alley...) are skipped, even if they have a bar inside.
# Restaurants and hotels are never kept. Bars you want anyway go in bars.csv
# (CSV bars are never filtered out).
BAR_TYPES = {
    "bar", "bar_and_grill", "beer_garden", "brewery", "brewpub", "cocktail_bar", "gastropub",
    "hookah_bar", "irish_pub", "lounge_bar", "pub", "sports_bar", "wine_bar", "night_club", "karaoke",
    "live_music_venue",
}

PAGE_SIZE = 20          # the most Places returns per search
MAX_DEPTH = 7           # how many times a full tile can be cut into 4 (7 cuts = tiles about 400 ft wide)
METERS_PER_MILE = 1609.344


@dataclass
class BarSite:
    place_id: str
    name: str
    address: str
    website: str | None  # None if Google has no website for the bar
    extra_urls: list[str] = field(default_factory=list)   # pages to always check (from bars.csv)
    backup_urls: list[str] = field(default_factory=list)  # tried in order only if nothing was found
    latitude: float | None = None     # where the bar is (from Google), so the app can show bars its own
    longitude: float | None = None    # search missed
    types: list[str] = field(default_factory=list)   # Google's place types, e.g. ["sports_bar", "bar"]
    hours: list[str] = field(default_factory=list)   # Google's week, e.g. ["Monday: 11:00 AM – 2:00 AM", ...]
    rating: float | None = None        # Google's star rating, e.g. 3.8
    rating_count: int | None = None    # how many Google reviews, e.g. 13


def distance_meters(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    """Straight-line distance between two map points."""
    d_lat, d_lng = math.radians(lat2 - lat1), math.radians(lng2 - lng1)
    a = math.sin(d_lat / 2) ** 2 + math.cos(math.radians(lat1)) * math.cos(math.radians(lat2)) * math.sin(d_lng / 2) ** 2
    return 2 * 6_371_000 * math.asin(math.sqrt(a))


@dataclass(frozen=True)
class Tile:
    """One rectangle on the map that a single Places search covers."""
    south: float
    west: float
    north: float
    east: float
    depth: int = 0

    def distance_from(self, lat: float, lng: float) -> float:
        """Meters from a point to this tile (0 if the point is inside it)."""
        return distance_meters(lat, lng, min(max(lat, self.south), self.north), min(max(lng, self.west), self.east))

    def split(self) -> list["Tile"]:
        mid_lat, mid_lng = (self.south + self.north) / 2, (self.west + self.east) / 2
        d = self.depth + 1
        return [Tile(self.south, self.west, mid_lat, mid_lng, d), Tile(self.south, mid_lng, mid_lat, self.east, d),
                Tile(mid_lat, self.west, self.north, mid_lng, d), Tile(mid_lat, mid_lng, self.north, self.east, d)]


def tile_around(lat: float, lng: float, radius_meters: float) -> Tile:
    """The square that just fits a circle of radius_meters around a point."""
    d_lat = radius_meters / 111_320
    d_lng = radius_meters / (111_320 * math.cos(math.radians(lat)))
    return Tile(lat - d_lat, lng - d_lng, lat + d_lat, lng + d_lng)


def _search_tile(api_key: str, tile: Tile, post=requests.post) -> list[dict]:
    """One Google search: up to 20 bars inside one rectangle."""
    body = {
        "textQuery": "bars",
        "includedType": "bar",
        "pageSize": PAGE_SIZE,
        "locationRestriction": {"rectangle": {
            "low": {"latitude": tile.south, "longitude": tile.west},
            "high": {"latitude": tile.north, "longitude": tile.east},
        }},
    }
    headers = {"X-Goog-Api-Key": api_key, "X-Goog-FieldMask": FIELDS}
    resp = post(SEARCH_URL, json=body, headers=headers, timeout=config.REQUEST_TIMEOUT_SECONDS)
    if resp.status_code != 200:
        raise RuntimeError(f"Places API error {resp.status_code}: {resp.text[:300]}")
    return resp.json().get("places", [])


def find_bars_near(
        api_key: str,
        center: tuple[float, float] = config.SEARCH_CENTER,
        radius_miles: float = config.SEARCH_RADIUS_MILES,
        max_searches: int = config.MAX_PLACES_SEARCHES,
        post=requests.post,
        log=print,
) -> list[BarSite]:
    """
    Every bar Google knows within radius_miles of center, closest first.
    Stops after max_searches Google searches (each one is billed); the tiles
    nearest the center are always searched first.
    """
    if not api_key:
        raise RuntimeError("GOOGLE_PLACES_API_KEY is missing from .env")
    lat, lng = center
    radius = radius_miles * METERS_PER_MILE

    waiting = tile_around(lat, lng, radius).split()
    found: dict[str, tuple[float, BarSite]] = {}   # place id -> (meters from center, bar)
    skipped: dict[str, str] = {}                     # place id -> "Name (reason)"
    searches = 0
    while waiting and searches < max_searches:
        tile = min(waiting, key=lambda t: t.distance_from(lat, lng))
        waiting.remove(tile)
        if tile.distance_from(lat, lng) > radius:
            continue  # completely outside the circle
        searches += 1
        places = _search_tile(api_key, tile, post)
        for place in places:
            loc = place.get("location") or {}
            if "latitude" not in loc or "longitude" not in loc:
                continue
            meters = distance_meters(lat, lng, loc["latitude"], loc["longitude"])
            if meters > radius or place["id"] in found:
                continue  # tiles are square, the search area is a circle
            name = place.get("displayName", {}).get("text", "Unknown bar")
            reason = skip_reason(place)
            if reason:
                skipped[place["id"]] = f"{name} ({reason})"
                continue
            found[place["id"]] = (meters, BarSite(
                place_id=place["id"],
                name=name,
                address=place.get("formattedAddress", ""),
                website=place.get("websiteUri"),
                latitude=loc["latitude"],
                types=place.get("types", []),
                hours=(place.get("regularOpeningHours") or {}).get("weekdayDescriptions", []),
                rating=place.get("rating"),
                rating_count=place.get("userRatingCount"),
                longitude=loc["longitude"],
            ))
        if len(places) >= PAGE_SIZE and tile.depth < MAX_DEPTH:
            waiting += tile.split()  # full tile: there are probably more bars in it

    if waiting and searches >= max_searches:
        log(f"Stopped at {max_searches} Google searches; some bars farther out may be missing "
            "(raise MAX_PLACES_SEARCHES in config.py to look further).")
    log(f"Google Places: {searches} searches, {len(found)} bars within {radius_miles:g} miles, "
        f"{len(skipped)} skipped (closed, or not mainly a bar).")
    if skipped:
        log("  Skipped: " + "; ".join(sorted(skipped.values())))
    return [bar for _, bar in sorted(found.values(), key=lambda pair: pair[0])]


def skip_reason(place: dict) -> str | None:
    """Why a Google place shouldn't be scraped, or None if it should."""
    status = place.get("businessStatus", "OPERATIONAL")
    if status == "CLOSED_PERMANENTLY":
        return "permanently closed"
    if status == "CLOSED_TEMPORARILY":
        return "temporarily closed"
    if is_hotel(place):
        return "hotel"
    main_type = place.get("primaryType")
    if main_type and main_type not in BAR_TYPES:
        return main_type.replace("_", " ")   # e.g. "american restaurant", "coffee shop"
    return None   # a bar (or Google didn't say -> keep it rather than risk losing a real bar)


def is_hotel(place: dict) -> bool:
    """Hotel bars and lounges: Google lists them as hotels/lodging, or their website is a hotel page."""
    types = set(place.get("types") or []) | {place.get("primaryType") or ""}
    if types & {"hotel", "lodging", "motel", "resort_hotel", "extended_stay_hotel", "inn", "bed_and_breakfast"}:
        return True
    return "hotel" in (place.get("websiteUri") or "").lower()


def _simple(name: str) -> str:
    """"Wando's" -> "wandos", so small spelling differences don't matter."""
    return "".join(ch for ch in name.lower() if ch.isalnum())


def merge_bar_lists(csv_bars: list[BarSite], places_bars: list[BarSite]) -> list[BarSite]:
    """
    Your bars.csv bars first (they keep their ids, extra_urls and backup_urls), then every
    Google bar that isn't already in the CSV. Names are matched the same way the app does.
    """
    known = [_simple(b.name) for b in csv_bars]

    def already_listed(bar: BarSite) -> bool:
        name = _simple(bar.name)
        return any(len(name) >= 4 and len(k) >= 4 and (name in k or k in name) for k in known)

    return csv_bars + [b for b in places_bars if not already_listed(b)]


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