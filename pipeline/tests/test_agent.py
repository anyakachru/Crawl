from datetime import date

from crawl_agent.agent import run_agent
from crawl_agent.llm import parse_gemini_response
from crawl_agent.places import BarSite
from crawl_agent.storage import Storage

TODAY = date(2026, 11, 9)

SITES = {
    "https://kk.example/": '<a href="/specials">Specials</a><p>Welcome</p>',
    "https://kk.example/specials": "<p>Thirsty Thursday: $3 rail mixers 8-10pm</p>"
                                   "<p>Trivia every Tuesday at 8pm</p>",
    "https://quiet.example/": "<p>We are a bar. Come visit.</p>",
}


class FakeFetcher:
    def __init__(self, sites, media=None):
        self.sites = sites
        self.media = media or {}   # url -> (bytes, mime)

    def get(self, url):
        return self.sites.get(url)

    def get_media(self, url):
        return self.media.get(url)


class FakeLLM:
    model_name = "fake-model"

    def __init__(self):
        self.calls = 0

    def transcribe(self, bar_name, data, mime):
        self.calls += 1
        return data.decode()   # the fake "image" bytes are just its text

    def extract(self, bar_name, url, page_text, address=""):
        self.calls += 1
        return {
            "deals": [
                {"title": "$3 Rail Mixers", "days": ["Thursday"], "start_time": "20:00", "end_time": "22:00",
                 "price": 3, "evidence": "Thirsty Thursday: $3 rail mixers 8-10pm"},
                {"title": "Free Shots", "days": ["Friday"], "evidence": "free shots all night"},  # made up
            ],
            "events": [
                {"title": "Tuesday Trivia", "type": "trivia", "days": ["Tuesday"], "date": None,
                 "start_time": "20:00", "evidence": "Trivia every Tuesday at 8pm"},
                {"title": "Comedy Night", "type": "comedy", "days": ["Friday"], "date": None,
                 "evidence": "comedy every friday"},  # made up
            ],
        }


BARS = [
    BarSite("p1", "Kollege Klub", "529 N Lake St", "https://kk.example/"),
    BarSite("p2", "Quiet Bar", "1 Main St", "https://quiet.example/"),
    BarSite("p3", "No Site Bar", "2 Main St", None),
    BarSite("p4", "Down Bar", "3 Main St", "https://down.example/"),
]


def run(llm, storage=None, sites=SITES):
    return run_agent(BARS, FakeFetcher(sites), llm, storage or Storage(), log=lambda *_: None, today=TODAY)


def test_full_run_statuses_and_validation():
    llm = FakeLLM()
    out = run(llm)
    by_name = {b["name"]: b for b in out["bars"]}

    kk = by_name["Kollege Klub"]
    assert kk["status"] == "ok"
    assert [d["title"] for d in kk["deals"]] == ["$3 Rail Mixers"]   # fake deal dropped
    assert kk["deals"][0]["source_url"] == "https://kk.example/specials"
    assert [e["title"] for e in kk["events"]] == ["Tuesday Trivia"]  # fake event dropped
    assert kk["events"][0]["type"] == "trivia" and kk["events"][0]["days"] == ["Tuesday"]

    assert by_name["Quiet Bar"]["status"] == "no_deals_found"
    assert by_name["No Site Bar"]["status"] == "no_website"
    assert by_name["Down Bar"]["status"] == "blocked_or_unreachable"
    assert llm.calls == 2   # KK home ("Specials" link) + KK specials page; Quiet Bar has no deal/event words
    assert out["stats"]["events"] == 1


def test_bar_with_only_events_counts_as_ok():
    class EventsOnly(FakeLLM):
        def extract(self, bar_name, url, page_text, address=""):
            return {"deals": [], "events": super().extract(bar_name, url, page_text, address)["events"]}

    out = run(EventsOnly())
    kk = out["bars"][0]
    assert kk["deals"] == [] and len(kk["events"]) == 1 and kk["status"] == "ok"


