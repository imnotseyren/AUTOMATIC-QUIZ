# AUTOMATIC-QUIZ API

A small Cloudflare Worker that forwards extracted **practice-question text** to Gemini. It never receives screenshots; OCR happens on the Android device.

## Free-tier setup

An adult account owner should create/configure the Google AI Studio API key and Cloudflare account. Check current free-tier availability and quotas before use; free quotas can change and may be unavailable in some regions.

1. Install Node.js and Wrangler on a computer.
2. From this folder, run `npm create cloudflare@latest` only if you want a fresh Worker scaffold; this repository already contains the Worker source and `wrangler.toml`.
3. Authenticate Wrangler: `npx wrangler login`.
4. Set the secret without placing it in source control: `npx wrangler secret put GEMINI_API_KEY`.
5. Deploy: `npx wrangler deploy`.
6. Test the returned Worker URL with `GET /health`. It should report `configured: true`.

Cloudflare's free plan and Google AI Studio free quota are subject to their current terms, limits, and availability. Deployment is not performed by this repository commit; the account owner must authorize it.

## Tests

Run the Worker unit tests with Node.js 22 or newer:

```bash
npm test
```

The tests mock the Gemini upstream request; they do not consume API quota or require the deployed Worker secret.

## API

`GET /health` returns service status and whether the key is configured (never the key itself).

`POST /solve` accepts JSON:

```json
{
  "question": "Which process do plants use to make food?",
  "choices": {
    "A": "Respiration",
    "B": "Photosynthesis",
    "C": "Digestion",
    "D": "Fermentation"
  }
}
```

Returns `answer` (A-D or UNCERTAIN), `explanation`, and `confidence`.

## Security and privacy

- The Gemini API key is read only from the Worker secret `GEMINI_API_KEY`; never commit it or put it in the APK.
- Requests are size-limited and have a best-effort per-isolate IP throttle with bounded in-memory state. This throttle is not account-wide and is not a substitute for Cloudflare's account-level abuse controls.
- Browser-origin requests are rejected unless the origin is explicitly added to `ALLOWED_ORIGINS`; native Android requests without an Origin header are supported.
- The Gemini API key is sent in the `x-goog-api-key` header, not in the request URL.
- Only OCR text and answer choices are sent to Gemini, not screen images.
- Do not send personal, private, or sensitive information.
- Use this tool for personal book/practice learning. Review answers rather than treating AI output as guaranteed correct.
- The Worker does not save question content intentionally. Google processing and retention are governed by Google's current API terms and settings.
