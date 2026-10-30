# Design

**Owns:** how the UI, state, and storage work together to meet the acceptance criteria in [spec.md](./spec.md).
**Does not own:** required behavior (see [spec.md](./spec.md)); tasks and schedule (see [plan.md](./plan.md)).

**Due:** M2 · Update whenever the structure of the app changes.

[Back to INDEX](./INDEX.md)

---

## 1. Architecture Overview

Crawl uses MVVM. Screens are stateless composables that receive data and callbacks from `CrawlNavHost`. A single activity-scoped `BarsViewModel` holds the shared bar state (bar list, favorites, crowd reports, crawl stops) so every screen shows the same data (AC-06). The ViewModel gets bars from a `BarSource`, chosen once at startup:

- `PlacesBarSource` when `MAPS_API_KEY` is set in `code/local.properties` (live Madison bars from Google Places)
- `MockBarSource` otherwise, or as a fallback if the Places request fails

```mermaid
flowchart LR
    UI[Screens<br/>Home, Map, Bar Details, Profile] -->|user events<br/>favorite, report crowd, add to crawl| VM[BarsViewModel]
    VM -->|StateFlow: bars, favorites, crawl stops| UI
    VM --> SRC{BarSource}
    SRC -->|API key set| PLACES[PlacesBarSource]
    SRC -->|no key / request failed| MOCK[MockBarSource]
    PLACES --> API[Google Places API]
    PLACES -.->|crowd, deals, drinks<br/>matched by bar name| MD[(MockData.kt)]
    MOCK --> MD
    UI -->|Map screen| GMAPS[Google Maps SDK]
```

Google Places has no crowd levels, deals, or popular drinks, so `PlacesBarSource` copies those from the matching `MockData` bar (matched by name) and reuses its id, which keeps deals, reviews, and favorites linked.

## 2. UI

| Screen | Purpose | Acceptance Criteria Supported |
|--------|---------|-------------------------------|
| Home | Welcome banner, featured bars carousel, and trending crawls for quick ideas. | AC-01, AC-02, AC-04, AC-06, AC-13 |
| Browse | Search bars by name, drink, or category and filter with category chips. | AC-01, AC-02, AC-05, AC-06, AC-13 |
| Map | A pin for every bar, colored by crowd level. Tapping a pin shows a preview card (name, rating, crowd); tapping the card opens Bar Details. Uses Google Maps when an API key is set, otherwise a drawn stand-in map. | AC-01, AC-02, AC-06, AC-07, AC-13 |
| Bar Details | Photo carousel, address and today's hours, crowd level and wait, active deals, popular drinks, reviews. Buttons for Add to Crawl, Directions (Google Maps walking directions), and Report Crowd (Low / Medium / High dialog). Heart icon toggles favorite. | AC-01, AC-06, AC-08, AC-09, AC-13 |
| Crawl Planner | Ordered list of crawl stops with stay times and running time/cost totals; reorder and add stops. | AC-01, AC-02, AC-10 |
| Crawl Summary | Visited vs. skipped stops, arrival timeline, per-stop cost breakdown, and Share Crawl. | AC-01, AC-11 |
| Profile | User name and avatar, saved crawls, favorite bars grid (updates when a heart is toggled), and settings menu. | AC-01, AC-02, AC-06, AC-09, AC-12, AC-13 |

**Navigation:**

Home, Browse, Map, Crawl Planner, and Profile are bottom-bar tabs (AC-02). Bar Details and Crawl Summary are detail pages; Back returns to the previous screen (AC-13).

```mermaid
flowchart LR
    subgraph Tabs[Bottom navigation]
        H[Home]
        B[Browse]
        M[Map]
        P[Crawl Planner]
        PR[Profile]
    end

    H -->|featured bar| D[Bar Details]
    H -->|trending crawl / Plan a Crawl| P
    B -->|bar card| D
    M -->|pin -> preview card| D
    PR -->|favorite bar| D
    PR -->|saved crawl| P
    D -->|Add to Crawl -> View| P
    D -->|Directions| G([Google Maps app])
    P -->|View Summary| S[Crawl Summary]
    S -->|Back| P
```

