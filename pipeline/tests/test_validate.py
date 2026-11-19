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

# --- events ---
from datetime import date

from crawl_agent.validate import clean_events, dedupe_events

TODAY = date(2026, 11, 9)
EVENT_PAGE = """Tuesday Trivia every week at 8pm, free to play!
Live music: The Madtown Band, Nov 14 at 9pm, $10 cover
Karaoke Thursdays 9pm-1am"""


def test_recurring_event_is_kept():
    raw = [{"title": "Tuesday Trivia", "type": "trivia", "days": ["Tuesdays"], "date": None,
            "start_time": "8pm", "evidence": "Tuesday Trivia every week at 8pm"}]
    kept, dropped = clean_events(raw, EVENT_PAGE, "u", TODAY)
    assert not dropped
    assert kept[0]["days"] == ["Tuesday"] and kept[0]["date"] is None and kept[0]["start_time"] == "20:00"


def test_one_time_event_keeps_date_and_cover():
    raw = [{"title": "The Madtown Band", "type": "live_music", "days": [], "date": "2026-11-14",
            "start_time": "21:00", "price": 10, "evidence": "Live music: The Madtown Band, Nov 14 at 9pm, $10 cover"}]
    kept, _ = clean_events(raw, EVENT_PAGE, "u", TODAY)
    assert kept[0]["date"] == "2026-11-14" and kept[0]["days"] == [] and kept[0]["price"] == 10.0


def test_past_event_is_dropped():
    raw = [{"title": "Old Show", "type": "live_music", "days": [], "date": "2026-10-01",
            "evidence": "Live music: The Madtown Band, Nov 14 at 9pm"}]
    kept, dropped = clean_events(raw, EVENT_PAGE, "u", TODAY)
    assert kept == [] and "past" in dropped[0]


def test_made_up_event_is_dropped():
    raw = [{"title": "Bingo", "type": "bingo", "days": ["Monday"], "evidence": "Bingo every Monday"}]
    kept, dropped = clean_events(raw, EVENT_PAGE, "u", TODAY)
    assert kept == [] and "evidence not found" in dropped[0]


def test_unknown_event_type_becomes_other():
    raw = [{"title": "Karaoke", "type": "singalong", "days": ["Thursday"], "evidence": "Karaoke Thursdays 9pm-1am"}]
    kept, _ = clean_events(raw, EVENT_PAGE, "u", TODAY)
    assert kept[0]["type"] == "other"


def test_event_cover_must_be_in_evidence():
    raw = [{"title": "Trivia", "type": "trivia", "days": ["Tuesday"], "price": 5,
            "evidence": "Tuesday Trivia every week at 8pm, free to play!"}]
    kept, _ = clean_events(raw, EVENT_PAGE, "u", TODAY)
    assert kept[0]["price"] is None


def test_split_event_is_merged():
    a = {"title": "Karaoke", "days": ["Thursday"], "date": None, "start_time": "21:00", "end_time": None}
    b = {"title": "karaoke", "days": ["Thursday"], "date": None, "start_time": None, "end_time": "01:00"}
    merged = dedupe_events([a, b])
    assert len(merged) == 1 and merged[0]["end_time"] == "01:00"


# --- duplicates across days ---

def test_same_deal_on_different_days_is_merged():
    deals = dedupe([
        {"title": "$4 Nutrl", "days": ["Thursday"], "price": 4.0, "start_time": None, "end_time": None},
        {"title": "$4 Nutrl", "days": ["Friday"], "price": 4.0, "start_time": None, "end_time": None},
        {"title": "$4 Nutrl", "days": ["Thursday", "Friday"], "price": 4.0, "start_time": None, "end_time": None},
        {"title": "$3 Nutrl", "days": ["Tuesday"], "price": 3.0, "start_time": None, "end_time": None},
    ])
    assert [(d["title"], d["days"]) for d in deals] == [("$4 Nutrl", ["Thursday", "Friday"]), ("$3 Nutrl", ["Tuesday"])]


def test_price_in_title_and_all_seven_days_merge_into_daily():
    week = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]
    deals = dedupe([
        {"title": "Brat Lunch Special", "days": ["Daily"], "price": None},
        {"title": "$10 Brat Lunch Special", "days": week, "price": 10.0},
    ])
    assert len(deals) == 1 and deals[0]["title"] == "$10 Brat Lunch Special" and deals[0]["days"] == ["Daily"]
    assert normalize_days(week) == ["Daily"]


def test_different_times_stay_separate():
    deals = dedupe([
        {"title": "Happy Hour", "days": ["Monday"], "start_time": "15:00", "end_time": "18:00"},
        {"title": "Happy Hour", "days": ["Friday"], "start_time": "14:00", "end_time": "17:00"},
    ])
    assert len(deals) == 2


def test_deals_quoting_the_same_text_are_merged():
    quote = "$4 Busch, Miller Lite, & Coors Light Tallboys"
    deals = dedupe([
        {"title": "$4 Busch, Miller Lite, & Coors Light Tallboys", "days": ["Daily"], "price": 4.0, "evidence": quote},
        {"title": "$4 Tallboys", "days": ["Daily"], "price": 4.0, "evidence": quote + "."},
    ])
    assert len(deals) == 1
