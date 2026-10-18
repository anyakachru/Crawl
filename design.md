# Design

**Owns:** how the UI, state, and storage work together to meet the acceptance criteria in [spec.md](./spec.md).
**Does not own:** required behavior (see [spec.md](./spec.md)); tasks and schedule (see [plan.md](./plan.md)).

**Due:** M2 · Update whenever the structure of the app changes.

[Back to INDEX](./INDEX.md)

---

## 1. Architecture Overview

How data moves through the app's architecture layers (for example, MVVM). Replace the example with your actual components.

```mermaid
flowchart LR
    UI[Screens] -->|user events| VM[ViewModels]
    VM -->|UI state| UI
    VM --> R[Repositories]
    R --> DB[(Local storage)]
    R --> API[REST API]
```

## 2. UI

| Screen | Purpose | Acceptance Criteria Supported |
|--------|---------|-------------------------------|
| [e.g., Task List] | [What the user does here] | [e.g., AC-01, AC-03] |
| [e.g., Add Task] | [...] | [e.g., AC-01, AC-02] |

**Navigation:**

```mermaid
flowchart LR
    A[Task List] --> B[Add Task]
    B --> A
    A --> C[Task Detail]
```

**Wireframes:** [Link to Figma, or images in `docs/wireframes/`]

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
| [e.g., `TaskListViewModel`] | [e.g., list of tasks, loading flag] | [e.g., task tapped, task deleted] |
| [e.g., `AddTaskViewModel`] | [e.g., title text, error message] | [e.g., title changed, save tapped] |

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
| [Name] | [What the app uses it for] | [e.g., rate limits, offline fallback] |

## 5. Tech Stack

Libraries and frameworks the app uses. Development tools, language, and SDK versions are listed in the [README](./README.md#setup).
| Purpose | Technology |
|---|---|
| UI Framework | Jetpack Compose with Material 3 |
| Navigation Architecture | Navigation Compose (`androidx.navigation:navigation-compose`) |
| State Management | Jetpack Compose `remember` & `mutableStateOf` |
| Mock Data Storage | In-Memory Kotlin Data Classes (`MockData.kt`) |
| Build Tool & Language | Gradle (Kotlin DSL), Kotlin 2.x |
| Target Platform | Android (API Level 26 / Android 8.0 or higher) |

## 6. Design Decisions

Record significant choices so teammates and reviewers understand why the app is built this way.

| Decision | Alternatives Considered | Reason |
|----------|-------------------------|--------|
| [e.g., Store tasks in Room] | [e.g., DataStore] | [e.g., Tasks need queries and sorting.] |
