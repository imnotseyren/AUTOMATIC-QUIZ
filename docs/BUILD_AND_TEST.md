# Build and test checklist

## Environment
- Android Studio
- JDK 17
- Android SDK Platform 35
- Android device or emulator, API 26+

## Build
```bash
./gradlew assembleDebug
```

If the Gradle wrapper is not present, open the project in Android Studio and let it create/sync the wrapper, or run `gradle wrapper` with a compatible Gradle installation.

## Manual verification
- [ ] App launches on API 26+.
- [ ] All 10 practice questions display.
- [ ] A/B/C/D controls select the corresponding answer.
- [ ] The control strip can be dragged within the app.
- [ ] Check answer displays correct/incorrect feedback and explanation.
- [ ] NEXT is disabled until the answer is checked.
- [ ] NEXT advances one question at a time.
- [ ] Question 10 ends the session and no question 11 appears.
- [ ] Restart begins a new session at question 1.
- [ ] OCR recognizes visible text from this app's own practice screen.
- [ ] OCR failure is shown clearly and never becomes a guessed answer.

## Verification status
Not yet built or run in this environment. A successful source commit is not evidence of a successful APK build or device test.
