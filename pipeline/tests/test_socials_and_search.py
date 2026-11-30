from datetime import date

from crawl_agent import config
from crawl_agent.agent import run_agent
from crawl_agent.llm import GeminiQuotaError, city_of
from crawl_agent.places import BarSite, fixed_website
from crawl_agent.publish import plan_publish
from crawl_agent.scraper import find_social_links
from crawl_agent.storage import Storage


class Fetcher:
    def __init__(self, sites):
        self.sites = sites

    def get(self, url):
        return self.sites.get(url)

    def get_media(self, url):
        return None


class NoDealsLLM:
    model_name = "fake"

    def __init__(self, search_error=None):
        self.search_error, self.searches = search_error, 0

    def transcribe(self, *a):
        return ""

    def extract(self, *a, **k):
        return {"deals": [], "events": []}

    def pick_links(self, *a):
        return []

    def search_pages(self, bar_name, address):
        self.searches += 1
        if self.search_error:
            raise self.search_error
        return []


HOME = ('<a href="https://www.instagram.com/kkmadison/">IG</a>'
        '<a href="https://instagram.com/p/abc123">a post</a>'
        '<a href="https://www.facebook.com/sharer/sharer.php?u=x">share</a>'
        '<a href="https://m.facebook.com/TheKollegeKlub?ref=page">FB</a>'
        '<a href="https://twitter.com/kkmadison">X</a><p>Welcome to the KK</p>')


def test_social_links_are_profiles_not_posts_or_share_buttons():
    assert find_social_links(HOME, "https://kk.example/") == {
        "instagram": "https://www.instagram.com/kkmadison/",
        "facebook": "https://m.facebook.com/TheKollegeKlub",
        "x": "https://twitter.com/kkmadison",
    }
    assert find_social_links("<a href='/about'>About</a>", "https://kk.example/") == {}


def test_agent_saves_socials_from_the_bars_site():
    bar = BarSite("kk", "Kollege Klub", "529 N Lake St, Madison, WI 53703, USA", "https://kk.example/")
    out = run_agent([bar], Fetcher({"https://kk.example/": HOME}), NoDealsLLM(), Storage(),
                    log=lambda *_: None, today=date(2026, 11, 30))
    assert out["bars"][0]["socials"]["instagram"] == "https://www.instagram.com/kkmadison/"


def test_search_is_turned_off_for_the_run_when_the_key_cant_search():
    bars = [BarSite(f"b{i}", f"Bar Number {i}", "1 Main St, Madison, WI 53703, USA", f"https://b{i}.example/")
            for i in range(3)]
    sites = {f"https://b{i}.example/": "<p>Welcome</p>" for i in range(3)}
    llm = NoDealsLLM(search_error=GeminiQuotaError("Gemini API error 429: limit: 0"))
    lines = []
    out = run_agent(bars, Fetcher(sites), llm, Storage(), log=lines.append, today=date(2026, 11, 30))
    assert llm.searches == 1                      # tried once, then stopped wasting time
    assert out["stats"]["search_off"]
    assert any("billing" in line for line in lines)


def test_city_for_the_search():
    assert city_of("529 N Lake St, Madison, WI 53703, USA") == "Madison"
    assert city_of("322 W Johnson St, Madison, WI 53703") == "Madison"
    assert city_of("somewhere") == "somewhere"


def test_wrong_website_is_fixed():
    assert fixed_website("The Kollege Klub", "http://www.thekollegeklub.com/") == config.WEBSITE_FIXES["Kollege Klub"]
    assert fixed_website("Red Rock Saloon", "https://redrock.example/") == "https://redrock.example/"


def test_socials_are_published_only_when_found():
    def bar(bar_id, socials):
        return {"place_id": bar_id, "name": bar_id, "address": "a", "status": "no_deals_found",
                "deals": [], "events": [], "socials": socials}
    plan = plan_publish({"generated_at": "t", "bars": [bar("kk", {"instagram": "https://instagram.com/kk"}),
                                                        bar("rr", {})]}, {})
    assert plan["bar_status"]["kk"]["socials"] == {"instagram": "https://instagram.com/kk"}
    assert "socials" not in plan["bar_status"]["rr"]
