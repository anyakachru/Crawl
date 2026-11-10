"""
Step 4 of the agent: don't trust the LLM blindly.

Every deal must include "evidence" copied from the page. If that text isn't
really on the page, the LLM probably made the deal up, so we drop it.
We also clean up days, times, and prices into one consistent format.
"""
import re
from datetime import date, timedelta

WEEKDAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]
_DAY_LOOKUP = {d.lower(): d for d in WEEKDAYS}
_DAY_LOOKUP.update({d[:3].lower(): d for d in WEEKDAYS})
_DAY_LOOKUP.update({"tues": "Tuesday", "wed": "Wednesday", "thur": "Thursday", "thurs": "Thursday",
                    "daily": "Daily", "everyday": "Daily", "every day": "Daily"})


def _squash(text: str) -> str:
    """Lowercase, straight quotes, single spaces: so small formatting differences don't matter."""
    text = text.replace("\u2019", "'").replace("\u2018", "'").replace("\u201c", '"').replace("\u201d", '"')
    text = text.replace("\u2013", "-").replace("\u2014", "-")
    return re.sub(r"\s+", " ", text).strip().lower()


def evidence_is_on_page(evidence: str, page_text: str) -> bool:
    ev = _squash(evidence)
    return len(ev) >= 4 and ev in _squash(page_text)


def normalize_days(days) -> list[str]:
    if isinstance(days, str):
        days = [days]
    out: list[str] = []
    for d in days or []:
        day = _DAY_LOOKUP.get(str(d).strip().lower().rstrip("s"), _DAY_LOOKUP.get(str(d).strip().lower()))
        if day and day not in out:
            out.append(day)
    if "Daily" in out:
        return ["Daily"]
    return sorted(out, key=WEEKDAYS.index)


def normalize_time(value) -> str | None:
    """'20:00', '8pm', '8:30 PM', '17:00:00.000Z' -> 'HH:MM' (24h). Anything else -> None."""
    if not value:
        return None
    text = str(value).strip().lower()
    # Models sometimes add seconds / a time zone: "17:00:00.000Z" -> "17:00"
    text = re.sub(r"^(\d{1,2}:\d{2}):\d{2}(\.\d+)?(z|[+-]\d{2}:?\d{2})?$", r"\1", text)
    m = re.fullmatch(r"(\d{1,2})(?::(\d{2}))?\s*([ap]\.?m\.?)?", text)
    if not m:
        return None
    hour, minute, ampm = int(m.group(1)), int(m.group(2) or 0), m.group(3)
    if ampm:
        if hour < 1 or hour > 12:
            return None
        hour = hour % 12 + (12 if ampm.startswith("p") else 0)
    if hour > 23 or minute > 59:
        return None
    return f"{hour:02d}:{minute:02d}"


def normalize_price(value) -> float | None:
    try:
        price = float(value)
    except (TypeError, ValueError):
        return None
    return round(price, 2) if 0 <= price <= 500 else None


def price_in_evidence(price: float, evidence: str) -> bool:
    """True if the evidence shows this dollar amount (e.g. "$5" or "$5.00" for 5.0)."""
    amounts = re.findall(r"\$\s*(\d+(?:\.\d{1,2})?)", evidence)
    return any(abs(float(a) - price) < 0.01 for a in amounts)


def clean_deals(raw_deals: list[dict], page_text: str, source_url: str) -> tuple[list[dict], list[str]]:
    """Returns (kept deals, reasons for each dropped deal)."""
    kept: list[dict] = []
    dropped: list[str] = []
    for raw in raw_deals:
        title = str(raw.get("title") or "").strip()
        evidence = str(raw.get("evidence") or "").strip()
        days = normalize_days(raw.get("days"))

        if not title:
            dropped.append("missing title")
            continue
        if not evidence_is_on_page(evidence, page_text):
            dropped.append(f"'{title}': evidence not found on page (possible hallucination)")
            continue
        if not days:
            dropped.append(f"'{title}': no valid days")
            continue

        # The quote being real doesn't mean the LLM read the price right
        # (e.g. "10% off" -> 0.1). Only keep a price the evidence actually shows.
        price = normalize_price(raw.get("price"))
        if price is not None and not price_in_evidence(price, evidence):
            price = None

        kept.append({
            "title": title[:80],
            "description": str(raw.get("description") or "").strip()[:200],
            "days": days,
            "start_time": normalize_time(raw.get("start_time")),
            "end_time": normalize_time(raw.get("end_time")),
            "price": price,
            "evidence": evidence[:200],
            "source_url": source_url,
        })
    return kept, dropped


def dedupe(deals: list[dict]) -> list[dict]:
    """
    Merges duplicates of the same special (same title + days), e.g. found on two
    pages, or split by the LLM into one entry with the start time and another
    with the end time. Missing fields are filled in from the duplicates.
    """
    merged: dict[tuple, dict] = {}
    for d in deals:
        key = (d["title"].lower(), tuple(d["days"]))
        if key not in merged:
            merged[key] = dict(d)
            continue
        kept = merged[key]
        for field, value in d.items():
            if kept.get(field) in (None, "") and value not in (None, ""):
                kept[field] = value
    return list(merged.values())

