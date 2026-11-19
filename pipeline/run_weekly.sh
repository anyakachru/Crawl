#!/bin/bash
# Runs the deals agent and publishes the results to Firestore.
# macOS starts this twice a week (see ~/Library/LaunchAgents/com.crawl.deals.plist).
# You can also run it by hand:  bash run_weekly.sh
cd "$(dirname "$0")" || exit 1
mkdir -p logs
LOG="logs/run-$(date +%Y-%m-%d_%H%M).log"

echo "=== Started $(date)" >> "$LOG"
/usr/bin/caffeinate -i ./.venv/bin/python -u run.py --publish >> "$LOG" 2>&1   # caffeinate: don't sleep mid-run
CODE=$?
echo "=== Finished $(date) (exit code $CODE)" >> "$LOG"

# Pop-up notification with the result
if [ $CODE -eq 0 ]; then
    SUMMARY=$(grep "^Done:" "$LOG" | tail -1 | cut -c1-120)
    /usr/bin/osascript -e "display notification \"${SUMMARY//\"/}\" with title \"Crawl deals updated\""
else
    /usr/bin/osascript -e "display notification \"Check pipeline/$LOG\" with title \"Crawl deals run failed\""
fi

# Keep only the 20 newest logs
ls -1t logs/run-*.log 2>/dev/null | tail -n +21 | while read -r old; do rm -f "$old"; done
exit $CODE
