"""
Settings for the Crawl deals agent. Keys come from the .env file
(never hard-code keys in code that goes to git).
"""
import os
from pathlib import Path

from dotenv import load_dotenv

PIPELINE_DIR = Path(__file__).resolve().parent.parent
load_dotenv(PIPELINE_DIR / ".env")

GOOGLE_PLACES_API_KEY = os.getenv("GOOGLE_PLACES_API_KEY", "")
GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "")
GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-3.5-flash-lite")
# Model for Gemini's Google searches (when a bar's website has no deals). Google only lets
# Gemini 3 models search on a billing-enabled API key; on the free tier every search fails (429).
GEMINI_SEARCH_MODEL = os.getenv("GEMINI_SEARCH_MODEL", GEMINI_MODEL)

# Firebase service-account key (secret! gitignored). Download from Firebase console.
FIREBASE_KEY_PATH = PIPELINE_DIR / os.getenv("FIREBASE_KEY_PATH", "firebase-key.json")

# Where things are saved
CACHE_DB_PATH = PIPELINE_DIR / "cache.db"            # local storage for the LLM (gitignored)
OUTPUT_PATH = PIPELINE_DIR / "output" / "deals.json"  # final result the app reads

# Where the agent looks for bars when Google Places is used: everything within
# SEARCH_RADIUS_MILES of SEARCH_CENTER. The center is between campus and the Capitol,
# the same spot the app falls back to when it doesn't know the user's location.
SEARCH_CENTER = (43.0740, -89.3965)   # (latitude, longitude)
SEARCH_RADIUS_MILES = 3.0
MAX_PLACES_SEARCHES = 40              # most Google searches per run (every search is billed)


# Be polite to bar websites
USER_AGENT = "CrawlAppBot/1.0 (UW-Madison CS407 student project)"
SECONDS_BETWEEN_REQUESTS = 2.0
REQUEST_TIMEOUT_SECONDS = 15
MAX_EXTRA_PAGES_PER_BAR = 4          # deal/event links followed from each page
MAX_PAGES_PER_BAR = 12               # total pages read per bar (homepage included)
MAX_LINK_DEPTH = 2                   # homepage -> specials page -> location/day pages
# A homepage with less readable text than this is a landing page ("Enter website" -> the real site
# on another domain), so the agent follows its links to other websites too.
LANDING_PAGE_MAX_CHARS = 600
MAX_LINKED_SITES = 4                 # other websites checked from a landing page
MAX_PAGE_CHARS = 12_000              # trim long pages before sending to the LLM

# Specials posted as pictures or PDFs (common on BentoBox/Squarespace bar sites)
MAX_MEDIA_PER_PAGE = 3               # deal-looking images/PDFs read per page
MAX_MEDIA_PER_BAR = 6                # ...and per bar
MAX_MEDIA_BYTES = 8_000_000          # skip files bigger than 8 MB
OCR_VERSION = "1"

# When a bar's own pages give no deals, let Gemini find the right pages:
GEMINI_PICKS_LINKS = True            # 1) Gemini looks at every link on the homepage and picks the deal pages
GEMINI_WEB_SEARCH = True             # 2) still nothing? Gemini searches Google for the bar's specials pages
MAX_PICKED_LINKS = 5                 # pages Gemini may pick from the homepage
MAX_SEARCH_RESULTS = 6               # websites from the Google search to dig through
MAX_PAGES_PER_SEARCH_SITE = 6        # pages read on each of those websites (the page found + links clicked)
SEARCH_VERSION = "3"                 # bump if you change the link-picking or search prompts                    # bump if you change the image-transcription prompt
LLM_TIMEOUT_SECONDS = 180            # newer models can take a while to answer
LLM_SECONDS_BETWEEN_CALLS = 4.0      # space out Gemini calls to stay under free-tier limits

# Bump this when you change the LLM prompt, so cached answers are redone.
PROFILE_VERSION = "1"   # bump if you change the bar description/category prompt
PROFILE_TEXT_CHARS = 4000   # how much of the bar's homepage Gemini reads to describe it
PROMPT_VERSION = "6"   # 6 = one deal per price, price at the start of the title