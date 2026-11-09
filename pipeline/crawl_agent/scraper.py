"""
Step 2 of the agent: visit a bar's website politely and pull out readable text.

- Checks robots.txt before every page (skips pages the site asks bots not to visit)
- Waits between requests to the same site
- Follows only same-site links that look like specials / happy hour / events / menu pages
"""
import time
from urllib.parse import urljoin, urlparse
from urllib.robotparser import RobotFileParser

import requests
from bs4 import BeautifulSoup

from . import config

# Words that suggest a link leads to deals. Higher score = more likely.
LINK_KEYWORDS = {
    "special": 5, "happy": 5, "deal": 4, "drink": 3, "event": 3,
    "promo": 3, "menu": 2, "calendar": 2, "weekly": 2, "night": 1,
}


def html_to_text(html: str) -> str:
    """Visible page text, one line per block, without scripts/styles."""
    soup = BeautifulSoup(html, "html.parser")
    for tag in soup(["script", "style", "noscript", "svg", "iframe"]):
        tag.decompose()
    lines = (line.strip() for line in soup.get_text("\n").splitlines())
    text = "\n".join(line for line in lines if line)
    return text[: config.MAX_PAGE_CHARS]


def find_deal_links(html: str, base_url: str, limit: int = config.MAX_EXTRA_PAGES_PER_BAR) -> list[str]:
    """Same-site links whose text or URL looks like a specials/events page, best first."""
    soup = BeautifulSoup(html, "html.parser")
    site = urlparse(base_url).netloc.removeprefix("www.")
    scored: dict[str, int] = {}

    for a in soup.find_all("a", href=True):
        url = urljoin(base_url, a["href"]).split("#")[0]
        parsed = urlparse(url)
        if parsed.scheme not in ("http", "https") or parsed.netloc.removeprefix("www.") != site:
            continue
        if url.rstrip("/") == base_url.rstrip("/"):
            continue
        haystack = (a.get_text(" ") + " " + parsed.path).lower()
        score = sum(points for word, points in LINK_KEYWORDS.items() if word in haystack)
        if score > 0:
            scored[url] = max(score, scored.get(url, 0))

    return sorted(scored, key=lambda u: -scored[u])[:limit]


class PoliteFetcher:
    """Downloads pages while respecting robots.txt and rate limits."""

    def __init__(self, delay: float = config.SECONDS_BETWEEN_REQUESTS):
        self.delay = delay
        self.session = requests.Session()
        self.session.headers["User-Agent"] = config.USER_AGENT
        self._robots: dict[str, RobotFileParser | None] = {}
        self._last_request: dict[str, float] = {}

    def allowed(self, url: str) -> bool:
        parsed = urlparse(url)
        root = f"{parsed.scheme}://{parsed.netloc}"
        if root not in self._robots:
            parser = RobotFileParser()
            try:
                resp = self.session.get(root + "/robots.txt", timeout=config.REQUEST_TIMEOUT_SECONDS)
                if resp.status_code == 200:
                    parser.parse(resp.text.splitlines())
                    self._robots[root] = parser
                else:
                    self._robots[root] = None  # no robots.txt -> allowed
            except requests.RequestException:
                self._robots[root] = None
        parser = self._robots[root]
        return parser is None or parser.can_fetch(config.USER_AGENT, url)

    def get(self, url: str) -> str | None:
        """Page HTML, or None if blocked by robots.txt / not HTML / request failed."""
        if not self.allowed(url):
            return None
        host = urlparse(url).netloc
        wait = self.delay - (time.monotonic() - self._last_request.get(host, 0.0))
        if wait > 0:
            time.sleep(wait)
        try:
            resp = self.session.get(url, timeout=config.REQUEST_TIMEOUT_SECONDS)
        except requests.RequestException:
            return None
        finally:
            self._last_request[host] = time.monotonic()
        if resp.status_code != 200 or "html" not in resp.headers.get("Content-Type", ""):
            return None
        return resp.text