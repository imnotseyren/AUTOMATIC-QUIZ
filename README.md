# AUTOMATIC-QUIZ

An Android utility for working through personal book and practice questions.

## Current implementation

- Kotlin + Jetpack Compose Android app.
- User-started foreground service for a floating panel over Google Chrome only.
- The service checks the foreground app and removes the panel when Chrome is not active.
- The panel has a draggable handle, START/STOP, A/B/C/D, and NEXT controls.
- Setup screen guides the user through Android's overlay and usage-access permissions.
- A persistent notification is shown while the overlay service runs.

## Current limitations

This is an early overlay milestone, not the completed automatic assistant.

- The floating controls currently change the panel's local UI state; they do not tap Chrome page controls.
- MediaProjection screen capture is not yet connected.
- ML Kit OCR is not yet connected to Chrome screen content.
- Online Gemini question solving is not yet connected.
- Automatic answer selection and automatic NEXT behavior are not implemented.
- No question text or screenshots are uploaded in this build.

## Online AI security

The planned online AI integration uses a backend proxy. Do not put a Gemini API key in the Android app, APK, or GitHub repository. Google warns that client-side mobile apps can expose API keys and recommends keeping credentials on a trusted backend. A backend must be configured before online solving can work.

## Build requirements

- Android Studio with Android SDK 35
- JDK 17
- Android 8.0 (API 26) or newer

Build with:

```bash
gradle assembleDebug
```

A successful build produces `app/build/outputs/apk/debug/app-debug.apk`.

## Permissions

The app requires:
- Display over other apps, to show the floating controls.
- Usage access, to detect whether Chrome is the foreground app.

The user starts and stops the service from the app. A persistent notification indicates when it is running.