def test_second_run_uses_cache_not_llm():
    storage, llm = Storage(), FakeLLM()
    run(llm, storage)
    out = run(llm, storage)
    assert llm.calls == 2                       # nothing new on the second run
    assert out["stats"]["cache_hits"] == 2 and out["stats"]["llm_calls"] == 0
    assert out["stats"]["events"] == 1          # events come back from the cache too


def test_changed_page_calls_llm_again():
    storage, llm = Storage(), FakeLLM()
    run(llm, storage)
    changed = dict(SITES)
    changed["https://kk.example/specials"] += "<p>New: $5 pitchers Monday</p>"
    run(llm, storage, changed)
    assert llm.calls == 3                       # only the changed page is re-read


def test_old_cached_answers_without_events_still_work():
    storage, llm = Storage(), FakeLLM()
    text = "Thirsty Thursday: $3 rail mixers 8-10pm\nTrivia every Tuesday at 8pm"
    h = storage.save_page("https://kk.example/specials", text)
    from crawl_agent import config
    storage.save_extraction("https://kk.example/specials", h, "fake-model", config.PROMPT_VERSION,
                            [{"title": "$3 Rail Mixers", "days": ["Thursday"],
                              "evidence": "Thirsty Thursday: $3 rail mixers 8-10pm"}])  # old list format
    out = run(llm, storage)
    assert [d["title"] for d in out["bars"][0]["deals"]] == ["$3 Rail Mixers"]


def test_no_llm_mode_only_fetches():
    out = run_agent(BARS[:1], FakeFetcher(SITES), None, Storage(), log=lambda *_: None)
    assert out["bars"][0]["status"] == "fetched_only"
    assert len(out["bars"][0]["pages_checked"]) == 2


def test_one_broken_bar_does_not_stop_the_run():
    class ExplodingFetcher(FakeFetcher):
        def get(self, url):
            if "kk" in url:
                raise ValueError("boom")
            return super().get(url)

    out = run_agent(BARS, ExplodingFetcher(SITES), FakeLLM(), Storage(), log=lambda *_: None)
    assert out["bars"][0]["status"].startswith("error")
    assert out["bars"][0]["events"] == []
    assert len(out["bars"]) == 4


def test_parse_gemini_response():
    good = {"candidates": [{"content": {"parts": [{"text": '{"deals": [{"title": "x"}], "events": [{"title": "y"}]}'}]}}]}
    assert parse_gemini_response(good) == {"deals": [{"title": "x"}], "events": [{"title": "y"}], "hours": []}
    no_events = {"candidates": [{"content": {"parts": [{"text": '{"deals": [{"title": "x"}]}'}]}}]}
    assert parse_gemini_response(no_events) == {"deals": [{"title": "x"}], "events": [], "hours": []}
    empty = {"deals": [], "events": [], "hours": []}
    assert parse_gemini_response({}) == empty
    assert parse_gemini_response({"candidates": [{"content": {"parts": [{"text": "not json"}]}}]}) == empty


# --- following links more than one level deep (e.g. Nitty Gritty) ---
from crawl_agent import config
from crawl_agent.agent import collect_pages

DEEP_SITE = {
    "https://gritty.example/": '<a href="/specials-events/">Specials & Events</a><a href="/about">About</a>',
    "https://gritty.example/specials-events/": '<p>Choose a location</p>'
        '<a href="/downtown-specials/">Downtown specials</a><a href="/middleton-specials/">Middleton specials</a>',
    "https://gritty.example/downtown-specials/": "<p>Monday: $5 burgers and $3 Spotted Cow pints</p>",
    "https://gritty.example/middleton-specials/": "<p>Monday: $6 burgers</p>",
}
GRITTY = BarSite("nittygritty", "The Nitty Gritty", "223 N Frances St, Madison, WI", "https://gritty.example/")


