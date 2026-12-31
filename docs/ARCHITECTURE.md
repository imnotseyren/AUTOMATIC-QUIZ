# Architecture

## App flow

1. The learner opens Google Chrome and displays a personal book or practice question.
2. The learner taps START on the floating practice panel.
3. Android displays its system MediaProjection consent prompt. The learner must approve each capture session.
4. A foreground service captures one frame and immediately ends the projection session.
5. ML Kit performs OCR locally on the device.
6. The parser extracts the question and A-D options. If at least two options are not found, the app reports the issue instead of guessing.
7. If a backend URL is configured, only the extracted text and options are sent to the Cloudflare Worker.
8. The Worker calls Gemini using its server-side secret and returns a suggested answer, explanation, and confidence.
9. The floating panel displays the result for the learner to review. NEXT starts a new, separately consented capture.

## Capture and lifecycle

- Screen capture is user-initiated and uses Android's system consent UI.
- Each MediaProjection session creates one virtual display and captures one frame only.
- The floating panel is hidden for the screenshot to avoid reading its own controls, then restored.
- The panel's active state and last result are retained when Android's consent activity temporarily moves Chrome out of the foreground.
- Capture, OCR, and backend failures are reported in the panel where possible.
- Android may stop capture at any time; the app cleans up the projection, virtual display, image reader, and worker thread.

## Privacy and safety limits

- Screenshots are processed on-device and are not uploaded.
- Only OCR question text and answer choices are sent to the configured backend.
- The Gemini API key remains in the Cloudflare Worker secret and is never embedded in the APK.
- The app suggests an answer and explanation; it does not tap page controls or submit answers.
- Use this only with personal book/practice material or other content the learner is authorized to use. Do not capture personal or sensitive information.
- AI output can be wrong; review the explanation and source material.

## Backend

- Android communicates over HTTPS with the configured Cloudflare Worker.
- Native Android requests do not send a browser Origin header.
- Browser-origin requests are denied unless explicitly listed in the Worker's ALLOWED_ORIGINS variable.
- The Worker has a best-effort per-isolate request throttle. It is not an account-wide quota or a substitute for provider-side limits.
- Gemini free-tier availability and quotas can change.
