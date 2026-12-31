# Build and test checklist

## Automated environment
- JDK 17
- Android SDK Platform 35 and Build Tools 35.0.0
- Gradle 8.9
- Node.js 22 for Worker tests

## Automated checks
GitHub Actions runs:

```bash
gradle testDebugUnitTest assembleDebug
```

and, from the `backend/` directory:

```bash
npm test
```

The Android job uploads `app/build/outputs/apk/debug/app-debug.apk` as the `automatic-quiz-debug-apk` workflow artifact.

## Physical-device verification
- [ ] App launches and setup screen renders.
- [ ] Overlay and usage-access permission granted and denied paths both show understandable feedback.
- [ ] Overlay starts, appears only while Chrome is foreground, and can be stopped.
- [ ] START opens Android's system screen-capture consent prompt.
- [ ] Denying consent restores the overlay and shows a cancellation message.
- [ ] Approving consent starts the media-projection foreground service without terminating the app.
- [ ] The panel hides for the captured frame and returns with its active state intact.
- [ ] Capture timeout, projection stopped, no readable text, OCR failure, and backend failure each show a useful message.
- [ ] Full-width images and row-padded images both remain valid through bitmap conversion and ML Kit processing.
- [ ] A frame arriving at the timeout boundary is processed once and does not produce a duplicate timeout result.
- [ ] OCR extracts standard A-D choices and wrapped option lines from supported practice material.
- [ ] Only extracted text and choices are sent to the Worker; no bitmap or screenshot is sent.
- [ ] Worker returns a valid answer, explanation, and confidence for a real practice question.
- [ ] Quota exhaustion, transient provider failure, malformed response, offline network, and invalid backend URL are handled.
- [ ] NEXT starts a new user-consented capture; STOP stops the capture flow.
- [ ] Repeated START/NEXT, rapid taps, rotating the device, backgrounding Chrome, and closing the app do not leave stale overlays or services.
- [ ] Android 8 through current supported Android versions are checked where devices/emulators are available.

## Verification status
Automated checks are run by GitHub Actions. Device-specific items require a physical Android device or emulator and must not be marked complete based only on a successful build.