class DeepLLM(FakeLLM):
    def __init__(self):
        super().__init__()
        self.addresses = []

    def extract(self, bar_name, url, page_text, address=""):
        self.calls += 1
        self.addresses.append(address)
        if "downtown" not in url:
            return {"deals": [], "events": []}
        return {"deals": [{"title": "$5 Burgers", "days": ["Monday"], "price": 5,
                           "evidence": "Monday: $5 burgers and $3 Spotted Cow pints"}], "events": []}


def test_follows_links_two_levels_deep():
    urls = [u for u, _ in collect_pages(GRITTY, FakeFetcher(DEEP_SITE), DEEP_SITE["https://gritty.example/"])]
    assert "https://gritty.example/downtown-specials/" in urls      # 2 clicks from the homepage
    assert "https://gritty.example/about" not in urls                # not deal-looking


def test_deep_deal_is_found_and_address_is_sent_to_llm():
    llm = DeepLLM()
    out = run_agent([GRITTY], FakeFetcher(DEEP_SITE), llm, Storage(), log=lambda *_: None, today=TODAY)
    assert [d["title"] for d in out["bars"][0]["deals"]] == ["$5 Burgers"]
    assert out["bars"][0]["deals"][0]["source_url"] == "https://gritty.example/downtown-specials/"
    assert set(llm.addresses) == {"223 N Frances St, Madison, WI"}


def test_depth_one_would_have_missed_it(monkeypatch):
    monkeypatch.setattr(config, "MAX_LINK_DEPTH", 1)
    urls = [u for u, _ in collect_pages(GRITTY, FakeFetcher(DEEP_SITE), DEEP_SITE["https://gritty.example/"])]
    assert "https://gritty.example/downtown-specials/" not in urls


def test_extra_urls_from_csv_are_always_read():
    hidden = dict(DEEP_SITE)
    hidden["https://gritty.example/secret-deals"] = "<p>$2 Tuesday tacos</p>"   # not linked from anywhere
    bar = BarSite("nittygritty", "The Nitty Gritty", "", "https://gritty.example/",
                  extra_urls=["https://gritty.example/secret-deals"])
    urls = [u for u, _ in collect_pages(bar, FakeFetcher(hidden), hidden["https://gritty.example/"])]
    assert urls[1] == "https://gritty.example/secret-deals"            # read right after the homepage


def test_page_limit_and_no_repeats(monkeypatch):
    monkeypatch.setattr(config, "MAX_PAGES_PER_BAR", 3)
    site = {"https://x.example/": "".join(f'<a href="/specials{i}">Specials {i}</a>' for i in range(10))
                                  + '<a href="https://www.x.example/specials0/">Specials again</a>'}
    site.update({f"https://x.example/specials{i}": '<a href="/">Home</a><a href="/specials0">Specials</a>'
                 for i in range(10)})
    urls = [u for u, _ in collect_pages(BarSite("x", "X", "", "https://x.example/"), FakeFetcher(site),
                                        site["https://x.example/"])]
    assert len(urls) == 3 and len(set(urls)) == 3


# --- specials posted as images / PDFs (e.g. Nitty Gritty "Nightly Drink Specials") ---

IMG = "https://images.getbento.com/acct/media/XkCJ_downtowndrinkspecials.jpg"
IMAGE_SITE = {
    "https://gritty.example/": '<a href="/specials-events/">Specials & Events</a>'
                               '<a href="/parties-private-events/">Parties & Private Events</a>'
                               '<a href="/order-online/">Order Online</a>',
    "https://gritty.example/specials-events/": '<a href="/event/happy-hour/">Nifty Fifty Happy Hour</a>'
                                               '<a href="/event/nightly-drink-specials/">Nightly Drink Specials</a>'
                                               '<a href="/event/power-hour/">Power Hour</a>',
    "https://gritty.example/event/happy-hour/": "<p>Nifty Fifty Happy Hour</p><p>Monday - Friday</p>"
                                                "<p>3 - 5:30 PM</p><p>50% OFF all draft beers</p>",
    "https://gritty.example/event/nightly-drink-specials/": f'<img src="{IMG}" alt="">',
    "https://gritty.example/event/power-hour/": "<p>Power Hour 10-11pm $2 rails</p>",
}
IMAGE_TEXT = "DOWNTOWN DRINK SPECIALS\nMONDAY $4 Spotted Cow pints\nTUESDAY $5 Long Islands"


