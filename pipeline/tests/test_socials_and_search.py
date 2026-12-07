from datetime import date

from crawl_agent.agent import run_agent
from crawl_agent.llm import GeminiQuotaError, city_of
from crawl_agent.places import BarSite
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


class ReadsDealsLLM(NoDealsLLM):
    """Finds the '2-4-1 Drinks' special when it's on the page."""
    def extract(self, bar_name, url, page_text, address=""):
        if "2-4-1 Drinks" in page_text:
            return {"deals": [{"title": "2-4-1 Drinks", "days": ["Daily"], "price": None,
                               "evidence": "2-4-1 Drinks"}], "events": []}
        return {"deals": [], "events": []}


def test_landing_page_leads_to_the_real_site_in_the_bars_city():
    bar = BarSite("kk", "The Kollege Klub", "529 N Lake St, Madison, WI 53703, USA", "https://kk-landing.example/")
    sites = {
        "https://kk-landing.example/": '<p>The Kollege Klub</p><a href="https://kk-mpls.example/">Enter website</a>'
                                       '<button onclick="location.href=\'https://kk-madison.example/\'">Enter website</button>'
                                       '<script src="https://cdn.example.com/x.js"></script>',
        "https://kk-mpls.example/": "<p>The Kollege Klub Minneapolis, MN. 2-4-1 Drinks</p>",
        "https://kk-madison.example/": '<p>The Kollege Klub, Madison, WI</p><a href="/specials">Daily Specials</a>',
        "https://kk-madison.example/specials": "<p>F.A. Cheese 2-8pm: 2-4-1 Drinks, $1 Grilled Cheese</p>",
    }
    out = run_agent([bar], Fetcher(sites), ReadsDealsLLM(), Storage(), log=lambda *_: None, today=date(2026, 11, 30))
    r = out["bars"][0]
    assert [d["title"] for d in r["deals"]] == ["2-4-1 Drinks"]
    assert r["deals"][0]["source_url"] == "https://kk-madison.example/specials"   # Madison's site, clicked through
    assert "https://kk-mpls.example/" not in r["pages_checked"]                    # other city's site skipped


def test_normal_homepage_does_not_follow_other_websites():
    bar = BarSite("rr", "Red Rock Saloon", "322 W Johnson St, Madison, WI 53703", "https://rr.example/")
    long_page = "<p>Red Rock Saloon, Madison. " + "Great whiskey and live music every week. " * 30 + "</p>"
    sites = {"https://rr.example/": long_page + '<a href="https://partner.example/">Our partner</a>',
             "https://partner.example/": "<p>Red Rock Saloon Madison 2-4-1 Drinks</p>"}
    r = run_agent([bar], Fetcher(sites), ReadsDealsLLM(), Storage(), log=lambda *_: None,
                  today=date(2026, 11, 30))["bars"][0]
    assert r["pages_checked"] == ["https://rr.example/"]


class FileFetcher(Fetcher):
    def __init__(self, sites, files):
        super().__init__(sites)
        self.files, self.asked = files, []

    def get_media(self, url):
        self.asked.append(url)
        return self.files.get(url)


class ReadsFilesLLM(ReadsDealsLLM):
    def transcribe(self, bar_name, data, mime):
        return data.decode()


def test_blocked_file_on_the_hosting_address_is_read_from_the_bars_own_site():
    bar = BarSite("kk", "The Kollege Klub", "529 N Lake St, Madison, WI 53703, USA", "https://kk.example/")
    sites = {"https://kk.example/menus/": '<p>The Kollege Klub menus</p>'
                                          '<a href="https://kk.hosting.example/uploads/night-by-night-specials.pdf">'
                                          'Night to Night Specials</a>'}
    sites["https://kk.example/"] = '<a href="/menus/">Menus</a>'
    files = {"https://kk.example/uploads/night-by-night-specials.pdf": (b"Tuesday special: 2-4-1 Drinks", "application/pdf")}
    fetcher = FileFetcher(sites, files)
    r = run_agent([bar], fetcher, ReadsFilesLLM(), Storage(), log=lambda *_: None, today=date(2026, 11, 30))["bars"][0]
    assert [d["title"] for d in r["deals"]] == ["2-4-1 Drinks"]
    assert fetcher.asked == ["https://kk.hosting.example/uploads/night-by-night-specials.pdf",   # blocked there
                             "https://kk.example/uploads/night-by-night-specials.pdf"]           # same file, bar's site


