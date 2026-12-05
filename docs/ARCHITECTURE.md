# PaperFlight — Architecture

## 1. Chosen Architecture: Native-First Monorepo + Shared Specification

PaperFlight uses a **native-first monorepo** rather than a single cross-platform UI runtime:

```text
Rely/
├── android/          # Priority: Native Android app (Kotlin + Jetpack Compose + Material 3)
├── ios/              # Companion: Native iOS app structure (Swift + SwiftUI + Screen Time extensions)
├── shared/           # Platform-agnostic specs: design tokens, starter schedules, local Telugu messages
├── docs/             # Product brief, platform capabilities, architecture, build status
└── saved-projects/   # User-preserved reference APKs (untouched, read-only)
```

### Why Native-First?
1. **Platform-Specific Enforcement Requires Native Code:**
   - On **Android**, `UsageStatsManager`, foreground services, home-screen widgets (`Glance` / `AppWidgetProvider`), and optional usage-guardrail monitors are all native Kotlin/Android APIs.
   - On **iOS**, Apple's `FamilyControls`, `ManagedSettings`, `DeviceActivityMonitor` (which has a ~6 MB memory cap), and `DeviceActivityReportExtension` are **strictly Swift/SwiftUI**. Cross-platform frameworks (Flutter, React Native) still require writing native Swift extensions and native Kotlin services for every core screen-habit feature.
2. **Minimal Dependencies & Clear Ownership:**
   - Android builds directly with Gradle + Jetpack Compose + standard AndroidX libraries—no extra bridge layers, no custom runtime, and no third-party telemetry or paywall SDKs.
3. **Practical Windows + Future macOS Workflow:**
   - The Android app can be developed, compiled, tested, and packaged directly on Windows using the local Android SDK (`android-35` / `android-37.0`) and Gradle.
   - The `ios/` directory establishes the SwiftUI app shell, design tokens, and Screen Time extension targets cleanly so it can be opened and signed in Xcode on macOS once the `com.apple.developer.family-controls` entitlement is approved.

---

## 2. Android Module Structure (`android/`)