**Wireframes:** [Crawl wireframes in Figma](https://www.figma.com/design/OQhICMJONS2ve6nSsToDuW/Untitled)

### App Icon

**Due: M2.** Design an original **adaptive icon**, the launcher icon format Android uses on Android 8.0 and later. It has three layers:

- **Foreground:** your artwork on a 108 × 108 dp canvas. Keep essential content inside the central 66 × 66 dp safe zone, because launchers crop the outer edges into different shapes (circle, rounded square, and so on).
- **Background:** a solid color or simple image, also 108 × 108 dp.
- **Monochrome:** a single-color version of the foreground, used when the user turns on themed icons (Android 13 and later).

Generate the density-specific versions (`mdpi` through `xxxhdpi`) from your layers with a tool rather than resizing them by hand: for example, Android Studio's **Image Asset Studio** (right-click `res` → **New** → **Image Asset**), or the `flutter_launcher_icons` package for Flutter projects. Before submitting, check the icon on an emulator with several launcher shapes and with themed icons on.

Also export a **512 × 512 px, 32-bit PNG** of the icon as `docs/assets/icon/icon.png`, following the requirements in [that folder's README](./docs/assets/icon/README.md).

| Item | Detail |
|------|--------|
| Concept | [What the icon depicts and how it relates to the app] |
| Colors | [e.g., primary and background colors, matching the app theme] |
| Source files | [e.g., `docs/assets/icon/foreground.svg`] |
| 512 × 512 PNG | `docs/assets/icon/icon.png` |
| Generated resources | [Where the generated icon files are in `code/`, e.g., `app/src/main/res/mipmap-*`] |

## 3. State

| State Holder (e.g., ViewModel) | UI State It Exposes | Events It Handles |
|--------------------------------|---------------------|-------------------|
| `BarsViewModel` (one per activity, created in `CrawlApp`) | `bars` (all bars incl. latest crowd level), `favoriteBarIds`, `crawlBarIds`, `isUsingLiveData` | Favorite toggled, crowd reported, Add to Crawl tapped, photos requested for a Bar Details page |
| `MapScreen` (local `rememberSaveable`) | Which pin is selected | Pin tapped, map tapped (closes preview), preview closed |
| `BarDetailsScreen` (local `rememberSaveable`) | Whether the Report Crowd dialog is open | Report Crowd tapped, level chosen, dialog dismissed |

## 4. Storage and Data

**Data model:**

For Milestone 1, data is provided in-memory using static Kotlin data structures defined in `code/app/src/main/java/com/example/crawl/data/MockData.kt`.

| Entity | Key Fields | Source | Stored In |
|---|---|---|---|
| `Bar` | `id`, `name`, `address`, `rating`, `deal`, `crowdLevel`, `imageRes` | Static Mock Object | `MockData.kt` |
| `Crawl` | `id`, `title`, `stopBarIds`, `estimatedDuration`, `estimatedCost` | Static Mock Object | `MockData.kt` |
| `User` | `id`, `name`, `email`, `favoriteBarIds`, `savedCrawlIds` | Static Mock Object | `MockData.kt` |
| `CrowdReport` | `barId`, `waitMinutes`, `density` | Static Mock Object | `MockData.kt` |

---

**External APIs:**

| API | Purpose | Notes |
|-----|---------|-------|
| Google Maps SDK for Android (via Maps Compose) | Interactive map with bar pins on the Map screen. | Needs `MAPS_API_KEY` in `code/local.properties` (gitignored). Without a key the Map screen draws a stand-in map instead, so the app never crashes. |
| Google Places API (New), Places SDK for Android | Live Madison bars via Text Search (name, address, location, rating, price, hours, photos). | Same key. Search is limited to a downtown Madison box, 20 results max. Photos are fetched only when a Bar Details page opens, to limit billed requests. Falls back to `MockData` if the request fails. |
| Google Maps directions link | "Directions" button on Bar Details opens walking directions. | Plain `https://www.google.com/maps/dir/` link, so no API key or billing needed. |

## 5. Tech Stack

Libraries and frameworks the app uses. Development tools, language, and SDK versions are listed in the [README](./README.md#setup).
| Purpose | Technology |
|---|---|
| UI Framework | Jetpack Compose with Material 3 |
| Navigation Architecture | Navigation Compose (`androidx.navigation:navigation-compose`) |
| State Management | Jetpack Compose `remember` & `mutableStateOf`; shared `BarsViewModel` with `StateFlow` |
| Mock Data Storage | In-Memory Kotlin Data Classes (`MockData.kt`) |
| Maps | Google Maps Compose (`com.google.maps.android:maps-compose`) |
| Live Bar Data | Google Places SDK (`com.google.android.libraries.places:places`) |
| Image Loading | Coil (`io.coil-kt:coil-compose`) for Places photos |
| Build Tool & Language | Gradle (Kotlin DSL), Kotlin 2.x |
| Target Platform | Android (API Level 26 / Android 8.0 or higher) |

## 6. Design Decisions

Record significant choices so teammates and reviewers understand why the app is built this way.

| Decision | Alternatives Considered | Reason |
|----------|-------------------------|--------|
| One shared `BarsViewModel` for all bar screens | A ViewModel per screen | Favorites and crowd reports must show up on Map, Bar Details, Home, and Profile right away (AC-06, AC-09). |
| `BarSource` interface with mock and Places versions | Calling Places directly from screens | The app works without an API key, and adding a key needs no code changes. |
| Read `MAPS_API_KEY` from `local.properties` in `app/build.gradle.kts` | Secrets Gradle Plugin | A few lines of plain Gradle are easier to follow and avoid plugin compatibility issues with AGP 9. |
| Stand-in drawn map when no key is set | Blank screen or a crash | The Map screen (AC-07) can be demoed and tested before the API key works. |
