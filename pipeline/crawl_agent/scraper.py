"""
Step 2 of the agent: visit a bar's website politely and pull out readable text.

- Checks robots.txt before every page (skips pages the site asks bots not to visit)
- Waits between requests to the same site
- Follows only same-site links that look like specials / happy hour / events / menu pages
- Finds images/PDFs that look like specials flyers, so Gemini can read the text in them
"""
import re
import time
from urllib.parse import urljoin, urlparse
from urllib.robotparser import RobotFileParser

import requests
from bs4 import BeautifulSoup

from . import config

# Words that suggest a link leads to deals. Higher score = more likely.
LINK_KEYWORDS = {
    "special": 5, "happy": 5, "deal": 4, "trivia": 4, "karaoke": 4, "drink": 3, "event": 3,
    "promo": 3, "music": 3, "entertainment": 3, "menu": 2, "calendar": 2, "weekly": 2,
    "hour": 2, "night": 1,
}

# Links that look deal-ish but never are (they'd use up the page limit).
SKIP_LINK_WORDS = (
    "private", "parties", "party-", "gift", "career", "job", "employ", "order-online", "order online",
    "reservation", "catering", "charity", "donation", "login", "press", "contact", "privacy", "accessib",
)

# Words in an image's name / alt text (or a PDF link) that suggest it shows specials.
MEDIA_KEYWORDS = ("special", "drink", "happy", "deal", "menu", "trivia", "event", "hour", "promo",
                  "weekly", "night", "calendar", "flyer", "karaoke", "music")
SKIP_MEDIA_WORDS = ("logo", "icon", "favicon", "sprite", "avatar", "placeholder", "badge")
IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".webp")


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
        if url.rstrip("/") == base_url.rstrip("/") or parsed.path.lower().endswith(".pdf"):
            continue
        haystack = (a.get_text(" ") + " " + parsed.path).lower()
        if any(re.search(rf"\b{re.escape(word)}", haystack) for word in SKIP_LINK_WORDS):
            continue  # matches at the start of a word, so "press" skips /press but not "espresso"
        score = sum(points for word, points in LINK_KEYWORDS.items() if word in haystack)
        if score > 0:
            scored[url] = max(score, scored.get(url, 0))

    return sorted(scored, key=lambda u: -scored[u])[:limit]


def find_deal_media(html: str, base_url: str, limit: int = config.MAX_MEDIA_PER_PAGE) -> list[str]:
    """
    Images and PDFs on the page that probably show specials or events
    (e.g. ".../downtowndrinkspecials.jpg"). Images may be on another host (CDNs).
    """
    soup = BeautifulSoup(html, "html.parser")
    scored: dict[str, int] = {}

    def consider(url: str, words: str) -> None:
        parsed = urlparse(url)
        if parsed.scheme not in ("http", "https"):
            return
        haystack = (words + " " + parsed.path).lower()
        if any(w in haystack for w in SKIP_MEDIA_WORDS):
            return
        score = sum(1 for w in MEDIA_KEYWORDS if w in haystack)
        if score > 0:
            scored[url] = max(score, scored.get(url, 0))

    for img in soup.find_all("img"):
        src = img.get("src") or img.get("data-src") or (img.get("srcset") or "").split(" ")[0]
        if not src or src.startswith("data:"):
            continue
        url = urljoin(base_url, src)
        if urlparse(url).path.lower().endswith(IMAGE_EXTENSIONS):
            consider(url, img.get("alt") or "")

    for a in soup.find_all("a", href=True):
        url = urljoin(base_url, a["href"]).split("#")[0]
        if urlparse(url).path.lower().endswith(".pdf"):
            consider(url, a.get_text(" "))

    return sorted(scored, key=lambda u: -scored[u])[:limit]


# Sites the agent can't read (logins) or that aren't useful for deals.
UNREADABLE_SITES = ("facebook.com", "instagram.com", "tiktok.com", "twitter.com", "x.com", "yelp.com",
                    "tripadvisor.", "doordash.com", "ubereats.com", "grubhub.com", "google.com", "youtube.com")


def is_unreadable(url: str) -> bool:
    host = urlparse(url).netloc.lower().removeprefix("www.")
    return any(host == s or host.endswith("." + s) or (s.endswith(".") and s in host) for s in UNREADABLE_SITES)


def all_site_links(html: str, base_url: str, limit: int = 150) -> list[tuple[str, str]]:
    """Every same-site link on a page as (link text, url), for Gemini to choose from."""
    soup = BeautifulSoup(html, "html.parser")
    site = urlparse(base_url).netloc.removeprefix("www.")
    links: dict[str, str] = {}
    for a in soup.find_all("a", href=True):
        url = urljoin(base_url, a["href"]).split("#")[0]
        parsed = urlparse(url)
        if parsed.scheme not in ("http", "https") or parsed.netloc.removeprefix("www.") != site:
            continue
        if url.rstrip("/") == base_url.rstrip("/") or url in links:
            continue
        text = " ".join(a.get_text(" ").split())[:80] or (a.get("title") or a.get("aria-label") or "")[:80]
        links[url] = text
    return [(text, url) for url, text in list(links.items())[:limit]]


