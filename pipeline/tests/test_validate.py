from crawl_agent.validate import clean_deals, dedupe, normalize_days, normalize_time

PAGE = """Kollege Klub
Thirsty Thursday: $3 rail mixers 8–10pm
Taco Tuesdays – $2 tacos all night"""


def test_real_deal_is_kept():
    raw = [{"title": "$3 Rail Mixers", "days": ["Thursday"], "start_time": "8pm", "end_time": "10pm",
            "price": 3, "evidence": "Thirsty Thursday: $3 rail mixers 8-10pm"}]
    kept, dropped = clean_deals(raw, PAGE, "https://kk.example")
    assert len(kept) == 1 and not dropped
    assert kept[0]["start_time"] == "20:00" and kept[0]["end_time"] == "22:00"
    assert kept[0]["source_url"] == "https://kk.example"


def test_made_up_deal_is_dropped():
    raw = [{"title": "Free Pizza", "days": ["Friday"], "evidence": "Free pizza every Friday"}]
    kept, dropped = clean_deals(raw, PAGE, "u")
    assert kept == [] and "evidence not found" in dropped[0]


def test_deal_without_days_is_dropped():
    raw = [{"title": "Tacos", "days": ["someday"], "evidence": "Taco Tuesdays"}]
    kept, _ = clean_deals(raw, PAGE, "u")
    assert kept == []


def test_days_are_normalized():
    assert normalize_days(["thurs", "Mon", "Tuesdays"]) == ["Monday", "Tuesday", "Thursday"]
    assert normalize_days(["daily", "Friday"]) == ["Daily"]
    assert normalize_days("Wed") == ["Wednesday"]


def test_times_are_normalized():
    assert normalize_time("20:00") == "20:00"
    assert normalize_time("8:30 PM") == "20:30"
    assert normalize_time("12am") == "00:00"
    assert normalize_time("late") is None
    assert normalize_time("25:00") is None


def test_dedupe_same_deal_from_two_pages():
    d = {"title": "Tacos", "days": ["Tuesday"]}
    assert len(dedupe([d, dict(d)])) == 1




def test_time_with_seconds_and_zone_is_fixed():
    assert normalize_time("17:00:00.000Z") == "17:00"
    assert normalize_time("21:30:00") == "21:30"


def test_split_deal_is_merged_back_together():
    # What gemini-3.5-flash-lite actually returned: one deal split in two
    raw = [
        {"title": "Taco Tuesday", "days": ["Tuesday"], "evidence": "Taco Tuesday: $2 tacos 5-9pm",
         "description": "$2 tacos", "start_time": "17:00:00.000Z"},
        {"title": "Taco Tuesday", "days": ["Tuesday"], "evidence": "Taco Tuesday: $2 tacos 5-9pm",
         "description": "$2 tacos", "end_time": "21:00:00.000Z", "price": 2},
    ]
    kept, _ = clean_deals(raw, "Taco Tuesday: $2 tacos 5-9pm", "u")
    deals = dedupe(kept)
    assert len(deals) == 1
    assert deals[0]["start_time"] == "17:00" and deals[0]["end_time"] == "21:00"
    assert deals[0]["price"] == 2


def test_price_must_appear_in_evidence():
    page = "Get 10% off our sandwich platters. Every Friday, grab $9 pitchers all day. Kids breakfast available weekends."
    raw = [
        {"title": "Platters", "days": ["Daily"], "price": 0.1, "evidence": "Get 10% off our sandwich platters."},
        {"title": "Pitchers", "days": ["Friday"], "price": 9, "evidence": "Every Friday, grab $9 pitchers all day."},
        {"title": "Kids breakfast", "days": ["Saturday"], "price": 10, "evidence": "Kids breakfast available weekends."},
    ]
    kept, _ = clean_deals(raw, page, "u")
    prices = {d["title"]: d["price"] for d in kept}
    assert prices == {"Platters": None, "Pitchers": 9.0, "Kids breakfast": None}