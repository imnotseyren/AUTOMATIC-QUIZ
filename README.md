# AUTOMATIC-QUIZ

An Android utility for personal book and practice questions.

## Implemented source

- Kotlin + Jetpack Compose Android app.
- User-started Chrome-only floating overlay with START/STOP and A/B/C/D/NEXT controls.
- Android MediaProjection consent activity and one-shot screen capture foreground service.
- On-device ML Kit text recognition (OCR).
- Extraction of question text and A–D answer options, including continuation lines for wrapped choices.
- Capture timeout and cleanup when Android stops or fails to deliver a frame.
- The floating panel hides only while the screenshot is taken, then returns while OCR and the backend request continue.
- Gemini backend HTTP client and backend URL health-check settings screen.
- Cloudflare Worker source using a server-side Gemini API secret.
- Worker rejects browser-origin calls unless explicitly allowlisted, uses the Gemini API-key header, and bounds its best-effort per-isolate request throttle.
- The overlay retains its active state and latest result while Android's consent activity temporarily changes the foreground app.

## Intended flow

1. Open Chrome and display a personal practice question with its choices.
2. Tap START on the floating panel.
3. Approve Android's system screen-capture prompt.
4. The app captures one screen frame and runs OCR on-device.
5. If it recognizes at least two A–D choices and a backend URL is configured, it sends only extracted text and choices to the Worker.
6. Gemini returns a suggested answer, short explanation, and confidence level for the user to review in the floating panel.

## Gemini backend deployment

The Worker source is in `backend/`. See [backend setup](backend/README.md) and [architecture notes](docs/GEMINI_BACKEND.md).

An account owner must deploy the Worker and configure its `GEMINI_API_KEY` secret. The Android app only stores the HTTPS Worker URL; it must never contain the Gemini API key. Free-tier availability and quotas can change.

## Current limitations

- OCR parsing supports standard A–D labels and wrapped option lines, with unit tests for common layouts. Unusual layouts, images, tables, handwritten text, or low-resolution text may still fail.
- Screen capture is one-shot per START action; Android requires user consent for each capture session.
- The backend must be deployed and configured before live Gemini answers work.
- GitHub Actions builds the debug APK and runs Android unit tests; a separate job runs the Cloudflare Worker API tests. Passing CI does not replace physical-device testing.
- The app displays a suggested answer; it does not tap Chrome controls or submit responses.
- The app is intended for personal book and practice learning, not graded assessments.

## Privacy and security

- Screen images are processed locally and are not uploaded.
- Only recognized question text and answer choices are sent to the configured backend.
- Never put a Gemini API key in Android source, Gradle configuration, the APK, or GitHub.
- Do not capture or send personal or sensitive information.
- AI answers may be wrong; review the explanation and source material.

## Build

Requirements: Android SDK 35 and JDK 17.

```bash
gradle assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Android permissions

- Display over other apps: floating panel.
- Usage access: detect whether Chrome is in the foreground.
- MediaProjection: user-approved one-shot screen capture.
- Internet: connect to the configured backend.
- Foreground service: keep capture active while processing.
