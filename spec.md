# Specification

**Owns:** what the app should do and what counts as success.
**Does not own:** technologies, storage, or class names (see [design.md](./design.md)); tasks and schedule (see [plan.md](./plan.md)).

**Due:** M1 (initial draft of all sections) · M2 (complete) · Update whenever required behavior changes, *before* changing the code.

[Back to INDEX](./INDEX.md)

---

## 1. Project Idea

**Problem:** UW–Madison students have no single place to plan a night out. Which bars are busy, how long the lines are, what specials are running, and what people are ordering is scattered across group chats, social media stories, and word of mouth. Existing apps (Barfly, LineLeap) target bigger cities and have little or no Madison data. Groups waste time deciding where to go and in what order, and often end up in a long line or at a bar that doesn't fit the night they wanted.

**Solution:** Crawl is a Madison-only Android app for planning a night at the bars. Students can browse and search bars by vibe, see each bar's crowd level, estimated wait, hours, deals, popular drinks, and reviews, and build an ordered bar crawl with estimated time and cost. Users report how crowded a bar is so others know where's busy. The app relies on these mobile capabilities:

- **Camera** — users photograph drinks and the crowd so others can see the vibe before going.
- **Location** — a map of nearby bars so students on foot can plan a walkable route.
- **Live updates** — crowd and wait information refreshes throughout the night.

**In scope:**

- Seven screens: Home, Browse, Map, Bar Details, Crawl Planner, Crawl Summary, Profile, connected by a bottom navigation bar.
- Bar discovery: featured bars, trending crawls, search, and category filters.
- Bar information: crowd level, wait time, hours, address, deals, popular drinks, reviews, and photos.
- Crowd reporting (Low / Medium / High) and favoriting bars.
- Creating, reordering, and reviewing a bar crawl, including a cost and time summary.
- Shared data across users so crowd reports, reviews, and photos are visible to everyone.

**Out of scope:**

- Bars outside Madison.
- Ordering drinks, paying, buying cover, or skipping lines through the app.
- Rideshare or transit booking.
- Age/ID verification.
- Direct messaging or a friends/social feed.
- iOS version.

## 2. Users

**Target users:** UW–Madison students (21+) going out to bars around campus, State Street, and the Capitol area, mostly in groups and mostly on foot. They use the app on their phone right before and during a night out, often deciding on the spot where to go next.

| ID | User Story | Priority |
|----|------------|----------|
| US-01 | As a student going out tonight, I want to see featured bars and trending crawls when I open the app so that I can quickly get ideas for where to go. | Must have |
| US-02 | As a student with a specific vibe in mind, I want to search and filter bars by name, drink, or category so that I can find a bar that fits what my group wants. | Must have |
| US-03 | As a student choosing between bars, I want to see a bar's crowd level, wait time, hours, deals, and reviews so that I can avoid long lines and pick the best deal. | Must have |
| US-04 | As a student who walks everywhere, I want to see bars on a map and report how crowded a bar is so that I can plan a walkable route and help others know where's busy. | Should have |
| US-05 | As a student planning with friends, I want to build an ordered crawl, review it afterward, and save favorite bars to my profile so that my group stays on the same plan and I can repeat good nights. | Should have |
| US-06 | As a student using the app, I want to edit my name, username, email, and profile picture so that my profile shows who I am to my friends. | Should have |
| US-07 | As a student on a crawl, I want the app to track my location live, drawing my path on the map (visited vs. not yet visited in different colors) and timing how long I spend at each bar, so that I can see my progress and keep the crawl on schedule. | Should have |
| US-08 | As a student looking for deals, I want accurate deals that come straight from the bars and stay up to date with what each bar is offering that day, so that I can trust the deals I see when choosing where to go. | Nice to have |

## 3. Acceptance Criteria

Write success before code. Each criterion describes **observable behavior** that someone could check without reading the code. Avoid vague goals such as "make it work" or "should be fast."

