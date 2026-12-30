# AUTOMATIC-QUIZ

An Android utility for working through personal book and practice questions.

## Current implementation

- Kotlin + Jetpack Compose Android app.
- User-started foreground service for a floating panel over Google Chrome only.
- Draggable panel with START/STOP, A/B/C/D, and NEXT controls.
- Setup screen for Android overlay and usage-access permissions.
- Gemini backend settings screen with HTTPS URL storage and a health check.
- Android HTTP client for the backend's structured practice-question API.
- Cloudflare Worker backend source with `GET /health` and `POST /solve`.

## Gemini backend

The backend source is in `backend/`. It calls the Gemini Developer API using the secret `GEMINI_API_KEY`, configured on the Worker—not in the APK or GitHub.

See [backend setup](backend/README.md) and [architecture notes](docs/GEMINI_BACKEND.md). The backend must be deployed by an account owner before the Android health check can succeed. Free-tier quotas and eligibility can change.

## Current limitations

This is not yet the completed automatic assistant.

- MediaProjection screen capture is not connected.
- ML Kit OCR is not connected to Chrome screen content.
- The overlay does not yet send OCR results to the backend.
- End-to-end AI solving from the floating overlay is not connected.
- The A/B/C/D/NEXT controls do not interact with Chrome page elements.
- No screenshot or question content is captured or uploaded by the current app build.

## Privacy and security

- Never put a Gemini API key in Android source, Gradle configuration, the APK, or GitHub.
- The Worker reads the key from its private `GEMINI_API_KEY` secret.
- Planned flow: screen capture and OCR on-device; only extracted question text and choices are sent to Gemini.
- Do not send personal or sensitive information.
- AI responses can be wrong; review explanations and answers.
- Intended for personal book and practice learning.

## Build

Requirements: Android SDK 35 and JDK 17.

```bash
gradle assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Android permissions

- Display over other apps: floating panel.
- Usage access: detect whether Chrome is in the foreground.
- Internet: connect to the configured backend.
