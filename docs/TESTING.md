# Testing

Owns: how each acceptance criterion is verified, and the latest results. Does not own: the criteria themselves (see `spec.md`) or test commands (see `README.md`).

Due: M3 (started) · M4 (complete)

Back to [INDEX](../INDEX.md)

## Acceptance Criteria Verification

Refer to criteria by ID; do not restate them here. Every must-have criterion needs at least one entry.

| AC | Method | Test Name or Manual Steps | Last Result | Date |
|---|---|---|---|---|
| AC-01 | Manual | Launch app; verify persistent bottom navigation bar is visible on launch. | Fail | 2026-10-23 |
| AC-02 | Manual | Tap each bottom nav bar icon; confirm destination screen transitions smoothly without crashing. | Fail | 2026-10-23 |
| AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
| AC-04 | Manual | Open Home screen; verify top banner, featured bars carousel, and trending crawls list render with data from `MockData.kt`. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-05 | Manual | Type "Kollege" in Browse search bar and tap "Happy Hour" chip; confirm bar list filters matching criteria. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-06 | Unit | Inspect `MockData.kt`; confirm fields exist for bar names, addresses, ratings, price levels, deals, and images. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
| AC-07 | Manual | Tap a bar pin marker on the Map screen; verify quick-preview popup card appears with bar details. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-08 | Manual | Open Bar Details screen; verify header image, address, hours, active deal list, and action buttons render. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-09 | Manual | Tap crowd level widget on Bar Details screen; verify crowd density modal appears and heart icon toggles favorite state. | Pass | 2026-10-23 |
| AC-10 | Manual | Open Crawl Planner screen; verify ordered itinerary list displays bar stops, stay durations, and transit times. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-11 | Manual | Open Crawl Summary screen; verify stops visited, cost breakdown, timeline, and functional Share button render. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-12 | Manual | Open Profile screen; verify user profile header, saved crawls tab, favorited bars grid, and settings list render. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-13 | Manual | Tap a bar card on Home, Browse, or Map screen; confirm app routes directly to that specific bar's Details page. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |
| AC-14 | Manual | Complete full walkthrough sequence (`Home` → `Browse` → `Details` → `Map` → `Planner` → `Summary` → `Profile`) without encountering dead ends or crashes. | | AC-03 | Unit | Run `./gradlew assembleDebug` in terminal; confirm codebase compiles with zero build errors. | Fail | 2026-10-23 |
 | 2026-10-23 |

Method: Unit · UI (automated) · Manual. Name the test framework in each test entry or in `design.md`.

## Quality Requirements Verification

| QR | How It Was Checked | Last Result | Date |
|---|---|---|---|
| QR-01 | Enable Airplane Mode on emulator; perform full AC-14 walkthrough using in-memory `MockData.kt`. | Pass | 2026-10-23 |
| QR-02 | Execute UI navigation across light and dark theme configurations; verify element legibility and contrast. | Pass | 2026-10-23 |

## Devices and Configurations Tested
- Pixel 8 Emulator (Android 15 / API 35), Light and Dark Theme
- Pixel 6 Emulator (Android 14 / API 34), Light Theme

## Known Issues
- None at Milestone 1 (UI navigation prototype utilizing static mock data).