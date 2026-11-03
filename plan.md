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
|----|------|------------|-------|----------------|
| T-01 | Initialize the Android project, shared theme, navigation architecture, and build setup | AC-01, AC-02, AC-03 | Amrita Sundaram | `feature/T-01-navigation` |
| T-02 | Create shared mock data and implement the Home and Browse Bars screens | AC-04, AC-05, AC-06 | Arnav Garg | `feature/T-02-discovery` |
| T-03 | Implement the Map, Bar Details, crowd report, and favorites UI | AC-07, AC-08, AC-09 | Kamron Williams | `feature/T-03-map-details` |
| T-04 | Implement the Crawl Planner and Crawl Summary screens | AC-10, AC-11 | Anya Kachru | `feature/T-04-crawl` |
| T-05 | Complete project planning documents, implement Profile, integrate the screen flow, and prepare the M1 demo | AC-12, AC-13, AC-14 | Nishka Shah | `feature/planning-docs` |
| T-09 | Allow multiple Browse category filters to be selected at once | AC-05 | Nishka Shah | `feature/T-09-multi-filter-browse` |

## Next

| ID | Task | Implements | Owner |
|----|------|------------|-------|
| T-06 | Connect the app to the selected backend and save/retrieve a user's crawl and selected bars | M2 core functionality | Unassigned |
| T-07 | Integrate Google Maps/Places for real Madison bar locations and basic bar information | M2 map/location functionality | Unassigned |
| T-08 | Replace mock-only bar information with real or backend-supported data where feasible | M2 bar data functionality | Unassigned |

## Blocked

| ID | Blocked By | What Is Needed, From Whom |
|----|------------|---------------------------|
| T-05 | Cross-screen integration depends on the other M1 screens and navigation being completed | Navigation from Amrita and completed screens from Arnav, Kamron, and Anya |

## Milestones

Align these with the project deadlines on Canvas.

| Milestone | Due | Goal | Acceptance Criteria Targeted | Status |
|-----------|-----|------|------------------------------|--------|
| M1 | October 23, 2026 | Android project builds and users can navigate through Home, Browse, Map, Bar Details, Crawl Planner, Crawl Summary, and Profile using mock data | AC-01 to AC-14 initial implementation | [Completed] |
| M2 | November 6, 2026 | Display real bar information, allow users to add/remove bars from a crawl, connect the app to the backend, and begin Maps/Places integration | Core Must-have functionality | [ ] |
| M3 | November 20, 2026 | Complete the core crawl experience, including arranging stops, saving itinerary order, and reopening saved crawls | All Must-have functionality | [ ] |
| M4 | December 4, 2026 | Add remaining features where feasible and complete UI polish, accessibility, loading/error states, testing, and showcase preparation | Must-have and selected Should-have functionality | [ ] |
| Final | TBD | Deliver the polished final Crawl application and demo | All completed project criteria | [ ] |

## Done

Move tasks here when they are merged. Record AI assistance for each task as required by the CS407 Use of Generative AI Policy; cite AI-assisted code in the code itself using the policy's required format.

| ID | Task | Completed | Merge Request | AI Assistance |
|----|------|-----------|---------------|---------------|
