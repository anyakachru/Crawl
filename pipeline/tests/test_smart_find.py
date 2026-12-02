from datetime import date

from crawl_agent.agent import name_on_page, run_agent
from crawl_agent.llm import search_result_urls
from crawl_agent.places import BarSite
from crawl_agent.scraper import all_site_links, is_unreadable
from crawl_agent.storage import Storage

TODAY = date(2026, 11, 16)
DEAL = "Tuesday: $3 Coors Banquets and $4 Don Julio shots"


class Fetcher:
    def __init__(self, sites):
        self.sites = sites

    def get(self, url):
        return self.sites.get(url)

    def get_media(self, url):
        return None

    def resolve(self, url):
        return url.replace("https://redirect.example/", "https://")


class SmartLLM:
    model_name = "fake"

    def __init__(self, picks=(), search=()):
        self.picks, self.search = list(picks), list(search)
        self.calls = {"extract": 0, "pick": 0, "search": 0}
        self.notes = []

    def transcribe(self, *a):
        return ""

    def extract(self, bar_name, url, page_text, address=""):
        self.calls["extract"] += 1
        if page_text.startswith("(This page is from"):
            self.notes.append(url)
        if DEAL.lower() in page_text.lower():
            return {"deals": [{"title": "$3 Coors Banquets", "days": ["Tuesday"], "price": 3, "evidence": DEAL}],
                    "events": []}
        return {"deals": [], "events": []}

    def pick_links(self, bar_name, links):
        self.calls["pick"] += 1
        self.offered = links
        return self.picks

    def search_pages(self, bar_name, address):
        self.calls["search"] += 1
        return self.search


def run(bar, sites, llm, storage=None):
    return run_agent([bar], Fetcher(sites), llm, storage or Storage(), log=lambda *_: None, today=TODAY)


RED_ROCK = BarSite("rr", "Red Rock Saloon", "322 W Johnson St", "https://redrock.example/")
HOME = {"https://redrock.example/": '<a href="/about">About</a><a href="/whats-on">Whats On</a>'
                                    '<p>Welcome to Red Rock</p>',
        "https://redrock.example/whats-on": f"<p>{DEAL}</p>"}


def test_gemini_picks_a_link_the_keyword_search_missed():
    llm = SmartLLM(picks=["https://redrock.example/whats-on"])
    r = run(RED_ROCK, HOME, llm)["bars"][0]
    assert [d["title"] for d in r["deals"]] == ["$3 Coors Banquets"]
    assert r["found_by"] == "gemini_link_pick" and llm.calls["search"] == 0
    assert ("Whats On", "https://redrock.example/whats-on") in llm.offered


def test_made_up_links_are_ignored_by_the_real_client():
    from crawl_agent.llm import GeminiExtractor
    g = GeminiExtractor("key")
    g._generate = lambda body: {"candidates": [{"content": {"parts": [{"text":
        '{"urls": ["https://redrock.example/whats-on", "https://redrock.example/invented"]}'}]}}]}
    links = [("Whats On", "https://redrock.example/whats-on")]
    assert g.pick_links("Red Rock", links) == ["https://redrock.example/whats-on"]


def test_web_search_used_when_the_site_has_nothing():
    sites = {"https://redrock.example/": "<p>Welcome</p>",
             "https://guide.example/madison-bars": f"<h2>Red Rock Saloon</h2><p>{DEAL}</p><h2>Other Bar</h2>"}
    llm = SmartLLM(search=["https://redirect.example/guide.example/madison-bars"])
    out = run(RED_ROCK, sites, llm)
    r = out["bars"][0]
    assert r["found_by"] == "gemini_web_search" and len(r["deals"]) == 1
    assert r["deals"][0]["source_url"] == "https://guide.example/madison-bars"
    assert llm.notes == ["https://guide.example/madison-bars"]   # Gemini was told to only take Red Rock's deals
    assert out["stats"]["web_searches"] == 1


def test_bar_without_a_website_is_found_by_search():
    bar = BarSite("pauls", "Paul's Club", "204 State St", None)
    sites = {"https://news.example/pauls": f"<p>Paul's Club specials. {DEAL}</p>"}
    r = run(bar, sites, SmartLLM(search=["https://news.example/pauls"]))["bars"][0]
    assert r["status"] == "ok" and r["found_by"] == "gemini_web_search"


def test_facebook_website_goes_straight_to_search():
    bar = BarSite("vb", "Village Bar", "", "https://m.facebook.com/TheVillageBar/")
    sites = {"https://vb.example/specials": f"<p>Village Bar: {DEAL}</p>"}
    llm = SmartLLM(search=["https://www.facebook.com/x", "https://vb.example/specials"])
    r = run(bar, sites, llm)["bars"][0]
    assert r["status"] == "ok" and r["pages_checked"] == ["https://vb.example/specials"]


