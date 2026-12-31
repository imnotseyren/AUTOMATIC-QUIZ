# Changelog

## [Unreleased]

### Fixed
- Guard the entire MediaProjection foreground-service startup path so Android permission/type exceptions are reported in the overlay instead of crashing the service without a diagnostic.
- Include the exception class and a shortened error message in the on-screen status to make physical-device troubleshooting possible.

### Fixed
- Added a timeout and cleanup path when Android does not deliver a captured frame or the user stops projection.
- Added unit tests for standard choices, wrapped option lines, parenthesized labels, and question line breaks.
- Hide the floating panel only during the actual screenshot, then restore it while OCR and AI processing continue.
- Improved OCR parsing to join wrapped answer-choice lines and recognize parenthesized choice labels.
- Fixed Chrome foreground tracking so the overlay can hide after Chrome moves to the background.
- Updated setup and backend screens to describe the implemented capture/OCR flow accurately.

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
