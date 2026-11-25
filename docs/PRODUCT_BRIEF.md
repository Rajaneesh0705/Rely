# PaperFlight — Product Brief

## 1. Vision & Identity
**PaperFlight** is an original focus and screen-habit companion for Android and iPhone. Built around a tactile **paper-first** visual identity with subtle **paper-rocket** motifs, PaperFlight treats attention as something calm, intentional, and human—like a folded sheet of stationery rather than a harsh surveillance dashboard.

All features are available to every user from day one: **no paywalls, no subscriptions, no "Pro" gates, and no dark patterns.**

## 2. Target Platforms
- **Android (Priority Platform):** Deeper app-blocking, usage analytics, category reporting, and unlock-count estimation using Android system APIs with explicit, user-controlled permissions.
- **iPhone / iOS (Companion Native App):** Uses Apple's Screen Time frameworks (`FamilyControls`, `ManagedSettings`, `DeviceActivity`) where Apple's entitlements and sandbox rules permit, with honest fallbacks where iOS restricts access.

## 3. Core Feature Scope (5-Part Roadmap)
1. **Focus Sessions & Streaks**
   - Modes: **Timer**, **Stopwatch**, and **Pomodoro**.
   - User-selected breaks and break counts.
   - **Emergency override** (transparent, deliberate friction—never locks the user out of their own device or settings).
   - Focus streaks and session history.
2. **Focus Schedules**
   - **Four starter schedules** out of the box (e.g., *Morning Deep Work*, *Study Block*, *Evening Wind-Down*, *Weekend Reset*) plus **user-created schedules**.
3. **App Limits & Short-Form Feed Guardrails**
   - Configurable app limits up to **4 hours** per day.
   - **YouTube Shorts** and **Instagram Reels** included by default in the short-form guardrail set.
   - Option to **allow learning use of YouTube** where the platform can distinguish it (with honest documentation of heuristic/platform limits).
   - **Combined Shorts/Reels counter** with a locally bundled **Telugu meme-style text message every 50 reels** and a **blocking threshold at 350** where the platform can support it.
   - **Local-only content:** 10–20 original Telugu text meme-style messages will be bundled locally in a later part (`shared/` / app assets)—no external meme API or network dependency.
4. **Social Accountability & Daily Reports**
   - Multiple **friend groups** with **per-group data privacy** controls.
   - Friend comparisons and **daily competition summaries**.
   - Daily habit reports including **peak viewing times** and **longest viewing session**.
5. **Whole-Phone Usage, Categories, Widgets & Themes**
   - Whole-phone app usage reports, app categories, weekly comparisons, and phone unlock counts where supported reliably.
   - Home screen **widgets** for core features (active focus session, daily summary, quick launch).
   - **Light**, **Dark**, and **System** (default) theme modes.

## 4. Visual & Interaction Direction
- **Paper-First Aesthetic:** Warm archival paper surfaces, crisp ink typography, subtle hairline borders (like ruled/folded paper), and restrained elevation instead of heavy drop shadows or generic gradients.
- **Paper-Rocket Details:** Lightweight geometric paper-rocket accents for focus launches, milestones, and empty states.
- **Accessibility & Clarity:** High-contrast ink-on-paper ratios in both Light and Dark modes, clear permission explanations, and zero deceptive UI.
