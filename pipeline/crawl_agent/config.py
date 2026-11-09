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

# Firebase service-account key (secret! gitignored). Download from Firebase console.
FIREBASE_KEY_PATH = PIPELINE_DIR / os.getenv("FIREBASE_KEY_PATH", "firebase-key.json")

# Where things are saved
CACHE_DB_PATH = PIPELINE_DIR / "cache.db"            # local storage for the LLM (gitignored)
OUTPUT_PATH = PIPELINE_DIR / "output" / "deals.json"  # final result the app reads

# Same downtown box the app uses (PlacesBarSource.kt): campus, State St, Capitol
MADISON_SOUTHWEST = (43.0660, -89.4150)
MADISON_NORTHEAST = (43.0820, -89.3780)

# Be polite to bar websites
USER_AGENT = "CrawlAppBot/1.0 (UW-Madison CS407 student project)"
SECONDS_BETWEEN_REQUESTS = 2.0
REQUEST_TIMEOUT_SECONDS = 15
MAX_EXTRA_PAGES_PER_BAR = 3          # homepage + up to 3 specials/events/menu pages
MAX_PAGE_CHARS = 12_000              # trim long pages before sending to the LLM
LLM_TIMEOUT_SECONDS = 180            # newer models can take a while to answer
LLM_SECONDS_BETWEEN_CALLS = 4.0      # space out Gemini calls to stay under free-tier limits

# Bump this when you change the LLM prompt, so cached answers are redone.
PROMPT_VERSION = "2"