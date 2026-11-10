from crawl_agent.publish import deal_doc_id, event_doc_id, plan_publish

DEAL = {"title": "$9 Pitchers", "days": ["Friday"], "start_time": None, "end_time": None, "price": 9.0,
        "description": "", "evidence": "Every Friday, grab $9 pitchers", "source_url": "u"}
TRIVIA = {"title": "Tuesday Trivia", "type": "trivia", "days": ["Tuesday"], "date": None,
          "start_time": "20:00", "end_time": None, "price": None, "description": "",
          "evidence": "Trivia every Tuesday", "source_url": "u"}
SHOW = {"title": "The Madtown Band", "type": "live_music", "days": [], "date": "2026-11-14",
        "start_time": "21:00", "end_time": None, "price": 10.0, "description": "",
        "evidence": "Live music Nov 14", "source_url": "u"}


def output(*bars):
    return {"generated_at": "2026-11-03T01:00:00+00:00", "bars": list(bars)}


def bar(bar_id, status, deals=(), events=()):
    return {"place_id": bar_id, "name": bar_id.title(), "website": None, "status": status,
            "deals": list(deals), "events": list(events)}


def test_doc_ids_are_stable_and_safe():
    assert deal_doc_id("greatdane", DEAL) == "greatdane__9-pitchers-friday"
    assert event_doc_id("kk", TRIVIA) == "kk__tuesday-trivia-tuesday"
    assert event_doc_id("kk", SHOW) == "kk__the-madtown-band-2026-11-14"


def test_deals_and_events_are_written_with_bar_info():
    plan = plan_publish(output(bar("greatdane", "ok", [DEAL], [TRIVIA, SHOW])), {})
    doc = plan["deals"]["greatdane__9-pitchers-friday"]
    assert doc["bar_id"] == "greatdane" and doc["bar_name"] == "Greatdane" and doc["price"] == 9.0
    assert set(plan["events"]) == {"greatdane__tuesday-trivia-tuesday", "greatdane__the-madtown-band-2026-11-14"}
    assert plan["events"]["greatdane__tuesday-trivia-tuesday"]["type"] == "trivia"
    status = plan["bar_status"]["greatdane"]
    assert status["deal_count"] == 1 and status["event_count"] == 2
    assert plan["delete"] == {"deals": [], "events": []}


def test_things_that_disappeared_from_site_are_deleted():
    existing = {"deals": {"greatdane": {"greatdane__9-pitchers-friday", "greatdane__old-special-monday"}},
                "events": {"greatdane": {"greatdane__old-show-2026-11-01"}}}
    plan = plan_publish(output(bar("greatdane", "ok", [DEAL], [TRIVIA])), existing)
    assert plan["delete"] == {"deals": ["greatdane__old-special-monday"],
                              "events": ["greatdane__old-show-2026-11-01"]}


def test_bar_with_nothing_now_has_old_items_removed():
    existing = {"deals": {"kk": {"kk__old-tuesday"}}, "events": {"kk": {"kk__karaoke-thursday"}}}
    plan = plan_publish(output(bar("kk", "no_deals_found")), existing)
    assert plan["deals"] == {} and plan["delete"] == {"deals": ["kk__old-tuesday"], "events": ["kk__karaoke-thursday"]}


def test_failed_bar_keeps_its_old_items():
    existing = {"deals": {"paradise": {"paradise__happy-hour-daily"}},
                "events": {"paradise": {"paradise__trivia-monday"}}}
    plan = plan_publish(output(bar("paradise", "blocked_or_unreachable")), existing)
    assert plan["delete"] == {"deals": [], "events": []}
    assert plan["bar_status"]["paradise"]["status"] == "blocked_or_unreachable"


def test_old_output_without_events_still_publishes():
    old_bar = {"place_id": "kk", "name": "KK", "website": None, "status": "ok", "deals": [DEAL]}
    plan = plan_publish(output(old_bar), {})
    assert len(plan["deals"]) == 1 and plan["events"] == {}



def test_hours_are_published_on_bar_status_only_when_found():
    hours = [{"day": "Monday", "open": "16:00", "close": "02:00", "closed": False, "source_url": "home"}]
    with_hours = dict(bar("kk", "ok"), hours=hours)
    plan = plan_publish(output(with_hours, bar("wandos", "ok")), {})
    assert plan["bar_status"]["kk"]["hours"] == [{"day": "Monday", "open": "16:00", "close": "02:00", "closed": False}]
    assert plan["bar_status"]["kk"]["hours_source"] == "home"
    assert "hours" not in plan["bar_status"]["wandos"]      # not found this run -> old hours kept in Firestore