class ImageLLM(FakeLLM):
    def extract(self, bar_name, url, page_text, address=""):
        self.calls += 1
        if url != IMG:
            return {"deals": [], "events": []}
        return {"deals": [
            {"title": "$4 Spotted Cow", "days": ["Monday"], "price": 4, "evidence": "MONDAY $4 Spotted Cow pints"},
            {"title": "$1 Shots", "days": ["Friday"], "price": 1, "evidence": "FRIDAY $1 shots"},  # not in image
        ], "events": []}


def run_image_site(llm, storage=None):
    fetcher = FakeFetcher(IMAGE_SITE, media={IMG: (IMAGE_TEXT.encode(), "image/jpeg")})
    bar = BarSite("nittygritty", "The Nitty Gritty", "223 N Frances St", "https://gritty.example/")
    return run_agent([bar], fetcher, llm, storage or Storage(), log=lambda *_: None, today=TODAY)


def test_deals_inside_an_image_are_found():
    out = run_image_site(ImageLLM())
    bar = out["bars"][0]
    assert [d["title"] for d in bar["deals"]] == ["$4 Spotted Cow"]          # made-up "$1 Shots" dropped
    assert bar["deals"][0]["source_url"] == "https://gritty.example/event/nightly-drink-specials/"
    assert bar["media_checked"] == [IMG]
    assert out["stats"]["media_read"] == 1


def test_image_is_only_sent_to_gemini_once():
    storage, llm = Storage(), ImageLLM()
    run_image_site(llm, storage)
    first = llm.calls
    out = run_image_site(llm, storage)
    assert llm.calls == first and out["stats"]["media_read"] == 0             # transcription came from cache


def test_power_hour_followed_and_party_pages_skipped():
    out = run_image_site(ImageLLM())
    pages = out["bars"][0]["pages_checked"]
    assert "https://gritty.example/event/power-hour/" in pages
    assert "https://gritty.example/event/happy-hour/" in pages
    assert not any("parties" in p or "order-online" in p for p in pages)


def test_broken_image_does_not_lose_other_deals():
    class Flaky(ImageLLM):
        def transcribe(self, bar_name, data, mime):
            raise RuntimeError("Gemini busy")

        def extract(self, bar_name, url, page_text, address=""):
            if "power-hour" in url:
                return {"deals": [{"title": "$2 Rails", "days": ["Daily"], "price": 2,
                                   "evidence": "Power Hour 10-11pm $2 rails"}], "events": []}
            return super().extract(bar_name, url, page_text, address)

    bar = run_image_site(Flaky())["bars"][0]
    assert [d["title"] for d in bar["deals"]] == ["$2 Rails"]
    assert any("couldn't read image" in r for r in bar["dropped"])


# --- backup_urls: tried one by one, only while nothing has been found ---

BACKUP_SITE = {
    "https://redrock.example/": "<p>Welcome to Red Rock Saloon</p>",                       # no deals here
    "https://redrock.example/hh-specials": "<p>Happy Hour Mon-Fri 3-7pm $3 domestic bottles</p>",
    "https://redrock.example/never": "<p>Thursday $1 tacos</p>",
}


class BackupLLM(FakeLLM):
    def extract(self, bar_name, url, page_text, address=""):
        self.calls += 1
        if "hh-specials" in url:
            return {"deals": [{"title": "$3 Domestic Bottles", "days": ["Monday", "Tuesday", "Wednesday",
                               "Thursday", "Friday"], "price": 3,
                               "evidence": "Happy Hour Mon-Fri 3-7pm $3 domestic bottles"}], "events": []}
        if "never" in url:
            return {"deals": [{"title": "$1 Tacos", "days": ["Thursday"], "price": 1,
                               "evidence": "Thursday $1 tacos"}], "events": []}
        return {"deals": [], "events": []}


