from crawl_agent.agent import run_agent
from crawl_agent.llm import parse_gemini_response
from crawl_agent.places import BarSite
from crawl_agent.storage import Storage

SITES = {
    "https://kk.example/": '<a href="/specials">Specials</a><p>Welcome</p>',
    "https://kk.example/specials": "<p>Thirsty Thursday: $3 rail mixers 8-10pm</p>",
    "https://quiet.example/": "<p>We are a bar. Come visit.</p>",
}


class FakeFetcher:
    def __init__(self, sites):
        self.sites = sites

    def get(self, url):
        return self.sites.get(url)


class FakeLLM:
    model_name = "fake-model"

    def __init__(self):
        self.calls = 0

    def extract_deals(self, bar_name, url, page_text):
        self.calls += 1
        return [
            {"title": "$3 Rail Mixers", "days": ["Thursday"], "start_time": "20:00", "end_time": "22:00",
             "price": 3, "evidence": "Thirsty Thursday: $3 rail mixers 8-10pm"},
            {"title": "Free Shots", "days": ["Friday"], "evidence": "free shots all night"},  # made up
        ]


BARS = [
    BarSite("p1", "Kollege Klub", "529 N Lake St", "https://kk.example/"),
    BarSite("p2", "Quiet Bar", "1 Main St", "https://quiet.example/"),
    BarSite("p3", "No Site Bar", "2 Main St", None),
    BarSite("p4", "Down Bar", "3 Main St", "https://down.example/"),
]


def test_full_run_statuses_and_validation():
    llm = FakeLLM()
    out = run_agent(BARS, FakeFetcher(SITES), llm, Storage(), log=lambda *_: None)
    by_name = {b["name"]: b for b in out["bars"]}

    kk = by_name["Kollege Klub"]
    assert kk["status"] == "ok"
    assert [d["title"] for d in kk["deals"]] == ["$3 Rail Mixers"]   # fake deal dropped
    assert kk["deals"][0]["source_url"] == "https://kk.example/specials"
    # Fake LLM claims both deals on the homepage too; neither quote is on that page -> dropped.
    # On the specials page, "Free Shots" is dropped. 3 rejections total.
    assert len(kk["dropped"]) == 3

    assert by_name["Quiet Bar"]["status"] == "no_deals_found"
    assert by_name["No Site Bar"]["status"] == "no_website"
    assert by_name["Down Bar"]["status"] == "blocked_or_unreachable"
    assert llm.calls == 2   # KK home ("Specials" link) + KK specials page; Quiet Bar has no deal words


def test_second_run_uses_cache_not_llm():
    storage, llm = Storage(), FakeLLM()
    run_agent(BARS, FakeFetcher(SITES), llm, storage, log=lambda *_: None)
    out = run_agent(BARS, FakeFetcher(SITES), llm, storage, log=lambda *_: None)
    assert llm.calls == 2                       # nothing new on the second run
    assert out["stats"]["cache_hits"] == 2 and out["stats"]["llm_calls"] == 0


def test_changed_page_calls_llm_again():
    storage, llm = Storage(), FakeLLM()
    run_agent(BARS, FakeFetcher(SITES), llm, storage, log=lambda *_: None)
    changed = dict(SITES)
    changed["https://kk.example/specials"] += "<p>New: $5 pitchers Monday</p>"
    run_agent(BARS, FakeFetcher(changed), llm, storage, log=lambda *_: None)
    assert llm.calls == 3                       # only the changed page is re-read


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
    assert len(out["bars"]) == 4


def test_parse_gemini_response():
    good = {"candidates": [{"content": {"parts": [{"text": '{"deals": [{"title": "x"}]}'}]}}]}
    assert parse_gemini_response(good) == [{"title": "x"}]
    assert parse_gemini_response({}) == []
    assert parse_gemini_response({"candidates": [{"content": {"parts": [{"text": "not json"}]}}]}) == []