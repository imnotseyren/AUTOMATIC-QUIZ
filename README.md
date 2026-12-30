# AUTOMATIC-QUIZ

An Android practice-question assistant built around a focused 10-question study session.

## Current implementation scope

- Single Android app (Kotlin + Jetpack Compose).
- A/B/C/D and NEXT controls are movable within the app's practice workspace.
- A fixed 1–10 session tracker stops at question 10.
- Practice questions are rendered inside the app and analyzed locally with on-device OCR (ML Kit) from the app's own practice screen.
- A compact answer/explanation panel is designed for fast feedback; uncertain OCR must be reported as unclear rather than guessed.
- Learners select answers themselves. NEXT is a manual action.
- No cross-app screen surveillance, automatic answer tapping, or automatic submission on live school assessments.

## Project status

Initial repository setup. Source files, build configuration, and verification notes are being added in the first implementation commit.

## Requirements

- Android Studio with Android SDK 35
- JDK 17
- Android device or emulator running Android 8.0 (API 26) or newer

## Build

Open this repository in Android Studio and run the `app` configuration. Or use:

```bash
./gradlew assembleDebug
```

A successful build produces `app/build/outputs/apk/debug/app-debug.apk`.

## Privacy

Question recognition is intended to run on practice content displayed inside this app. No account credentials or quiz data should be collected. Any future network AI provider must be opt-in and documented before use.