def test_bar_location_is_published_for_the_app():
    bar = {"place_id": "uu", "name": "The Double U", "address": "a", "status": "no_deals_found",
           "deals": [], "events": [], "latitude": 43.0747, "longitude": -89.3934}
    status = plan_publish({"generated_at": "t", "bars": [bar]}, {})["bar_status"]["uu"]
    assert (status["latitude"], status["longitude"]) == (43.0747, -89.3934)


class DescribesLLM(NoDealsLLM):
    def __init__(self, answer):
        super().__init__()
        self.answer, self.described = answer, []

    def describe_bar(self, bar_name, address, types, page_text):
        self.described.append(page_text)
        return self.answer


def test_every_bar_gets_a_description_and_categories():
    bar = BarSite("rr", "Red Rock Saloon", "322 W Johnson St, Madison, WI 53703", "https://rr.example/",
                  types=["bar", "night_club"])
    sites = {"https://rr.example/": "<p>Red Rock Saloon: whiskey, country music and line dancing.</p>"}
    llm = DescribesLLM({"description": "Country bar known for whiskey and line dancing.",
                        "categories": ["dance", "made_up"]})
    r = run_agent([bar], Fetcher(sites), llm, Storage(), log=lambda *_: None, today=date(2026, 12, 1))["bars"][0]
    assert r["description"] == "Country bar known for whiskey and line dancing."
    assert r["categories"] == ["dance"]                        # unknown categories dropped, no duplicates
    assert "line dancing" in llm.described[0]                  # Gemini read the bar's homepage
    assert "_home_text" not in r


def test_bar_with_nothing_known_gets_no_made_up_category():
    bar = BarSite("jb", "Jan's Bar", "1 Main St, Madison, WI 53703", None, types=["bar"])
    r = run_agent([bar], Fetcher({}), DescribesLLM({"description": "", "categories": []}), Storage(),
                  log=lambda *_: None, today=date(2026, 12, 1))["bars"][0]
    assert r["categories"] == []          # nothing known: no made-up category


def test_google_rating_is_published():
    bar = {"place_id": "jays", "name": "Jay's", "address": "a", "status": "ok", "deals": [], "events": [],
           "rating": 3.8, "rating_count": 13}
    status = plan_publish({"generated_at": "t", "bars": [bar]}, {})["bar_status"]["jays"]
    assert (status["rating"], status["rating_count"]) == (3.8, 13)


def test_weekly_hours_are_published():
    week = ["Monday: 11:00 AM – 2:00 AM", "Sunday: Closed"]
    bar = {"place_id": "vs", "name": "Vintage Spirits", "address": "a", "status": "ok", "deals": [], "events": [],
           "hours": week}
    assert plan_publish({"generated_at": "t", "bars": [bar]}, {})["bar_status"]["vs"]["hours"] == week


def test_profile_is_published():
    bar = {"place_id": "rr", "name": "Red Rock Saloon", "address": "a", "status": "ok", "deals": [], "events": [],
           "description": "Country bar.", "categories": ["dance"]}
    status = plan_publish({"generated_at": "t", "bars": [bar]}, {})["bar_status"]["rr"]
    assert (status["description"], status["categories"]) == ("Country bar.", ["dance"])


def test_socials_are_published_only_when_found():
    def bar(bar_id, socials):
        return {"place_id": bar_id, "name": bar_id, "address": "a", "status": "no_deals_found",
                "deals": [], "events": [], "socials": socials}
    plan = plan_publish({"generated_at": "t", "bars": [bar("kk", {"instagram": "https://instagram.com/kk"}),
                                                        bar("rr", {})]}, {})
    assert plan["bar_status"]["kk"]["socials"] == {"instagram": "https://instagram.com/kk"}
    assert "socials" not in plan["bar_status"]["rr"]
