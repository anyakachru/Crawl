from crawl_agent.places import find_bars_near, skip_reason

CENTER = (43.0731, -89.4012)


def place(i, primary_type="bar", status="OPERATIONAL", types=None, website="https://x.example", name=None):
    p = {"id": f"p{i}", "displayName": {"text": name or f"Place {i}"}, "websiteUri": website,
         "location": {"latitude": CENTER[0] + i * 0.001, "longitude": CENTER[1]}, "businessStatus": status,
         "types": types or [primary_type or "bar"]}
    if primary_type:
        p["primaryType"] = primary_type
    return p


def test_bars_pubs_and_clubs_are_kept():
    for t in ("bar", "pub", "sports_bar", "night_club", "brewpub", "wine_bar"):
        assert skip_reason(place(1, t)) is None


def test_restaurants_are_skipped_even_with_bar_in_the_name():
    assert skip_reason(place(1, "american_restaurant")) == "american restaurant"
    assert skip_reason(place(1, "restaurant", name="Settle Down Tavern")) == "restaurant"


def test_hotels_are_skipped():
    assert skip_reason(place(1, "hotel")) == "hotel"
    assert skip_reason(place(1, "bar", types=["bar", "lodging"])) == "hotel"
    assert skip_reason(place(1, "bar", website="https://www.concoursehotel.com/bar")) == "hotel"
    assert skip_reason(place(1, "bar", website="https://www.marriott.com/en-us/hotels/msnac/dining/")) == "hotel"


def test_closed_places_are_skipped():
    assert skip_reason(place(1, "bar", "CLOSED_PERMANENTLY")) == "permanently closed"
    assert skip_reason(place(1, "bar", "CLOSED_TEMPORARILY")) == "temporarily closed"


def test_place_without_a_main_type_is_kept():
    assert skip_reason(place(1, None)) is None


def test_search_only_returns_open_bars_and_lists_what_was_skipped():
    places = [place(1, "bar"), place(2, "italian_restaurant"), place(3, "pub", "CLOSED_PERMANENTLY"),
              place(4, "pub"), place(5, "lounge_bar", types=["lounge_bar", "hotel"])]

    class Resp:
        status_code = 200

        def json(self):
            return {"places": places}

    logs = []
    bars = find_bars_near("key", CENTER, 3.0, max_searches=1, post=lambda *a, **k: Resp(), log=logs.append)
    assert [b.place_id for b in bars] == ["p1", "p4"]
    assert "3 skipped" in logs[-2]
    assert "Place 2 (italian restaurant)" in logs[-1] and "Place 5 (hotel)" in logs[-1]
