# Changelog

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