| ID | Behavior | Observable Result | User Story | Priority |
|----|----------|-------------------|------------|----------|
| AC-01 | Every screen has a destination | Home, Browse, Map, Bar Details, Crawl Planner, Crawl Summary, and Profile can each be opened, and each shows its own title/content. | US-01–US-05 | Must have |
| AC-02 | Bottom navigation | A bottom bar is visible on all top-level screens; tapping each item opens that screen and highlights the selected item. | US-01–US-05 | Must have |
| AC-03 | App builds and runs from the README | A teammate following only the README steps on a fresh clone can build the app and launch it on the Android Emulator with no errors. | — | Must have |
| AC-04 | Home screen | Opening the app shows a welcome banner, a horizontally scrolling row of at least 3 featured bars, and at least 2 trending crawl cards showing their stops, total time, and cost. Tapping a featured bar opens that bar's details. | US-01 | Must have |
| AC-05 | Browse: search and filter | Typing "happy" lists only bars whose name, drink, or category matches; users can select multiple category chips at once and bars matching any selected category are shown; selecting "All" clears active category filters and shows all bars; a search with no matches shows a "no bars match" message instead of an empty screen. Tapping a bar opens its details. | US-02 | Must have |
| AC-06 | Consistent sample data | The same bar shows the same name, rating, crowd level, and deals on Home, Browse, Map, Bar Details, and Profile. | US-01–US-05 | Must have |
| AC-07 | Map with bar pins | The Map screen shows a pin for each bar; tapping a pin shows a preview card with the bar's name, rating, and crowd level, and tapping the card opens that bar's details. | US-04 | Should have |
| AC-08 | Bar Details | A bar's page shows its photos, address, hours, current crowd level and wait, active deals, popular drinks, and reviews, plus an "Add to Crawl" button. | US-03 | Must have |
| AC-09 | Crowd report and favorite | Tapping "Report Crowd" opens a dialog with Low / Medium / High; choosing one closes the dialog and updates the crowd indicator shown on that bar. Tapping the heart fills it, and the bar appears in Profile favorites; tapping again un-fills it and removes it. | US-03, US-04 | Should have |
| AC-10 | Crawl Planner | The planner lists crawl stops in numbered order with estimated stay times and a running total time and cost; moving a stop up or down changes its number, and adding a bar adds it as the last stop. | US-05 | Should have |
| AC-11 | Crawl Summary | After a crawl, the summary shows which stops were visited vs. skipped, a timeline of arrival times, a per-stop cost breakdown with a total, and a "Share Crawl" button that gives visible feedback when tapped. | US-05 | Nice to have |
| AC-12 | Profile | The Profile screen shows the user's name and avatar, a list of saved crawls, a grid of favorite bars, and a settings menu. | US-05 | Should have |
| AC-13 | Bars always open the right details page | Tapping a bar on Home, Browse, Map, or Profile opens the details page for that exact bar (same name shown), and Back returns to the previous screen. | US-01–US-05 | Must have |
| AC-14 | End-to-end click-through | Starting from Home, a tester can reach all 7 screens and return, with no crashes, blank screens, or buttons that do nothing. | US-01–US-05 | Must have |
| AC-15 | About Crawl page | Tapping "About Crawl" in the Profile settings menu opens a page showing the app name and version, "What is Crawl?", "Our Goal", "What You Can Do", and "Meet the Team" sections; swiping down or tapping outside closes it and returns to Profile. | — | Nice to have |
| AC-16 | Track my crawl on the map | When the crawl has at least one stop, the Map shows a "Track my crawl" button; tapping it hides all other bars, numbers the crawl's stops in order, draws the walking route between them, and shows the total walk time and distance. Tapping a stop shows "Stop X of Y" and the walk time to the next stop, and the user's location appears on the map if location access was allowed. Tapping "Show all bars" returns to the normal map. | US-07 | Should have |
| AC-17 | Start a crawl | Adding bars only plans a crawl. Tapping "Start crawl" on the Map or the Crawl Planner checks the user's location: if they are within about 50 m of the first bar the crawl starts; otherwise the Map shows walking directions from their location to the first bar and the crawl starts automatically when they arrive. While a crawl is running, the Map shows "Stop X of Y" with the next bar, plus "Next stop" and "End crawl" buttons. Tapping "Finish crawl" on the last stop moves the crawl out of the current crawl and into "Crawl History" on Profile (bars and date); "End crawl" stops early and keeps the planned bars. If location is off, the user is asked to turn it on. | US-07 | Should have |
| AC-18 | Accessibility page | Tapping "Accessibility" in the Profile settings menu opens a page that explains how Crawl supports accessibility and has buttons that open the phone's Accessibility settings and Display (font size) settings. Each button is at least 48 dp tall and is announced by TalkBack with its action, and section titles are announced as headings. The page scrolls and has no cut-off text at the largest font size; swiping down or tapping outside closes it and returns to Profile. | — | Nice to have |

## 4. Quality Requirements

**Due: M2.** List two to four requirements that apply across features. Make them observable, like acceptance criteria.

| ID | Requirement | How It Is Checked |
|----|-------------|-------------------|
| QR-01 | Crowd level is never shown by color alone; every indicator also shows a text label (Low / Medium / High). | Inspect every screen showing a crowd level and confirm the label is present; view in grayscale mode. |
| QR-02 | Every screen is readable in both light and dark mode. | Switch the emulator between light and dark mode and walk through all 7 screens checking for unreadable text or missing content. |
| QR-03 | Switching between bottom-nav screens feels instant on the emulator (no visible loading delay). | Tap through all bottom-nav items repeatedly on the emulator; no spinner or blank frame should appear. |
| QR-04 | Every interactive element is announced by TalkBack with a meaningful label. | Walk through each screen with TalkBack enabled and confirm buttons, chips, and icons (heart, search, clear) are announced. |

## 5. Open Questions

- How do we keep crowd reports trustworthy — should old reports expire (e.g., after 1 hour), and how do we handle bars with no recent reports?
- Do community photos need moderation or a report button before they are shown publicly?
- Should a crawl be shareable with friends who are editing it together, or is sharing view-only?
- Where will bar information and weekly deals come from long-term — entered by our team, by users, or by bars themselves?
- Do we need an age (21+) confirmation on first launch?