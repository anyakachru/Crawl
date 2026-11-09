from crawl_agent.publish import deal_doc_id, plan_publish

DEAL = {"title": "$9 Pitchers", "days": ["Friday"], "start_time": None, "end_time": None, "price": 9.0,
        "description": "", "evidence": "Every Friday, grab $9 pitchers", "source_url": "u"}


def output(*bars):
    return {"generated_at": "2026-11-03T01:00:00+00:00", "bars": list(bars)}


def bar(bar_id, status, deals):
    return {"place_id": bar_id, "name": bar_id.title(), "website": None, "status": status, "deals": deals}


def test_doc_id_is_stable_and_safe():
    assert deal_doc_id("greatdane", DEAL) == "greatdane__9-pitchers-friday"
    assert deal_doc_id("greatdane", DEAL) == deal_doc_id("greatdane", dict(DEAL))


def test_new_deals_are_written_with_bar_info():
    bars, deals, deletes = plan_publish(output(bar("greatdane", "ok", [DEAL])), {})
    doc = deals["greatdane__9-pitchers-friday"]
    assert doc["bar_id"] == "greatdane" and doc["bar_name"] == "Greatdane" and doc["price"] == 9.0
    assert doc["updated_at"] == "2026-11-03T01:00:00+00:00"
    assert bars["greatdane"]["deal_count"] == 1 and deletes == []


def test_deal_that_disappeared_from_site_is_deleted():
    existing = {"greatdane": {"greatdane__9-pitchers-friday", "greatdane__old-special-monday"}}
    _, _, deletes = plan_publish(output(bar("greatdane", "ok", [DEAL])), existing)
    assert deletes == ["greatdane__old-special-monday"]


def test_bar_with_no_deals_now_has_old_deals_removed():
    existing = {"kk": {"kk__old-tuesday"}}
    _, deals, deletes = plan_publish(output(bar("kk", "no_deals_found", [])), existing)
    assert deals == {} and deletes == ["kk__old-tuesday"]


def test_failed_bar_keeps_its_old_deals():
    existing = {"paradise": {"paradise__happy-hour-daily"}}
    bars, deals, deletes = plan_publish(output(bar("paradise", "blocked_or_unreachable", [])), existing)
    assert deletes == [] and deals == {}
    assert bars["paradise"]["status"] == "blocked_or_unreachable"   # app can still show "last checked"