# Plan

**Owns:** the current task and what comes next.
**Does not own:** required behavior (see [spec.md](./spec.md)); how the app is built (see [design.md](./design.md)).

**Only this file activates work.** A task may be started, by a teammate or an AI assistant, only when it appears under **Active Tasks**.

**Due:** M1 · Update whenever a task starts, finishes, or is blocked.

[Back to INDEX](./INDEX.md)

---

## Current Milestone

**[M1]**, due **October 23, 2026** · Coordinator and Product Owner: see [docs/ROLES.md](./docs/ROLES.md)

**Goal:** Build a working Android project where users can navigate through the main Crawl screens using shared mock data and demonstrate the planned end-to-end user flow.

## Active Tasks

Keep this list short. Each team member should have no more than one or two active tasks.

| ID | Task | Implements | Owner | Issue / Branch |
| :--- | :--- | :--- | :--- | :--- |
| T-80 | Crawl persistence additions (T-81 to T-85: account switch leaks, crawl history, Firestore rules, delete/unsave crawls, sign-out error handling) | Core Persistence | Amrita Sundaram (`asundaram8`) | [#80](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/80) |
| T-56 | Create ViewModels for all Screens | Architecture | Nishka Shah (`njshah4`) | [#56](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/56) |
| T-35 | Update Bar screens UI to show a limited amount of deals (this week only) | AC-05 | Arnav Garg (`garg54`) | [#35](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/35) |
| T-45 | Use live real bar data to update bar liveliness pin feature | Map / Live Data | Kamron Williams (`kcwilliams9`) | [#45](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/45) |
| T-23 | Accessibility Page | Accessibility | Kamron Williams (`kcwilliams9`) | [#23](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/23) |
| T-27 | Multiple crawls (select target crawl when adding a bar, view all crawls on summary) | Crawl Planner | Amrita Sundaram (`asundaram8`) | [#27](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/27) |
| T-40 | Implement social interaction (Parent for T-62, T-63, T-65, T-66) | Social (M4) | Amrita Sundaram & Anya Kachru (`asundaram8`, `kachru`) | [#40](https://git.doit.wisc.edu/cdis/cs/courses/cs407/fa2026/teams/T_23/T_23-project/-/work_items/40) |

## Next

| ID | Task | Implements | Owner |
| :--- | :--- | :--- | :--- |
| T-32 | Verify `spec.md` and `plan.md` | Docs | Unassigned (Author: `njshah4`) |
| T-75 | Implement initial `CrawlViewModel` | Architecture | Unassigned |
| T-76 | Implement `FeedViewModel` (connect CameraScreen captures to HomeScreen feed) | Camera / Social | Unassigned |
| T-77 | Implement `ProfileViewModel` (persist profile updates & avatar to Firebase) | Profile | Unassigned |
| T-78 | Implement `NotificationViewModel` (low priority) | Notifications | Unassigned |
| T-74 | Fix: Directions from bars screen does not work | Bugfix | Unassigned |
| T-64 | Fix: Make sure deals aren't repetitive on bar deals page | Backend / Deals | Unassigned |
| T-73 | Fix: Improve Gemini's determination of a bar and finding deals | Backend / LLM | Unassigned |
| T-42 | Schedule Gemini run to populate database | Backend / LLM | Arnav Garg (`garg54`) |
| T-59 | Add images for each bar on Browse Bars screen | Browse UI | Unassigned |
| T-79 | Fake crawls for guest users in mock data | Guest Mode | Unassigned |
| T-62 | Vibe reporting (sub-task of T-40) | Social (M4) | Unassigned |
| T-63 | Community photo feed & bar galleries (sub-task of T-40) | Social (M4) | Unassigned |
| T-65 | Publishing crawl feeds & crawl cloning (sub-task of T-40) | Social (M4) | Unassigned |
| T-66 | Personalized crawl generator (sub-task of T-40) | Social (M4) | Unassigned |
| T-68 | Friends & Username linking (Parent for T-69, T-70, T-71) | Social (M4) | Unassigned |
| T-69 | Unique username registration lookup (sub-task of T-68) | Social (M4) | Unassigned |
| T-70 | Lightweight friend connections (sub-task of T-68) | Social (M4) | Unassigned |
| T-71 | Friend-scoped crawl sharing & activity (sub-task of T-68) | Social (M4) | Unassigned |
| T-67 | Add friends feature, database edit | Social (M4) | Unassigned |
| T-72 | View friends on map ("last seen at this location") | Social (M4) | Unassigned |
| T-57 | Add reviews from app users instead of Google Maps | Social (M4) | Unassigned |
| T-58 | Add vibe check pop up | Social (M4) | Unassigned |

## Blocked

| ID | Blocked By | What Is Needed, From Whom |
| :--- | :--- | :--- |
| — | — | No items currently flagged as blocked in GitLab. |

## Milestones

Align these with the project deadlines on Canvas.

| Milestone | Due | Goal | Acceptance Criteria Targeted | Status |
| :--- | :--- | :--- | :--- | :--- |
| M1 | October 23, 2026 | Android project builds and users can navigate through Home, Browse, Map, Bar Details, Crawl Planner, Crawl Summary, and Profile using mock data | AC-01 to AC-14 initial implementation | [Completed] |
| M2 | November 6, 2026 | Display real bar information, allow users to add/remove bars from a crawl, connect the app to the backend, and begin Maps/Places integration | Core Must-have functionality | [Completed] |
| M3 | November 20, 2026 | Complete the core crawl experience, including arranging stops, saving itinerary order, and reopening saved crawls | All Must-have functionality | [In Progress] |
| M4 | December 4, 2026 | Add remaining features where feasible and complete UI polish, accessibility, loading/error states, testing, and showcase preparation | Must-have and selected Should-have functionality | [Not Started] |
| Final | TBD | Deliver the polished final Crawl application and demo | All completed project criteria | [Not Started] |

## Done

| ID | Task | Implements | Owner |
| :--- | :--- | :--- | :--- |
| T-01 | Logo | UI / Assets | Nishka Shah (`njshah4`) |
| T-02 | Navigation | Core Flow | Anya Kachru & Nishka Shah (`kachru`, `njshah4`) |
| T-03 | Replace `MockData.kt` with real bar data API | Backend | Arnav Garg (`garg54`) |
| T-04 | Add/Remove Bar buttons | Crawl Planner | Anya Kachru (`kachru`) |
| T-05 | Maps UI, Bar Details, Crowd report, Favorites UI | UI | Kamron Williams (`kcwilliams9`) |
| T-06 | Google Maps API | Maps | Kamron Williams (`kcwilliams9`) |
| T-07 | Gradle build setup | Setup | Amrita Sundaram (`asundaram8`) |
| T-08 | UI for main crawl planning screens | Crawl Planner | Anya Kachru (`kachru`) |
| T-09 | Profile UI & Flow integration | Profile | Nishka Shah (`njshah4`) |
| T-10 | Setup, Nav Architecture & Repo Docs | Architecture | Amrita Sundaram (`asundaram8`) |
| T-11 | Browse live-data integration & UI for browse screen | AC-05 | Arnav Garg & Nishka Shah (`garg54`, `njshah4`) |
| T-12 | Camera Integration | Camera | Anya Kachru (`kachru`) |
| T-13 | Write `design.md` UI section | AC-15 | Kamron Williams (`kcwilliams9`) |
| T-14 | Set up Google Places and load live Madison bars | AC-16 | Kamron Williams (`kcwilliams9`) |
| T-15 | Show live Madison bars on a Google Map with interactive pins | AC-17 | Kamron Williams (`kcwilliams9`) |
| T-16 | Load live photos and add directions on Bar Details | AC-18 | Kamron Williams (`kcwilliams9`) |
| T-17 | Change theme across UI | Theme | Nishka Shah (`njshah4`) |
| T-18 | New Create Crawl Button | Crawl Planner | Anya Kachru (`kachru`) |
| T-19 | Filtering - multiples | Browse | Nishka Shah (`njshah4`) |
| T-20 | Implement LLM, Storage, Backend to replace `MockData.kt` | Backend / LLM | Arnav Garg (`garg54`) |
| T-21 | Account Page | Settings | Kamron Williams (`kcwilliams9`) |
| T-22 | Notifications Page | Settings | Anya Kachru (`kachru`) |
| T-24 | About Crawl Page | Settings | Kamron Williams (`kcwilliams9`) |
| T-25 | Fix Crawl Summary UI | Crawl Summary | Amrita Sundaram (`asundaram8`) |
| T-26 | Fix: Can't add bar to crawl from map-bar details screen | Bugfix | Kamron Williams (`kcwilliams9`) |
| T-28 | Reorder Bars on Crawl Screen | Crawl Planner | Anya Kachru (`kachru`) |
| T-29 | Test navigation routing and screen functionality integration | QA | Amrita Sundaram (`asundaram8`) |
| T-30 | Finish `design.md` | Docs | Kamron Williams (`kcwilliams9`) |
| T-31 | Connect backend server to frontend | Backend | Arnav Garg & Nishka Shah (`garg54`, `njshah4`) |
| T-33 | Update `CONVENTIONS.md` | Docs | Amrita Sundaram (`asundaram8`) |
| T-34 | Firebase Login Auth | Auth | Amrita Sundaram (`asundaram8`) |
| T-36 | Crawl Planner Stop Arranging & Reordering | Crawl Planner | Anya Kachru (`kachru`) |
| T-37 | Saving & Reopening Crawls Flow | Crawl Persistence | Anya Kachru (`kachru`) |
| T-38 | Dynamic Crawl Summary & Active Crawl Execution | AC-11 | Anya Kachru (`kachru`) |
| T-39 | Verify user data persistence (favorites & crowd reports) | Persistence | Nishka Shah (`njshah4`) |
| T-41 | Create stronger password requirements for account | Auth | Amrita Sundaram (`asundaram8`) |
| T-43 | Create a track my crawl feature for map | Map | Kamron Williams (`kcwilliams9`) |
| T-44 | Re-work UI for Map | Map | Kamron Williams (`kcwilliams9`) |
| T-46 | Add friends button | Social UI | Team (`T_23`) |
| T-47 | Design Change: Moving Favorite Bars | Browse UI | Anya Kachru (`kachru`) |
| T-48 | UI Updates - Hey Bucky Box | Home UI | Anya Kachru (`kachru`) |
| T-49 | Home Screen UI Updates | Home UI | Anya Kachru (`kachru`) |
| T-50 | Implement login screen for Firebase upon app open | Auth | Amrita Sundaram (`asundaram8`) |
| T-51 | Allow Google Maps 5-mile radius search & Gemini deals/events | Maps / LLM | Arnav Garg (`garg54`) |
| T-52 | Add a toggle light and dark mode | Theme | Nishka Shah (`njshah4`) |
| T-53 | Add a zoom out feature to the map | Map | Kamron Williams (`kcwilliams9`) |
| T-54 | Fix camera (in-app back button) | Camera | Amrita Sundaram (`asundaram8`) |
| T-55 | Make map follow the light and dark toggle | Theme / Map | Kamron Williams (`kcwilliams9`) |
| T-60 | Add a start/end crawl feature | Crawl Execution | Kamron Williams (`kcwilliams9`) |
| T-61 | Fill in bar picture for browse bar | Browse UI | Kamron Williams (`kcwilliams9`) |

Move tasks here when they are merged. Record AI assistance for each task as required by the CS407 Use of Generative AI Policy; cite AI-assisted code in the code itself using the policy's required format.

| ID | Task | Completed | Merge Request | AI Assistance |
| :--- | :--- | :--- | :--- | :--- |
| T-01 | Logo | 2026-10-29 | !23 | Yes |
| T-07 | Gradle build setup | 2026-10-29 | !3, !12, !17 | Yes |
| T-08 | UI for main crawl planning screens | 2026-10-29 | !4, !6, !8, !9 | Yes |
| T-09 | Profile UI & Flow integration | 2026-10-29 | !17 | Yes |
| T-10 | Setup, Nav Architecture & Repo Docs | 2026-10-29 | !2, !5, !10, !11, !13, !14, !16, !18, !33 | Yes |
| T-11 | Browse live-data integration (Browse consumes shared BarsViewModel bar list, preserves live search/category filtering) | 2026-10-29 | !42 | Yes |
| T-02 | Navigation | 2026-11-02 | !19, !21 | Yes |
| T-03 | Replace MockData.kt with real bar data API | 2026-11-02 | !43 | Yes |
| T-04 | Add/Remove Bar buttons | 2026-11-02 | !35 | Yes |
| T-05 | Kamron Williams: Maps UI, Bar Details, Crowd report, Favorites UI | 2026-11-02 | !26 | Yes |
| T-13 | Kamron: AC-15: Write design.md UI section | 2026-11-02 | !25 | Yes |
| T-15 | Kamron Williams: AC-17: Show live Madison bars on a Google Map with interactive pins | 2026-11-02 | !28 | Yes |
| T-16 | Kamron Williams: AC-18: Load live photos and add directions on Bar Details | 2026-11-02 | !29 | Yes |
| T-17 | Change theme across UI | 2026-11-02 | !31 | Yes |
| T-19 | Filtering - multiples | 2026-11-02 | !34 | Yes |
| T-22 | Notifications Page | 2026-11-02 | !32 | Yes |
| T-29 | Test navigation routing and screen functionality integration | 2026-11-02 | !21 | Yes |
| T-12 | Camera Integration | 2026-11-09 | !30, !54 | Yes |
| T-14 | Kamron Williams: AC-16: Set up Google Places and load live Madison bars | 2026-11-09 | !27 | Yes |
| T-21 | Account Page | 2026-11-09 | !44 | Yes |
| T-25 | Fix Crawl Summary UI | 2026-11-09 | !41 | Yes |
| T-30 | Finish design.md | 2026-11-09 | !25, !50 | Yes |
| T-33 | Update CONVENTIONS.md | 2026-11-09 | !22, !51 | Yes |
| T-20 | Implement LLM, Storage, Backend to replace MockData.kt | 2026-11-11 | !43, !52 | Yes |
| T-06 | Google Maps API | 2026-11-16 | !27, !28 | Yes |
| T-18 | New Create Crawl Button | 2026-11-16 | !66, !75 | Yes |
| T-24 | About Crawl Page | 2026-11-16 | !60 | Yes |
| T-26 | Fix: Can't add bar to crawl from map-bar details screen | 2026-11-16 | !68 | Yes |
| T-28 | Reorder Bars on Crawl Screen | 2026-11-16 | !66 | Yes |
| T-34 | Firebase Login Auth | 2026-11-16 | !58, !59 | Yes |
| T-36 | Crawl Planner Stop Arranging & Reordering | 2026-11-16 | !66 | Yes |
| T-38 | Dynamic Crawl Summary & Active Crawl Execution | 2026-11-16 | !66, !67, !75 | Yes |
| T-41 | Create stronger password requirements for account | 2026-11-16 | !73 | Yes |
| T-43 | Create a track my crawl feature for map | 2026-11-16 | !69 | Yes |
| T-44 | Re-work UI for Map | 2026-11-16 | !68 | Yes |
| T-46 | Add friends button | 2026-11-16 | !82, !84 | Yes |
| T-47 | Design Change: Moving Favorite Bars | 2026-11-16 | !61 | Yes |
| T-48 | UI Updates - Hey Bucky Box | 2026-11-16 | !62 | Yes |
| T-49 | Home Screen UI Updates | 2026-11-16 | !63 | Yes |
| T-50 | Implement login screen for Firebase upon app open | 2026-11-16 | !64 | Yes |
| T-52 | Add a toggle light and dark mode | 2026-11-16 | !65 | Yes |
| T-53 | Add a zoom out feature to the map | 2026-11-16 | !68 | Yes |
| T-55 | Make map follow the light and dark toggle | 2026-11-16 | !71 | Yes |
| T-60 | Add a start end crawl feature | 2026-11-16 | !77 | Yes |
| T-61 | Fill in bar picture for browse bar | 2026-11-16 | !78 | Yes |
| T-39 | Verify user data persistence | 2026-11-17 | !80 | Yes |
| T-51 | Allow google maps to search over bars in a 5 mile radius of user location and have gemini search for deals and events from those bars | 2026-11-17 | !72 | Yes |
| T-37 | Saving & Reopening Crawls Flow | 2026-11-18 | !79 | Yes |
| T-31 | Connect backend server to frontend | 2026-11-19 | !48, !53 | Yes |
| T-54 | Fix camera | 2026-11-19 | !83 | Yes |