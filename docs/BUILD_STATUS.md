# Rely — Build Status

**Last Updated:** 2026-11-28 (Tap Lock Strong-Authentication Flow)
**Current Phase:** Complete

---

## 1. What Was Fixed
- **Automatic Shorts + Reels Counter (`ShortFormAccessibilityService.kt`, `ShortFormFeedDetector.kt`, `LimitsScreen.kt`, `AppLimitsStorage.kt`):**
  - Removed manual `+1` / `+10` Shorts and Reels buttons.
  - Added user-enabled `ShortFormAccessibilityService` observing **only** `com.google.android.youtube` and `com.instagram.android` for active Shorts/Reels feed-item transitions, deduplicating repeated events for the same item and ignoring app home/browsing screens.
  - Video titles, captions, and screenshots are never saved or uploaded; counts reset at local midnight.
  - Preserved 50-item milestone reminders (50–350 when **Show floating counter** is on) and 350 whole-app pause when enabled.
- **Focus Biometric Lock Fix (`FocusBiometricPolicyManager.kt`, `PaperFlightController.kt`, `FocusScreen.kt`):**
  - Replaced the owner-restricted keyguard biometric flags with Android Device Admin's `<force-lock />` policy, following Tap Lock's working `DevicePolicyManager.lockNow()` approach.
  - Rely dynamically watches for `ACTION_SCREEN_OFF` while its foreground service is active and calls `lockNow()` only during an unpaused Focus phase. Android requires PIN, pattern, or password for the next unlock; breaks, pauses, and ended sessions do not trigger it.
  - The foreground monitor now starts for this feature without requiring Usage Access or overlay permission. If Android rejects force-lock, the setting turns off and the UI explains that Rely Device Admin must be deactivated and reactivated.
  - The feature requires a secure phone credential and Rely Device Admin. Physical-device verification is still needed; OEM lock-screen behavior may vary.
- **Usable App-Limit Delete Action (`LimitsScreen.kt`):**
  - Replaced the small trash icon button with a `48dp` minimum-height `Remove` button (`contentDescription = "Remove <App> limit"`) and a confirmation dialog before deleting.
- **Cohesive Slate / Steel Blue Theme (`Color.kt`, `Theme.kt`, `PaperCard.kt`, `FloatingCounterOverlayManager.kt`, `CircleScreen.kt`, `CircleRepository.kt`, `FirebaseCircleRepository.kt`, `widget_paperflight.xml`):**
  - Replaced coral/purple accents with a slate/steel blue palette (`#7396C8` dark / `#4A6FA5` light, deeper pressed `#5678AA` / `#355482`, pale selected `#222B38` / `#E4ECF7`) across System, Light, and Dark modes.

---

## 2. Verification Log
- **Android (`android/`):**
  - Command: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (with `JAVA_HOME=C:\Users\Admin\.jdks\jbr-21.0.11`, `ANDROID_HOME=C:\Users\Admin\AppData\Local\Android\Sdk`).
  - Result: **BUILD SUCCESSFUL** in 43s (`:app:testDebugUnitTest` and `:app:assembleDebug` passed).
  - Latest Tap Lock strong-auth changes: `assembleDebug --no-daemon` succeeded with Java 21 and the installed Android SDK (`BUILD SUCCESSFUL in 29s`).
  - Debug APK Output Path: `android/app/build/outputs/apk/debug/app-debug.apk`
