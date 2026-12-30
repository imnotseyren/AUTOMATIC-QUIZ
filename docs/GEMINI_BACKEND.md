# Gemini backend architecture

Android performs screen capture and on-device OCR. It sends only extracted question text and choices to the Worker endpoint. The Worker calls the Gemini Developer API using a server-side secret and returns a compact structured answer.

## Endpoints

- `GET /health`
- `POST /solve`

## Required secret

- `GEMINI_API_KEY` — configured using Wrangler secret storage; never a GitHub file, Gradle constant, or Android resource.

## Deployment boundary

Repository code can be prepared and reviewed here, but the Worker cannot be deployed until an account owner authorizes Cloudflare and configures the Gemini key. Do not claim live AI is enabled until `/health` reports `configured: true` and a real practice-question request succeeds.

## Model

The Worker currently targets `gemini-3.8-flash` through the Gemini Developer API `generateContent` REST endpoint. Keep the model identifier in the Worker source so it can be changed centrally if availability or free-tier eligibility changes.
