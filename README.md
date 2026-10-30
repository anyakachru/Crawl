<img src="./docs/assets/icon/icon.png" alt="[App Name] icon" width="96">

# Crawl

[One or two sentences: what the app does and for whom.]

**Start here:** [INDEX](./INDEX.md)

> **For teams:** This README explains what the project is and how to run and check it. Requirements, design, and tasks live in their own files, listed in [INDEX.md](./INDEX.md). Populate all project files as your development progresses, and keep them up to date at every milestone (M1, M2, M3, and M4). Delete this note before your M1 submission.

## Team

| Name | Wisc Email |
|------|------------|
| Anya Kachru | Kachru@wisc.edu |
| Nishka Shah | njshah4@wisc.edu |
| Amrita Sundaram | asundaram8@wisc.edu |
| Kamron Caden Williams | kcwilliams9@wisc.edu |
| Arnav Garg | garg54@wisc.edu |

**Milestone roles:** [docs/ROLES.md](./docs/ROLES.md)

## Repository Layout

Project documents are at the root of this repository. All app source code is in the `code/` folder.

```
README.md, INDEX.md, spec.md, design.md, plan.md
docs/     Supporting documents and assets
code/     App source code
```

## Setup

| Item | Detail |
|------|--------|
| Development tools | [e.g., Android Studio 2025.x; or VS Code with the Flutter extension] |
| Language and SDK | [e.g., Kotlin with Android SDK; or Dart with Flutter 3.x] |
| Target platform | [e.g., Android 8.0 (API 26) or higher, emulator or physical device] |

1. Clone this repository, using the **Clone** button on its GitLab page to copy the URL: `git clone [repository URL]`
2. Open the `code/` folder (not the repository root) in your development tool.
3. *(Optional)* To use the live Google Map and real Madison bar data, add your Google Maps Platform key to `code/local.properties` (this file is gitignored):
   ```
   MAPS_API_KEY=your_key_here
   ```
   The key needs **Maps SDK for Android** and **Places API (New)** enabled in Google Cloud. Without a key, the app runs on mock data with a stand-in map. **Never commit API keys.**
4. [How to run the app, e.g., select a device and click **Run**; or `flutter run`.]

## Checks

Run these commands from the `code/` folder. List only the commands your team has agreed on and confirmed work.

| Check | Command |
|-------|---------|
| Build | [e.g., `./gradlew assembleDebug` or `flutter build apk`] |
| Unit tests | [e.g., `./gradlew test` or `flutter test`] |
| UI tests | [e.g., `./gradlew connectedAndroidTest` or `flutter test integration_test`] |
| [Other, e.g., lint] | [command] |

To confirm the app meets its requirements, check the acceptance criteria in [spec.md](./spec.md). Record results in [docs/TESTING.md](./docs/TESTING.md).