def test_search_digs_through_the_links_of_each_website_it_finds():
    sites = {"https://redrock.example/": "<p>Welcome</p>",
             "https://redrock-madison.example/": '<p>Red Rock Saloon</p><a href="/specials">Specials</a>'
                                                 '<a href="/the-bar">The Bar</a>',
             "https://redrock-madison.example/specials": "<p>Red Rock Saloon food: $5 burgers Monday</p>",
             "https://redrock-madison.example/the-bar": f"<p>Red Rock Saloon drinks. {DEAL}</p>"}
    llm = SmartLLM(search=["https://redrock-madison.example/"], picks=["https://redrock-madison.example/the-bar"])
    r = run(RED_ROCK, sites, llm)["bars"][0]
    assert r["found_by"] == "gemini_web_search" and len(r["deals"]) == 1
    assert "https://redrock-madison.example/specials" in r["pages_checked"]   # clicked its deal link
    assert "https://redrock-madison.example/the-bar" in r["pages_checked"]    # Gemini picked this one


def test_guide_site_pages_about_other_bars_are_skipped():
    sites = {"https://redrock.example/": "<p>Welcome</p>",
             "https://guide.example/": '<p>Red Rock Saloon is great</p><a href="/specials-kk">KK specials</a>',
             "https://guide.example/specials-kk": f"<p>Kollege Klub: {DEAL}</p>"}
    r = run(RED_ROCK, sites, SmartLLM(search=["https://guide.example/"]))["bars"][0]
    assert r["deals"] == [] and "https://guide.example/specials-kk" not in r["pages_checked"]


def test_same_homepage_is_read_once():
    sites = {"http://www.redrock.example/": "<p>Welcome</p>", "https://redrock.example/": "<p>Welcome</p>"}
    bar = BarSite("rr", "Red Rock Saloon", "", "http://www.redrock.example/")
    r = run(bar, sites, SmartLLM(search=["https://redrock.example/"]))["bars"][0]
    assert r["pages_checked"] == ["http://www.redrock.example/"]


def test_search_page_that_doesnt_mention_the_bar_is_skipped():
    sites = {"https://redrock.example/": "<p>Welcome</p>", "https://other.example/": f"<p>Kollege Klub: {DEAL}</p>"}
    r = run(RED_ROCK, sites, SmartLLM(search=["https://other.example/"]))["bars"][0]
    assert r["deals"] == [] and any("doesn't mention" in d for d in r["dropped"])


def test_gemini_looks_deeper_but_no_google_search_when_the_website_already_has_deals():
    sites = {"https://redrock.example/": f'<a href="/specials">Specials</a><a href="/the-bar">The Bar</a>',
             "https://redrock.example/specials": f"<p>{DEAL}</p>",
             "https://redrock.example/the-bar": "<p>Thursday: $2 rails</p>"}
    llm = SmartLLM(picks=["https://redrock.example/the-bar"], search=["y"])
    r = run(RED_ROCK, sites, llm)["bars"][0]
    assert r["found_by"] == "website" and llm.calls["pick"] == 1 and llm.calls["search"] == 0
    assert "https://redrock.example/the-bar" in r["pages_checked"]


def test_search_runs_once_a_week_per_bar():
    storage, llm = Storage(), SmartLLM()
    sites = {"https://redrock.example/": "<p>Welcome</p>"}
    run(RED_ROCK, sites, llm, storage)
    run(RED_ROCK, sites, llm, storage)
    assert llm.calls["search"] == 1 and llm.calls["pick"] == 0   # no links to pick from


def test_search_result_urls_reads_google_results_and_text():
    data = {"candidates": [{"content": {"parts": [{"text": "https://a.example/specials\nalso https://b.example/x."}]},
                            "groundingMetadata": {"groundingChunks": [{"web": {"uri": "https://redirect.example/c"}}]}}]}
    assert search_result_urls(data) == ["https://redirect.example/c", "https://a.example/specials", "https://b.example/x"]
    assert search_result_urls({}) == []


def test_failed_search_does_not_break_the_bar():
    class Broken(SmartLLM):
        def search_pages(self, bar_name, address):
            raise RuntimeError("Gemini API error 429")
    r = run(RED_ROCK, {"https://redrock.example/": "<p>Welcome</p>"}, Broken())["bars"][0]
    assert r["status"] == "no_deals_found" and any("web search failed" in d for d in r["dropped"])


def test_helpers():
    assert is_unreadable("https://m.facebook.com/bar") and is_unreadable("https://www.yelp.com/biz/x")
    assert not is_unreadable("https://redrock.example/")
    assert name_on_page("Red Rock Saloon", "red rock has $3 beers") and not name_on_page("Red Rock Saloon", "saloon")
    links = all_site_links('<a href="/a">A</a><a href="https://other.example/">Out</a><a href="/a">A again</a>',
                           "https://bar.example/")
    assert links == [("A", "https://bar.example/a")]
