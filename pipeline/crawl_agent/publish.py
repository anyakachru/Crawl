"""
Step 6: publish deals to Firebase Firestore so the Android app can read them live.

Firestore layout (what the app reads):
  deals/{bar_id}__{deal-slug}   one document per deal
  bar_status/{bar_id}           when each bar was last checked + its status

Rules for updating:
  - Bars scraped successfully ("ok" / "no_deals_found"): their deals are replaced,
    so specials a bar stopped offering disappear from the app.
  - Bars that failed this run (blocked, error, ...): their old deals are KEPT,
    so one bad run doesn't wipe the app.

Publish the latest output/deals.json without re-scraping:
    python -m crawl_agent.publish
"""
import json
import re
from collections import defaultdict

from . import config

DEALS = "deals"
BAR_STATUS = "bar_status"
SUCCESS_STATUSES = {"ok", "no_deals_found"}
BATCH_LIMIT = 400  # Firestore allows max 500 writes per batch


def deal_doc_id(bar_id: str, deal: dict) -> str:
    """Stable id, so re-publishing the same deal updates it instead of duplicating it."""
    slug = re.sub(r"[^a-z0-9]+", "-", f"{deal['title']} {' '.join(deal['days'])}".lower()).strip("-")
    return f"{bar_id}__{slug[:80]}"


def plan_publish(output: dict, existing_ids_by_bar: dict[str, set[str]]):
    """
    Pure logic (easy to test): what to write and what to delete.
    Returns (bar_status_docs, deal_docs, delete_ids).
    """
    updated_at = output["generated_at"]
    bar_docs: dict[str, dict] = {}
    deal_docs: dict[str, dict] = {}
    delete_ids: list[str] = []

    for bar in output["bars"]:
        bar_id = bar["place_id"]
        bar_docs[bar_id] = {
            "bar_id": bar_id,
            "name": bar["name"],
            "website": bar.get("website"),
            "status": bar["status"],
            "deal_count": len(bar["deals"]),
            "checked_at": updated_at,
        }
        if bar["status"] not in SUCCESS_STATUSES:
            continue  # failed this run: leave its existing deals alone

        new_ids = set()
        for deal in bar["deals"]:
            doc_id = deal_doc_id(bar_id, deal)
            new_ids.add(doc_id)
            deal_docs[doc_id] = {**deal, "bar_id": bar_id, "bar_name": bar["name"], "updated_at": updated_at}
        delete_ids.extend(sorted(existing_ids_by_bar.get(bar_id, set()) - new_ids))

    return bar_docs, deal_docs, delete_ids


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

    existing: dict[str, set[str]] = defaultdict(set)
    for doc in db.collection(DEALS).select(["bar_id"]).stream():
        existing[doc.get("bar_id")].add(doc.id)

    bar_docs, deal_docs, delete_ids = plan_publish(output, existing)

    writes = [("set", BAR_STATUS, i, d) for i, d in bar_docs.items()]
    writes += [("set", DEALS, i, d) for i, d in deal_docs.items()]
    writes += [("delete", DEALS, i, None) for i in delete_ids]
    for start in range(0, len(writes), BATCH_LIMIT):
        batch = db.batch()
        for op, collection, doc_id, data in writes[start:start + BATCH_LIMIT]:
            ref = db.collection(collection).document(doc_id)
            batch.set(ref, data) if op == "set" else batch.delete(ref)
        batch.commit()

    return {"deals_written": len(deal_docs), "deals_deleted": len(delete_ids), "bars": len(bar_docs)}


if __name__ == "__main__":
    data = json.loads(config.OUTPUT_PATH.read_text())
    print(publish_to_firestore(data))