SOCIAL_SITES = {   # app button -> websites it covers
    "instagram": ("instagram.com",),
    "facebook": ("facebook.com", "fb.com"),
    "tiktok": ("tiktok.com",),
    "x": ("x.com", "twitter.com"),
}
# Links to one post or a share button, not the bar's own page
NOT_A_PROFILE = ("sharer", "share", "intent", "p", "reel", "reels", "video", "events", "photo", "photos",
                 "watch", "hashtag", "explore", "plugins", "dialog", "tr", "status", "home.php", "groups")


# Hosts in a page's code that are never a bar's own website (fonts, scripts, analytics, ...)
NOT_A_BAR_SITE = ("googleapis", "gstatic", "google.", "w3.org", "schema.org", "cloudflare", "jsdelivr", "jquery",
                  "gravatar", "wordpress.", "wp.com", "typekit", "fontawesome", "cdn", "static", "doubleclick",
                  "googletagmanager", "analytics", "youtube", "vimeo", "apple.com", "microsoft", "adobe",
                  "squarespace.com", "wix.com", "wixstatic", "godaddy", "shopify", "stripe", "paypal")
_URL_IN_HTML = re.compile(r"https?://[A-Za-z0-9.-]+\.[A-Za-z]{2,}")


def other_site_links(html: str, base_url: str, limit: int = config.MAX_LINKED_SITES) -> list[str]:
    """
    Homepages of other websites this page points to, e.g. a landing page's "Enter website" buttons.
    Looks at links first, then any web address in the page's code (some buttons only have it there).
    """
    site = urlparse(base_url).netloc.lower().removeprefix("www.")
    found: list[str] = []
    candidates = [urljoin(base_url, a["href"]) for a in BeautifulSoup(html, "html.parser").find_all("a", href=True)]
    candidates += _URL_IN_HTML.findall(html)
    for url in candidates:
        parsed = urlparse(url)
        host = parsed.netloc.lower().removeprefix("www.")
        if parsed.scheme not in ("http", "https") or not host or host == site or is_unreadable(url):
            continue
        if any(word in host for word in NOT_A_BAR_SITE):
            continue
        home = f"{parsed.scheme}://{parsed.netloc}/"
        if home not in found:
            found.append(home)
    return found[:limit]


def find_social_links(html: str, base_url: str) -> dict[str, str]:
    """The bar's Instagram / Facebook / TikTok / X pages linked on its website, e.g. {"instagram": url}."""
    found: dict[str, str] = {}
    for a in BeautifulSoup(html, "html.parser").find_all("a", href=True):
        url = urljoin(base_url, a["href"].strip())
        parsed = urlparse(url)
        host = parsed.netloc.lower().removeprefix("www.").removeprefix("m.")
        parts = [p for p in parsed.path.split("/") if p]
        if parsed.scheme not in ("http", "https") or not parts or parts[0].lower() in NOT_A_PROFILE:
            continue
        for name, sites in SOCIAL_SITES.items():
            if name not in found and any(host == s or host.endswith("." + s) for s in sites):
                found[name] = f"https://{parsed.netloc}{parsed.path}"
    return found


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

    def _wait_turn(self, url: str) -> None:
        host = urlparse(url).netloc
        wait = self.delay - (time.monotonic() - self._last_request.get(host, 0.0))
        if wait > 0:
            time.sleep(wait)
        self._last_request[host] = time.monotonic()

    def get(self, url: str) -> str | None:
        """Page HTML, or None if blocked by robots.txt / not HTML / request failed."""
        if not self.allowed(url):
            return None
        self._wait_turn(url)
        try:
            resp = self.session.get(url, timeout=config.REQUEST_TIMEOUT_SECONDS)
        except requests.RequestException:
            return None
        if resp.status_code != 200 or "html" not in resp.headers.get("Content-Type", ""):
            return None
        return resp.text

    def resolve(self, url: str) -> str | None:
        """Google search results come as redirect links: find the real page they point to."""
        if "vertexaisearch.cloud.google.com" not in url:
            return url
        for method in (self.session.head, self.session.get):
            try:
                resp = method(url, allow_redirects=False, timeout=config.REQUEST_TIMEOUT_SECONDS)
            except requests.RequestException:
                continue
            if resp.headers.get("Location"):
                return resp.headers["Location"]
        return None

    def get_media(self, url: str) -> tuple[bytes, str] | None:
        """(file bytes, mime type) for an image or PDF, or None if blocked / too big / not media."""
        if not self.allowed(url):
            return None
        self._wait_turn(url)
        try:
            resp = self.session.get(url, timeout=config.REQUEST_TIMEOUT_SECONDS)
        except requests.RequestException:
            return None
        mime = resp.headers.get("Content-Type", "").split(";")[0].strip().lower()
        if resp.status_code != 200 or not (mime.startswith("image/") or mime == "application/pdf"):
            return None
        if mime in ("image/svg+xml", "image/gif") or len(resp.content) > config.MAX_MEDIA_BYTES:
            return None
        return resp.content, mime