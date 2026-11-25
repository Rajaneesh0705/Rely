# PaperFlight iOS Companion App

This directory contains the native **Swift / SwiftUI** companion source files for PaperFlight on iPhone.

> **Important Build Note:** These Swift files were authored on Windows as part of the cross-platform repository. They have **not** been compiled in Xcode because macOS + Xcode are required to build, sign, and run iOS targets.

---

## Implemented SwiftUI Source Files
- `PaperFlight/PaperFlightApp.swift` — `@main` entry point with `@AppStorage` theme persistence (`System` default, `Light`, `Dark`).
- `PaperFlight/Theme/ThemeTokens.swift` — Paper-first color palette (`paperCanvas`, `paperSheet`, `paperFold`, `inkPrimary`, `inkSecondary`, `hairlineBorder`, `accentRocket`).
- `PaperFlight/Views/HomeView.swift` — Main `TabView` shell (`Home`, `Focus`, `Limits`, `Circle`, `Reports`) plus navigation to `Schedules` and `Settings`.
- `PaperFlight/Views/FocusView.swift` — Timer, Stopwatch, and Pomodoro modes with break controls and local session timer.
- `PaperFlight/Views/SchedulesView.swift` — 4 editable starter schedules + custom schedule creation sheet.
- `PaperFlight/Views/LimitsView.swift` — Local app limit configuration (up to 4h) with honest `FamilyControls` / `ManagedSettings` / `DeviceActivity` notices.
- `PaperFlight/Views/GroupsView.swift` — Local demo focus groups, Focus/Scroll Battle leaderboards, and per-group privacy explanation.
- `PaperFlight/Views/ReportsView.swift` — Daily focus summary, streak card, weekly focus bar chart, and honest `Unavailable on iOS` notice for Shorts/Reels & unlock counts.
- `PaperFlight/Views/SettingsView.swift` — Theme selector, PBKDF2 emergency override passcode explanation, notification settings link, and About.
- `PaperFlight/PaperFlightWidget/PaperFlightWidget.swift` — `WidgetKit` widget (`systemSmall` and `systemMedium`) showing streak, today's focus minutes, and next schedule.

---

## Requirements (macOS + Xcode)
- macOS with **Xcode 16+**
- An **Apple Developer Program** account
- Apple approval for the **`com.apple.developer.family-controls`** entitlement (required for `FamilyControls`, `ManagedSettings`, and `DeviceActivity`)

---

## Xcode Setup & Targets
Because `.xcodeproj` is not generated on Windows, create the Xcode project on macOS and add these targets:

1. **PaperFlight (Main App Target)**
   - Add all files under `ios/PaperFlight/` (excluding `PaperFlightWidget/`).
   - Add Capability: **App Groups** (`group.com.paperflight.app`) so the app and WidgetKit extension can share summary defaults.
   - Add Capability: **Family Controls** (requires Apple Developer approval).
2. **PaperFlightWidgetExtension (WidgetKit Extension Target)**
   - Include `PaperFlight/PaperFlightWidget/PaperFlightWidget.swift` and wrap `PaperFlightWidget` in a `@main WidgetBundle`.
   - Add Capability: **App Groups** (`group.com.paperflight.app`).
3. **DeviceActivityMonitor Extension Target** (optional, requires Family Controls entitlement)
   - Lightweight (~6 MB memory limit) extension for schedule intervals and `ManagedSettingsStore` app shielding.
4. **DeviceActivityReport Extension Target** (optional, requires Family Controls entitlement)
   - Privacy-sandboxed SwiftUI scene for Screen Time category/app usage.

### Provisioning & TestFlight
1. Request the `com.apple.developer.family-controls` entitlement from Apple Developer Portal (`Account -> Certificates, Identifiers & Profiles -> Additional Capabilities` / Apple review form).
2. Enable **Family Controls** and **App Groups** on your App ID and regenerate provisioning profiles.
3. Archive and upload via Xcode Organizer to **TestFlight** for physical iPhone testing (Screen Time shielding cannot be tested in the iOS Simulator).

---

## Honest Platform Boundaries (iOS)
- **No Shorts/Reels Counting:** iOS does not expose APIs to count individual YouTube Shorts or Instagram Reels views inside third-party apps. Always shown as `Unavailable on iOS`.
- **No Device Unlock Counts:** Third-party iOS apps cannot read phone unlock counts.
- **No Device Passcode / Biometric Changes:** PaperFlight never reads, stores, or alters Face ID, Touch ID, or the iOS device passcode.
- **Widgets:** `WidgetKit` widgets display read-only summaries on a 30-minute timeline budget and cannot enforce app blocking.