```text
android/
├── app/
│   ├── src/main/
│   │   ├── java/com/paperflight/app/
│   │   │   ├── MainActivity.kt                  # Single-activity Compose entry point
│   │   │   ├── data/
│   │   │   │   └── ThemePreferences.kt          # ThemeMode (System / Light / Dark) persistence
│   │   │   ├── ui/
│   │   │   │   ├── theme/
│   │   │   │   │   ├── Color.kt                 # Paper, ink, terracotta, sage, cobalt tokens
│   │   │   │   │   ├── Type.kt                  # Editorial serif/sans + tabular numerals
│   │   │   │   │   └── Theme.kt                 # PaperFlightTheme (Light / Dark / System)
│   │   │   │   ├── components/
│   │   │   │   │   ├── PaperCard.kt             # Tactile paper surface with hairline border
│   │   │   │   │   └── PaperRocketMark.kt       # Vector paper-rocket emblem & subtle accent
│   │   │   │   ├── navigation/
│   │   │   │   │   └── PaperFlightNav.kt        # Bottom navigation shell (Home, Focus, Limits, Circle, Insights)
│   │   │   │   └── screens/
│   │   │   │       ├── HomeScreen.kt            # First usable paper-first home screen + theme selector
│   │   │   │       └── PlaceholderScreen.kt     # Clean Part 1 placeholders for upcoming tabs
│   │   └── res/                                 # Strings, adaptive icon, XML theme
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

---

## 3. Shared Data & Local Content Plan (`shared/`)
- **`shared/design-tokens.json`**: Canonical paper/ink palette and spacing tokens shared across Android and iOS.
- **Local Telugu Meme Messages (Planned in Later Part):**
  - 10–20 original Telugu text meme-style messages will be bundled locally as a static JSON asset (no external API, no network call).
  - Triggered locally at every 50-count milestone up to the 350 guardrail threshold where supported.
- **Starter Schedules (Planned in Later Part):**
  - 4 curated starter schedules + user-created schedules stored locally (Room on Android, SwiftData/AppStorage on iOS).

---

## 4. Security & Privacy Boundaries
- **No secrets in repo:** No signing keystores, API keys, or private user data are committed.
- **No hidden network calls:** Parts 1–4 are 100% offline. Cross-device friend groups use `CircleRepository` backed by `LocalDemoCircleRepository` until a real authenticated backend is connected.
- **Transparent permissions:** Every system permission (Usage Access, Overlay, Notifications, Screen Time) is requested just-in-time with plain-language explanation and an immediate way to disable it.

---

## 5. Future Backend Contract & Data Boundaries (Part 4)
Actual cross-device friend groups require a real authenticated remote backend. `CircleRepository` defines the boundary so `LocalDemoCircleRepository` can be swapped for a network implementation without changing UI or domain logic:
- **Future Server Responsibilities:** User authentication, group creation/membership persistence, invite-code validation, daily summary ingestion, and leaderboard aggregation.
- **Safe to Sync (Only With Explicit Per-Group Consent):** `userId`, `displayName`, avatar color/icon, `groupId`, and consented daily aggregates (`focusMinutes`, `completedSessions`, `streakDays`, optional estimated `shortFormCount`).
- **Strictly On-Device (Never Synced):** Raw app usage logs, installed app lists, unlock timestamps, personal schedules, emergency override passcodes/verifiers, and screen contents.
- **Authorization Rule:** Every server endpoint returning group metadata, shared summaries, or leaderboards must verify that the authenticated `userId` is an active member of `groupId` before returning any data.

---

## 6. Home-Screen Widgets Architecture (Part 5)
- **Android (`android/app/src/main/java/com/paperflight/app/widget/`):**
  - `PaperFlightWidgetProvider` (`AppWidgetProvider`) reads local `PaperFlightStorage`, `AppLimitsStorage`, `UsagePreferencesStorage`, and `LocalDemoCircleRepository` to render one of 4 user-selectable `WidgetDisplayMode` views (`SUMMARY`, `FOCUS_AND_SCHEDULE`, `LIMITS_AND_REELS`, `CIRCLE_SUMMARY`) in `3×2` (`resizeMode="horizontal|vertical"`).
  - `WidgetConfigActivity` lets the user choose the display mode when placing the widget.
  - Tapping a widget launches `MainActivity` with `EXTRA_START_TAB` so it opens directly to the relevant tab (`focus`, `limits`, `circle`, or `home`).
  - Refresh behavior: `updatePeriodMillis = 1800000` (30 minutes) plus `PaperFlightWidgetProvider.requestRefresh(context)` when sessions start/complete or groups change. Widgets are read-only summaries and do not enforce blocking.
- **iOS (`ios/PaperFlight/PaperFlightWidget/PaperFlightWidget.swift`):**
  - `WidgetKit` `StaticConfiguration` supporting `.systemSmall` and `.systemMedium` families, reading shared App Group `UserDefaults(suiteName: "group.com.paperflight.app")` on a 30-minute timeline refresh budget.

---

## 7. Cross-Phone Invites, Daily Focus Ring & Usage Events (Enhancement Part 1 of 3)
- **Firebase Cross-Phone Groups (`FirebaseCircleRepository.kt`, `firebase/`):**
  - Product name is **Rely** across all user-facing UI, launcher label (`strings.xml`), notifications, widgets, and `rely://join?code=...` deep links (technical `applicationId` remains `com.paperflight.app` for upgrade compatibility).
  - Uses Firebase Anonymous Auth (installation-bound temporary `uid`) and direct Cloud Firestore operations governed by `firebase/firestore.rules`; this Spark-plan setup does not use Cloud Functions.
  - `firebase/firestore.rules` denies by default, restricts `/groups/{groupId}` and `/groups/{groupId}/summaries/{summaryId}` to members, and rejects raw app-by-app usage fields.
  - `android/app/build.gradle.kts` conditionally applies `com.google.gms.google-services` only when `android/app/google-services.json` exists, keeping the app buildable and usable without Firebase config.
  - `MainActivity` handles `rely://join?code=...` deep links (with `paperflight://join` fallback) and passes `pendingInviteCode` to `CircleScreen`.
- **Daily Focus Goal & Ring (`FocusTimeAttribution.kt`, `PaperFlightStorage.kt`, `HomeScreen.kt`, `FocusScreen.kt`):**
  - Active and completed focus intervals (`FocusInterval`) are split across local calendar days (`ZoneId.systemDefault()`) so sessions crossing local midnight or timezone changes attribute accurately, excluding breaks, paused time, and abandoned/overridden sessions.
- **Usage Events Aggregator & Auto-Refresh (`UsageEventAggregator.kt`, `AndroidUsageAnalyzer.kt`, `InsightsRefreshWorker.kt`):**
  - Replaces `INTERVAL_DAILY` bucket summation with `UsageEvents` interval clipping to `[localMidnight, now]` using a 12-hour pre-midnight lookback, handling repeated `ACTIVITY_RESUMED`, screen-off/lock, and open foreground intervals without double-counting.
  - Refreshes automatically on `InsightsScreen` open, `ON_RESUME`, and best-effort hourly via WorkManager (`InsightsRefreshWorker`).