def test_backup_is_tried_when_website_has_nothing_and_stops_at_first_hit():
    bar = BarSite("redrock", "Red Rock Saloon", "322 W Johnson St", "https://redrock.example/",
                  backup_urls=["https://down.example/", "https://redrock.example/hh-specials",
                               "https://redrock.example/never"])
    out = run_agent([bar], FakeFetcher(BACKUP_SITE), BackupLLM(), Storage(), log=lambda *_: None, today=TODAY)
    r = out["bars"][0]
    assert [d["title"] for d in r["deals"]] == ["$3 Domestic Bottles"]          # third backup never needed
    assert r["sources_used"] == ["https://redrock.example/", "https://redrock.example/hh-specials"]
    assert any("couldn't open https://down.example/" in d for d in r["dropped"])  # unreachable backup skipped
    assert r["status"] == "ok"


def test_backups_not_used_when_website_already_has_deals():
    bar = BarSite("p1", "Kollege Klub", "529 N Lake St", "https://kk.example/",
                  backup_urls=["https://redrock.example/never"])
    sites = {**SITES, **BACKUP_SITE}
    r = run_agent([bar], FakeFetcher(sites), FakeLLM(), Storage(), log=lambda *_: None, today=TODAY)["bars"][0]
    assert r["sources_used"] == ["https://kk.example/"]
    assert "https://redrock.example/never" not in r["pages_checked"]


def test_bar_with_only_backup_urls_and_no_website():
    bar = BarSite("redrock", "Red Rock Saloon", "", None, backup_urls=["https://redrock.example/hh-specials"])
    r = run_agent([bar], FakeFetcher(BACKUP_SITE), BackupLLM(), Storage(), log=lambda *_: None, today=TODAY)["bars"][0]
    assert r["status"] == "ok" and len(r["deals"]) == 1


# --- opening hours ---

HOURS_SITE = {
    "https://hours.example/": "<p>Welcome!</p><footer>Mon-Thu 4pm-2am | Fri-Sat 11am-2:30am | Sun Closed</footer>",
}
HOURS_EVIDENCE = "Mon-Thu 4pm-2am"


class HoursLLM(FakeLLM):
    def extract(self, bar_name, url, page_text, address=""):
        self.calls += 1
        hours = [{"day": d, "open": "16:00", "close": "02:00", "closed": False, "evidence": HOURS_EVIDENCE}
                 for d in ("Monday", "Tuesday", "Wednesday", "Thursday")]
        hours.append({"day": "Sunday", "open": None, "close": None, "closed": True, "evidence": "Sun Closed"})
        hours.append({"day": "Friday", "open": "11:00", "close": "03:00", "closed": False,
                      "evidence": "Fri open till 3am"})                      # made up -> dropped
        return {"deals": [], "events": [], "hours": hours}


def test_hours_are_found_validated_and_ordered():
    bar = BarSite("h", "Hours Bar", "", "https://hours.example/")
    out = run_agent([bar], FakeFetcher(HOURS_SITE), HoursLLM(), Storage(), log=lambda *_: None, today=TODAY)
    r = out["bars"][0]
    assert [h["day"] for h in r["hours"]] == ["Monday", "Tuesday", "Wednesday", "Thursday", "Sunday"]
    assert r["hours"][0]["open"] == "16:00" and r["hours"][0]["close"] == "02:00"
    assert r["hours"][-1]["closed"] is True and r["hours"][-1]["open"] is None
    assert any("hours for Friday" in d for d in r["dropped"])
    assert out["stats"]["bars_with_hours"] == 1


def test_page_with_only_hours_still_goes_to_llm():
    from crawl_agent.agent import looks_like_deals
    assert looks_like_deals("Open Tuesday through Sunday, 4 PM to close")
    assert looks_like_deals("Hours: Mon-Fri")
    assert not looks_like_deals("We are a bar. Come visit.")