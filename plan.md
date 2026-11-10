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

## Next

| ID | Task | Implements | Owner |
|----|------|------------|-------|


## Blocked

| ID | Blocked By | What Is Needed, From Whom |
|----|------------|---------------------------|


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
| ID | Task | Implements | Owner |
|----|------|------------|-------|
|T-|Task|AC-|Owner|
|T-02|Navigation||kachru & njshah4|
|T-04|Add/Remove Bar||kachru|
|T-08|UI for Main Crawl Planning Screens|AC-|kachru|
|T-22|Notifications Page|AC-|kachru|
|T-18|New Create Crawl Button||kachru|
|T-11|Browse live-data integration (Browse consumes shared BarsViewModel bar list, preserves live search/category filtering)|AC-05|Nishka Shah|

Move tasks here when they are merged. Record AI assistance for each task as required by the CS407 Use of Generative AI Policy; cite AI-assisted code in the code itself using the policy's required format.

| ID | Task | Completed | Merge Request | AI Assistance |
|----|------|-----------|---------------|---------------|
| T-11 | Browse live-data integration (Browse consumes shared BarsViewModel bar list, preserves live search/category filtering) | 2026-11-02 | — | Yes |
