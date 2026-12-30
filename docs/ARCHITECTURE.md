# Architecture

## App flow

1. The learner opens the built-in practice workspace.
2. A practice question and four choices are rendered by the app.
3. The learner can select an option using the question card or movable A/B/C/D control strip.
4. The learner presses **Check answer** to receive the correct answer and explanation.
5. The learner presses **NEXT** to move forward manually.
6. The session ends after question 10. Restart is explicit.

## OCR

ML Kit Text Recognition runs on-device against a bitmap drawn from this app's own visible root view. The current implementation displays recognized text for inspection. It does not capture another app, monitor the device, or infer answers from an external assessment.

## Deliberate safety and privacy limits

- No Accessibility Service for tapping other apps.
- No MediaProjection or cross-app screen capture.
- No automatic selection or submission in external quiz apps.
- No network transmission of question images.
- Unclear OCR must remain visibly unclear; do not fabricate a question or answer.

## Planned safe extensions

- Import a teacher-approved practice set as text.
- Add editable practice question collections.
- Improve OCR text parsing for practice material displayed within the app.
- Add session score and review history stored locally.
- Add an optional, clearly disclosed AI explanation provider for practice questions only.
