from crawl_agent.scraper import find_deal_links, html_to_text

HOME = """<html><head><script>var x = 1;</script><style>p{}</style></head><body>
<nav><a href="/specials">Weekly Specials</a> <a href="/about">About</a>
<a href="/happy-hour">HH</a> <a href="https://instagram.com/bar">Insta</a>
<a href="/events#cal">Events</a> <a href="mailto:x@y.com">Email</a></nav>
<p>Welcome to the bar!</p></body></html>"""


def test_html_to_text_drops_scripts_and_styles():
    text = html_to_text(HOME)
    assert "Welcome to the bar!" in text
    assert "var x" not in text and "p{}" not in text


def test_finds_same_site_deal_links_best_first():
    links = find_deal_links(HOME, "https://bar.example/")
    assert links[0] in ("https://bar.example/specials", "https://bar.example/happy-hour")
    assert "https://bar.example/events" in links
    assert all("instagram" not in l and "about" not in l for l in links)


def test_link_limit():
    assert len(find_deal_links(HOME, "https://bar.example/", limit=1)) == 1



def test_load_bars_csv(tmp_path):
    from crawl_agent.places import load_bars_csv
    f = tmp_path / "bars.csv"
    f.write_text('bar_id,name,address,website\nkk,Kollege Klub,"529 N Lake St, Madison",https://kk.example\n'
                 'wandos,Wando\'s,,\n,Missing Id,,\n')
    bars = load_bars_csv(f)
    assert [b.place_id for b in bars] == ["kk", "wandos"]
    assert bars[0].address == "529 N Lake St, Madison" and bars[0].website == "https://kk.example"
    assert bars[1].website is None