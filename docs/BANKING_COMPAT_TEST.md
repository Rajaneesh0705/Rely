# Banking & Payment App Compatibility Test Checklist

Use this checklist to test which Android capability (if any) triggers a security warning or block in your banking/UPI app when **Rely** is installed.

## Test Steps

| Step | Rely Capabilities Enabled | Banking App Opens Normally? | Notes / Error Message Observed |
| --- | --- | --- | --- |
| **1. Fresh install** | Nothing enabled (no Usage Access, no Overlay, no Device Admin, no Accessibility) | [ ] Pass  [ ] Fail | |
| **2. Usage Access only** | Enable **Usage Access** (`PACKAGE_USAGE_STATS`) for Rely. App limits, Focus, schedules, Insights, streaks, and Blocker all work here. | [ ] Pass  [ ] Fail | |
| **3. Add Overlay** | Keep Usage Access on; enable **Display over other apps** (`SYSTEM_ALERT_WINDOW`) for floating Focus/counter chips. | [ ] Pass  [ ] Fail | |
| **4. Add Device Admin** | Keep Usage + Overlay on; enable **Focus lock (Device Admin)** in Focus settings. | [ ] Pass  [ ] Fail | |
| **5. Add Accessibility** | Enable **Rely Shorts & Reels Counter** in Android Accessibility settings. | [ ] Pass  [ ] Fail | |

## Quick Recovery
- If Step 5 (or Step 3) causes your banking app to refuse to open:
  1. Open Rely → **Compat** (or **Limits → Banking compatibility & permissions**).
  2. Turn on **Banking mode** (disables Accessibility via `disableSelf()` and removes all floating overlays immediately).
  3. Core app limits, Focus sessions, schedules, streaks, and Usage insights continue working via **Usage Access** alone.
