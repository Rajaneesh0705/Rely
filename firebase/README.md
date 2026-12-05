# Rely Firebase Backend Setup

This directory contains the Cloud Firestore security rules and Firebase setup notes for cross-phone friend groups in Rely. Group and invite operations use Firebase Anonymous Authentication and direct Firestore access; this setup does not use Cloud Functions.

> **Important Identity Limitation:** Rely uses **Firebase Anonymous Authentication** so users do not need an email address to join a group. Per Firebase's documentation, an anonymous `uid` is tied to the current app installation—it does **not** follow a user to another phone and is lost if the app is uninstalled or app data is cleared.

---

## Included Files
- `firestore.rules` — Rules for authenticated group membership, invite documents, and consented daily summaries. Raw app-by-app usage data is not shared.
- `firebase.json` — Configures Firestore rules only.

---

## Setup Steps (Required to Enable Live Cross-Phone Invites)
1. **Create a Firebase Project** in the [Firebase Console](https://console.firebase.google.com/).
2. **Enable Anonymous Sign-In:**
   - Go to **Authentication -> Sign-in method -> Anonymous -> Enable**.
3. **Create Cloud Firestore:**
   - Go to **Firestore Database -> Create database** (production mode).
4. **Deploy Firestore Security Rules** (requires Firebase CLI):
   ```bash
   cd firebase
   firebase login
   firebase use <your-firebase-project-id>
   firebase deploy --only firestore:rules
   ```
5. **Register the Android App (`com.paperflight.app`):**
   - In Firebase Console, add an Android app with package name `com.paperflight.app`.
   - Download `google-services.json` and place it at `android/app/google-services.json` (git-ignored; never commit service account keys or admin credentials).
6. **Rebuild Android:**
   - `android/app/build.gradle.kts` automatically applies `com.google.gms.google-services` when `android/app/google-services.json` is present.