# ---------------------------------------------------------------------------
# Events (trivia, live music, karaoke, ...)
# ---------------------------------------------------------------------------

EVENT_TYPES = {"trivia", "karaoke", "live_music", "dj", "watch_party", "dancing",
               "bingo", "open_mic", "comedy", "other"}
MAX_DAYS_AHEAD = 90  # one-time events further out than this are probably misread dates


def normalize_event_date(value, today: date) -> date | None:
    """'2026-11-14' -> date, only if it's today or within the next MAX_DAYS_AHEAD days."""
    if not value:
        return None
    try:
        d = date.fromisoformat(str(value).strip()[:10])
    except ValueError:
        return None
    return d if today <= d <= today + timedelta(days=MAX_DAYS_AHEAD) else None


def clean_events(raw_events: list[dict], page_text: str, source_url: str,
                 today: date | None = None) -> tuple[list[dict], list[str]]:
    """Same idea as clean_deals: keep only events the page really shows. Returns (kept, dropped reasons)."""
    today = today or date.today()
    kept: list[dict] = []
    dropped: list[str] = []
    for raw in raw_events:
        title = str(raw.get("title") or "").strip()
        evidence = str(raw.get("evidence") or "").strip()

        if not title:
            dropped.append("event missing title")
            continue
        if not evidence_is_on_page(evidence, page_text):
            dropped.append(f"event '{title}': evidence not found on page (possible hallucination)")
            continue

        event_date = normalize_event_date(raw.get("date"), today)
        days = [] if event_date else normalize_days(raw.get("days"))
        if not event_date and not days:
            reason = "date is in the past or unreadable" if raw.get("date") else "no valid days or date"
            dropped.append(f"event '{title}': {reason}")
            continue

        event_type = str(raw.get("type") or "other").strip().lower()
        price = normalize_price(raw.get("price"))
        if price is not None and not price_in_evidence(price, evidence):
            price = None

        kept.append({
            "title": title[:80],
            "type": event_type if event_type in EVENT_TYPES else "other",
            "description": str(raw.get("description") or "").strip()[:200],
            "days": days,                                              # recurring events
            "date": event_date.isoformat() if event_date else None,    # one-time events
            "start_time": normalize_time(raw.get("start_time")),
            "end_time": normalize_time(raw.get("end_time")),
            "price": price,
            "evidence": evidence[:200],
            "source_url": source_url,
        })
    return kept, dropped


def dedupe_events(events: list[dict]) -> list[dict]:
    """Same event found on two pages (or split by the LLM) -> one entry, missing fields filled in."""
    merged: dict[tuple, dict] = {}
    for e in events:
        key = (e["title"].lower(), tuple(e["days"]), e["date"])
        if key not in merged:
            merged[key] = dict(e)
            continue
        kept = merged[key]
        for field, value in e.items():
            if kept.get(field) in (None, "") and value not in (None, ""):
                kept[field] = value
    return list(merged.values())


# ---------------------------------------------------------------------------
# Opening hours
# ---------------------------------------------------------------------------

def clean_hours(raw_hours: list[dict], page_text: str, source_url: str) -> tuple[list[dict], list[str]]:
    """
    Keeps hours whose evidence is really on the page. "Daily" becomes all 7 days.
    Returns (kept, dropped reasons). Each kept item: {day, open, close, closed, source_url}.
    """
    kept: list[dict] = []
    dropped: list[str] = []
    for raw in raw_hours:
        days = normalize_days(raw.get("day"))
        if days == ["Daily"]:
            days = list(WEEKDAYS)
        evidence = str(raw.get("evidence") or "").strip()
        if not days:
            dropped.append(f"hours: unreadable day '{raw.get('day')}'")
            continue
        if not evidence_is_on_page(evidence, page_text):
            dropped.append(f"hours for {days[0]}: evidence not found on page (possible hallucination)")
            continue
        closed = bool(raw.get("closed"))
        open_time, close_time = normalize_time(raw.get("open")), normalize_time(raw.get("close"))
        if not closed and not (open_time and close_time):
            dropped.append(f"hours for {days[0]}: missing open or close time")
            continue
        for day in days:
            kept.append({"day": day, "open": None if closed else open_time,
                         "close": None if closed else close_time, "closed": closed, "source_url": source_url})
    return kept, dropped


def merge_hours(hours: list[dict]) -> list[dict]:
    """One entry per weekday, Monday first. The first page that listed a day wins (homepage is read first)."""
    by_day: dict[str, dict] = {}
    for h in hours:
        by_day.setdefault(h["day"], h)
    return [by_day[d] for d in WEEKDAYS if d in by_day]