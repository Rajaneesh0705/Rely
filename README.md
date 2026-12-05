# Rely

An original, paper-first focus and screen-habit companion for **Android** (priority) and **iPhone** (companion SwiftUI foundation), built with zero paywalls, zero subscriptions, and honest platform boundaries. (Technical Android application ID remains `com.paperflight.app` for upgrade compatibility.)

## Repository Layout
- `android/` — Native Android app (Kotlin, Jetpack Compose, Material 3, Gradle 8.9).
- `ios/` — Native iOS SwiftUI companion structure (requires macOS + Xcode + Apple `com.apple.developer.family-controls` entitlement).
- `shared/` — Shared design tokens and local-only Telugu encouragement message bundle.
- `docs/` — Product brief, platform capabilities, architecture, and build status.
- `saved-projects/` — User-preserved reference APKs (untouched).

## Current Feature Status
- **Part 1 (Complete):** Paper-first design system, `System` (default) / `Light` / `Dark` theme selector, 5-tab navigation shell, iOS foundation, and platform capability documentation.
- **Part 2 (Complete):**
  - Focus sessions (**Timer**, **Stopwatch**, **Pomodoro**) with pause/resume/finish/abandon and state restoration across navigation and app recreation.
  - Configurable break duration & allowed break counts, with automatic return to focus and exhausted-break guardrails.
  - Deliberate **Emergency Override** protected by an app-specific passcode stored only as a salted `PBKDF2WithHmacSHA256` verifier (never plaintext, never uses device PIN or account passwords).
  - Persistent daily **Streak tracking** (1 completed focus session = 1 streak day).
  - 15 original local **Telugu** encouragement messages (`shared/telugu-motivation.json` & Android assets).
  - **4 editable starter schedules** (*Morning Study*, *Afternoon Study*, *Evening Study*, *Night Study*) plus custom schedule CRUD and conflict detection.
- **Part 3 (Complete):** Android app limits (up to 4h), local-calendar daily reset, `GuardrailMonitorService` + `BlockerActivity`, YouTube Learning Mode, honest Shorts/Reels counter with 50-milestone Telugu messages, and daily/weekly usage analyzer.
- **Part 4 (Complete):** Local profile, multiple independent focus groups, invite codes, per-group sharing privacy, Focus & Scroll Battles with fair tie ranking, local Daily Habit Reports (peak scrolling period & longest session), and `CircleRepository` + `LocalDemoCircleRepository`.
- **Part 5 (Complete):**
  - **Android Home-Screen Widgets:** Configurable `PaperFlightWidgetProvider` + `WidgetConfigActivity` covering focus status, streak, usage summary, app limits, Shorts/Reels status (`Estimated` / `Unavailable`), next enabled schedule, and group competition summary, with deep-links into the matching PaperFlight tab.
  - **iOS SwiftUI Companion (`ios/`):** Complete SwiftUI source for `Home`, `Focus`, `Schedules`, `Limits`, `Circle`, `Reports`, `Settings`, and `WidgetKit` (`PaperFlightWidget.swift`), plus Xcode/FamilyControls setup guide in `ios/README.md` (requires macOS + Xcode to compile).
- **Part 1 of 3 (New Enhancement Series — Complete):**
  - **Cross-Phone Friend Invites (Firebase-Ready):** `FirebaseCircleRepository` uses Anonymous Auth and direct Cloud Firestore operations protected by `firebase/firestore.rules` (no Cloud Functions), with invite codes, `rely://join?code=...` deep links, Copy & Android Share Sheet actions, typed error states, and separation from local demo groups. Cross-phone invites require adding `android/app/google-services.json` and deploying the Firestore rules.
  - **Daily Focus Goal & Ring:** Prominent circular progress ring on Home with today's focused time, editable daily goal (hours + minutes), 7-day progress row, custom Timer hours/minutes (rejecting `0m`), and midnight/timezone-safe interval attribution (`FocusTimeAttribution`) excluding breaks, pauses, and abandoned sessions.
  - **Part 2 of 3 (UI Redesign — Complete):**
    - **Dark-First Rely Theme:** Warm near-black canvas (`#131210`), soft dark cards (`#1C1A17`), ivory text (`#F5F0E6`), and restrained coral accent (`#E57A5C`) as the default theme, plus a redesigned high-contrast Light theme (`#FBF9F5` / `#FFFFFF`) and System option.
    - **Simplified Navigation & Copy:** Renamed tabs to **Home**, **Focus**, **Limits**, **Friends**, and **Usage**; replaced "Circle" with **Friends**; moved technical details into compact **Help / How this works** dialogs; and made every visible Rely paper-rocket mark tap to return **Home** without ending an active focus session.
  - **Core Fixes & Policy Enhancements (Latest):**
    - **Daily App Limits Enforcement:** Removed silent YouTube Learning bypass on daily limits, fixed `getCurrentForegroundPackage()` lookback + pause/screen-off tracking, auto-enabled monitoring when limits are enabled, and separated Usage Access, Overlay, and Floating Counter states.
    - **Unified Shorts + Reels Counter & Floating Reminders:** Replaced Off/Estimate choices and `minutes * 2` with one `Shorts + Reels (Est.)` counter from `UsageEvents` visits + dwell bursts, movable Paper Rocket counter chip over YouTube/Instagram, and brief dismissible `"Stop the Shorts"` / `"Stop the Reels"` reminders + side markers at 50–350 (memes removed).
    - **Focus Floating Timer & Full App Picker:** Movable Paper Rocket focus timer chip over other apps + progress markers, simple completion/milestone notes (no memes), and removed the 30-app cap so all installed apps appear in the picker.
    - **Strong Unlock After Screen-Off During Focus:** Added Android Device Admin's `force-lock` policy and call `DevicePolicyManager.lockNow()` on the screen-off event only while an unpaused Focus phase is active. Android then requires the phone credential (PIN, pattern, or password) for the next unlock; Rely does not attempt owner-restricted biometric keyguard flags. If Android rejects the permission, the setting turns off and directs the user to deactivate/reactivate Rely Device Admin.

## Building & Installing Android Debug APK (Windows)
Ensure `ANDROID_HOME` points to your Android SDK and `JAVA_HOME` points to JDK 17–21 (e.g., `jbr-21.0.11`):

```powershell
cd android
.\gradlew.bat assembleDebug
```

Output APK path: `android/app/build/outputs/apk/debug/app-debug.apk`

Install on a connected Android phone:

```powershell
adb install android/app/build/outputs/apk/debug/app-debug.apk
```

Then grant optional system permissions when prompted (or in Android Settings):
1. **Usage Access:** `Settings > Special app access > Usage access > PaperFlight > Allow`
2. **Display over other apps:** `Settings > Apps > PaperFlight > Display over other apps > Allow`
3. **Notifications:** Allow when prompted for schedule and break reminders
