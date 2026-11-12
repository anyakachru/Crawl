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

def test_load_bars_csv_with_extra_urls(tmp_path):
    from crawl_agent.places import load_bars_csv
    f = tmp_path / "bars.csv"
    f.write_text("bar_id,name,address,website,extra_urls\n"
                 "nittygritty,The Nitty Gritty,223 N Frances St,https://gritty.example,"
                 "https://gritty.example/a https://gritty.example/b\n"
                 "kk,Kollege Klub,,https://kk.example,\n")
    bars = load_bars_csv(f)
    assert bars[0].extra_urls == ["https://gritty.example/a", "https://gritty.example/b"]
    assert bars[1].extra_urls == []


def test_old_csv_without_extra_urls_column_still_loads(tmp_path):
    from crawl_agent.places import load_bars_csv
    f = tmp_path / "bars.csv"
    f.write_text("bar_id,name,address,website\nkk,Kollege Klub,,https://kk.example\n")
    assert load_bars_csv(f)[0].extra_urls == []


def test_find_deal_media_picks_specials_images_and_pdfs():
    from crawl_agent.scraper import find_deal_media
    html = """
      <img src="https://images.getbento.com/x/downtowndrinkspecials.jpg">
      <img src="/img/logo-specials.png" alt="logo">
      <img src="/img/patio.jpg" alt="Our patio">
      <img data-src="/img/happy-hour-flyer.webp" alt="">
      <img src="/img/icon.svg" alt="specials">
      <a href="/files/Drink-Menu.pdf">Drink menu (PDF)</a>
      <a href="/files/employment-application.pdf">Apply</a>
    """
    media = find_deal_media(html, "https://bar.example/specials/", limit=10)
    assert "https://images.getbento.com/x/downtowndrinkspecials.jpg" in media   # other host (CDN) is fine
    assert "https://bar.example/img/happy-hour-flyer.webp" in media
    assert "https://bar.example/files/Drink-Menu.pdf" in media
    assert not any("logo" in m or "patio" in m or ".svg" in m or "employment" in m for m in media)


def test_skip_words_and_hour_keyword():
    from crawl_agent.scraper import find_deal_links
    html = ('<a href="/event/power-hour/">Power Hour</a><a href="/gift-cards">Gift Card Specials</a>'
            '<a href="/parties-private-events/">Parties & Private Events</a>')
    links = find_deal_links(html, "https://bar.example/", limit=10)
    assert links == ["https://bar.example/event/power-hour/"]


def test_skip_words_match_whole_words_only():
    from crawl_agent.scraper import find_deal_links
    html = '<a href="/espresso-specials">Espresso Martini Specials</a><a href="/press">Press</a>'
    assert find_deal_links(html, "https://bar.example/", limit=10) == ["https://bar.example/espresso-specials"]


def test_load_bars_csv_with_backup_urls(tmp_path):
    from crawl_agent.places import load_bars_csv
    f = tmp_path / "bars.csv"
    f.write_text("bar_id,name,address,website,extra_urls,backup_urls\n"
                 "redrock,Red Rock Saloon,322 W Johnson St,https://redrock.example,,"
                 "https://redrock.example/hh https://other.example/redrock\n")
    bar = load_bars_csv(f)[0]
    assert bar.extra_urls == [] and bar.backup_urls == ["https://redrock.example/hh", "https://other.example/redrock"]