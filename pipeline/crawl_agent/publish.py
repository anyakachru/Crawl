"""
Step 6: publish deals and events to Firebase Firestore so the Android app can read them live.

Firestore layout (what the app reads):
  deals/{bar_id}__{slug}        one document per deal
  events/{bar_id}__{slug}       one document per event (trivia, live music, ...)
  bar_status/{bar_id}           when each bar was last checked + its status

Rules for updating:
  - Bars scraped successfully ("ok" / "no_deals_found"): their deals and events are
    replaced, so things a bar stopped offering disappear from the app.
  - Bars that failed this run (blocked, error, ...): their old deals/events are KEPT,
    so one bad run doesn't wipe the app.

Publish the latest output/deals.json without re-scraping:
    python -m crawl_agent.publish
"""
import json
import re
from collections import defaultdict

from . import config

DEALS = "deals"
EVENTS = "events"
BAR_STATUS = "bar_status"
SUCCESS_STATUSES = {"ok", "no_deals_found"}
BATCH_LIMIT = 400  # Firestore allows max 500 writes per batch


def _slug(text: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")[:80]


def deal_doc_id(bar_id: str, deal: dict) -> str:
    """Stable id, so re-publishing the same deal updates it instead of duplicating it."""
    return f"{bar_id}__{_slug(deal['title'] + ' ' + ' '.join(deal['days']))}"


def event_doc_id(bar_id: str, event: dict) -> str:
    """Recurring: title + days. One-time: title + date."""
    when = event.get("date") or " ".join(event.get("days") or [])
    return f"{bar_id}__{_slug(event['title'] + ' ' + when)}"


def plan_publish(output: dict, existing: dict[str, dict[str, set[str]]]) -> dict:
    """
    Pure logic (easy to test): what to write and what to delete.
    existing = {"deals": {bar_id: {doc ids}}, "events": {bar_id: {doc ids}}}
    Returns {"bar_status": {...}, "deals": {...}, "events": {...},
             "delete": {"deals": [...], "events": [...]}}
    """
    updated_at = output["generated_at"]
    plan = {"bar_status": {}, DEALS: {}, EVENTS: {}, "delete": {DEALS: [], EVENTS: []}}

    for bar in output["bars"]:
        bar_id = bar["place_id"]
        deals = bar.get("deals", [])
        events = bar.get("events", [])
        plan["bar_status"][bar_id] = {
            "bar_id": bar_id,
            "name": bar["name"],
            "address": bar.get("address", ""),
            "website": bar.get("website"),
            "status": bar["status"],
            "deal_count": len(deals),
            "event_count": len(events),
            "checked_at": updated_at,
        }
        if bar.get("rating") is not None and bar.get("rating_count"):   # Google's stars, for bars the app missed
            plan["bar_status"][bar_id]["rating"] = bar["rating"]
            plan["bar_status"][bar_id]["rating_count"] = bar["rating_count"]
        if bar.get("hours"):   # Google's opening hours for the week, for bars the app's own search missed
            plan["bar_status"][bar_id]["hours"] = bar["hours"]
        if bar.get("categories"):
            plan["bar_status"][bar_id]["categories"] = bar["categories"]
        if bar.get("description"):
            plan["bar_status"][bar_id]["description"] = bar["description"]
        if bar.get("latitude") is not None and bar.get("longitude") is not None:
            plan["bar_status"][bar_id]["latitude"] = bar["latitude"]    # lets the app show bars its own
            plan["bar_status"][bar_id]["longitude"] = bar["longitude"]  # Google search missed
        if bar.get("socials"):   # only when found, so a run that can't reach the site keeps the old links
            plan["bar_status"][bar_id]["socials"] = bar["socials"]
        if bar["status"] not in SUCCESS_STATUSES:
            continue  # failed this run: leave its existing deals/events alone

        for collection, items, make_id in ((DEALS, deals, deal_doc_id), (EVENTS, events, event_doc_id)):
            new_ids = set()
            for item in items:
                doc_id = make_id(bar_id, item)
                new_ids.add(doc_id)
                plan[collection][doc_id] = {**item, "bar_id": bar_id, "bar_name": bar["name"],
                                            "updated_at": updated_at}
            old_ids = existing.get(collection, {}).get(bar_id, set())
            plan["delete"][collection].extend(sorted(old_ids - new_ids))

    return plan


def publish_to_firestore(output: dict, key_path=config.FIREBASE_KEY_PATH) -> dict:
    """Writes the plan to Firestore. Needs the service-account key file from Firebase."""
    import firebase_admin  # imported here so tests and non-publishing runs don't need it
    from firebase_admin import credentials, firestore

    if not key_path.exists():
        raise RuntimeError(
            f"Firebase key not found at {key_path}. Download it from Firebase console > "
            "Project settings > Service accounts > Generate new private key, and save it as firebase-key.json."
        )
    if not firebase_admin._apps:
        firebase_admin.initialize_app(credentials.Certificate(str(key_path)))
    db = firestore.client()

    existing: dict[str, dict[str, set[str]]] = {DEALS: defaultdict(set), EVENTS: defaultdict(set)}
    for collection in (DEALS, EVENTS):
        for doc in db.collection(collection).select(["bar_id"]).stream():
            existing[collection][doc.get("bar_id")].add(doc.id)

    plan = plan_publish(output, existing)

    writes = [("set", BAR_STATUS, i, d) for i, d in plan["bar_status"].items()]
    for collection in (DEALS, EVENTS):
        writes += [("set", collection, i, d) for i, d in plan[collection].items()]
        writes += [("delete", collection, i, None) for i in plan["delete"][collection]]
    for start in range(0, len(writes), BATCH_LIMIT):
        batch = db.batch()
        for op, collection, doc_id, data in writes[start:start + BATCH_LIMIT]:
            ref = db.collection(collection).document(doc_id)
            if op == "delete":
                batch.delete(ref)
            else:   # bar_status is merged, so links found in an earlier run aren't wiped
                batch.set(ref, data, merge=(collection == BAR_STATUS))
        batch.commit()

    return {
        "deals_written": len(plan[DEALS]),
        "events_written": len(plan[EVENTS]),
        "deleted": len(plan["delete"][DEALS]) + len(plan["delete"][EVENTS]),
        "bars": len(plan["bar_status"]),
    }


if __name__ == "__main__":
    data = json.loads(config.OUTPUT_PATH.read_text())
    print(publish_to_firestore(data))