# Changelog

## [Unreleased]

## [0.4.2] - 2026-12-31

### Fixed
- Prevent recycling the full-frame bitmap before ML Kit can read it when Android supplies an image with no row padding.
- Synchronize first-frame receipt with the capture timeout so a frame arriving during bitmap conversion is not incorrectly reported as a timeout.


## [0.4.1] - 2026-12-31

### Fixed
- Guard the complete MediaProjection foreground-service startup path, including notification channel creation and `startForeground`, so Android permission/type failures are reported instead of escaping as an unhandled service exception.
- Preserve the floating panel's active state, controls, and last result while Android's screen-capture consent activity temporarily moves Chrome out of the foreground.
- Handle ML Kit recognizer initialization and synchronous processing errors with a visible status message and cleanup.
- Guard floating-service startup, usage-access checks, and screen-capture consent launch failures so permission/service errors produce user-visible feedback rather than an unhandled exception.
- Keep the capture operation busy until OCR and Gemini processing finish, preventing rapid taps from starting overlapping capture sessions.
- Preserve cancellation/error messages when Android restores the floating panel after a permission prompt.
- Keep capture requests busy through OCR and Gemini processing, preventing rapid taps from starting overlapping MediaProjection sessions.
- Keep the last status synchronized when the floating panel is recreated.
- Validate the answer label, confidence value, and explanation returned by the backend before displaying a suggested answer.
- Send the Gemini API key in the `x-goog-api-key` request header rather than in the request URL.
- Reject browser-origin Worker requests unless the origin is explicitly allowlisted; native Android requests remain supported.
- Reject JSON null, arrays, and primitive request bodies with a controlled 400 response instead of allowing malformed input to throw.
- Expire old in-memory rate-limit entries and bound the map size to reduce memory growth in long-lived Worker isolates.
- Return distinct, generic responses for quota/rate-limit, temporary provider, and other upstream errors without exposing provider response bodies.

### Tests
- Added Node.js tests for Worker health, CORS, preflight, unknown routes, malformed/oversized/non-object input, validation, missing secrets, successful Gemini forwarding, secret-header handling, provider errors, malformed model output, and request throttling.
- Expanded OCR parser tests for lowercase labels, colon/dash separators, false-positive labels, duplicate labels, and input-length limits.
- Added a separate GitHub Actions job to run Worker tests alongside Android unit tests and APK assembly.

### Documentation
- Corrected the architecture document to describe the current user-consented cross-app capture and on-device OCR flow.
- Updated build/test documentation to separate automated checks from physical-device verification.

## [0.4.0] - 2026-12-30

### Added
- Explicit Android screen-capture consent flow using MediaProjection.
- One-shot screen capture service with a foreground notification.
- On-device ML Kit OCR of the captured screen.
- OCR extraction of the question and A–D options, followed by a Gemini backend request when configured.
- Suggested answer and explanation returned to the floating panel for the user to review.
- START now opens Android's screen-capture permission prompt; STOP pauses the assistant.

### Safety and limitations
- Capture is user-initiated and requires Android's system consent prompt.
- Screenshots are processed on-device; only extracted text and options are sent to the configured backend.
- The app does not tap Chrome answer controls or submit answers.
- OCR may fail on split/wrapped answer options or unusual page layouts; review all results.
- Full physical-device testing is still required; CI build verification is tracked in the repository Actions history.


All notable project changes are documented here.

## [0.3.0] - 2026-12-30

### Added
- Cloudflare Worker backend source for Gemini-powered personal practice questions.
- `GET /health` and `POST /solve` API endpoints.
- Server-side Gemini API key configuration through Worker secrets.
- Request validation, bounded payloads, structured answer responses, and a basic per-isolate throttle.
- Android backend URL settings screen with HTTPS health check.
- Android HTTP client for health checks and structured practice-question requests.
- Backend deployment, architecture, and privacy documentation.

### Not yet implemented
- MediaProjection screen capture.
- Chrome screen OCR and OCR-to-backend handoff.
- End-to-end question solving from the floating overlay.
- Automated UI answer selection.

### Notes
- No API key is stored in the Android app or repository.
- Backend deployment and secret configuration require an account owner.
- Only extracted text and choices are intended to be sent to Gemini; screenshots remain on-device.
- Intended for personal book and practice questions.

## [0.2.0] - 2026-12-30

### Added
- User-started Android foreground service for a Chrome-only floating overlay.
- Movable overlay panel with a side START/STOP control and A/B/C/D/NEXT buttons.
- Overlay appears only while Google Chrome is detected in the foreground.
- Setup screen for the required Android overlay and usage-access permissions.
- Persistent notification and an explicit stop control for the overlay service.

### Not yet implemented
- MediaProjection screen capture.
- OCR of Chrome content and online AI question solving.
- Secure Gemini backend configuration.
- Automatic answer selection or tapping in Chrome.

### Notes
- The current floating buttons are UI controls only; they do not tap Chrome page elements.
- No screen content is captured or uploaded in this version.
- The app is intended for personal book and practice questions.
