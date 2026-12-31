const MODEL = "gemini-3.8-flash";
const MAX_QUESTION_LENGTH = 6000;
const WINDOW_MS = 60_000;
const MAX_REQUESTS_PER_WINDOW = 12;
const requestWindows = new Map();

function json(data, status = 200, origin = "*") {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "access-control-allow-origin": origin,
      "access-control-allow-methods": "GET, POST, OPTIONS",
      "access-control-allow-headers": "content-type",
      "vary": "Origin"
    }
  });
}

function allowedOrigin(request, env) {
  const origin = request.headers.get("Origin");
  const configured = (env.ALLOWED_ORIGINS || "").split(",").map(v => v.trim()).filter(Boolean);
  if (!origin) return "*"; // Native Android requests generally have no Origin header.
  // This app is a native client. Require an explicit allowlist before enabling browser callers.
  if (configured.length === 0) return null;
  return configured.includes(origin) ? origin : null;
}

function withinBasicRateLimit(request) {
  const key = request.headers.get("CF-Connecting-IP") || "unknown";
  const now = Date.now();
  // Remove expired entries so a long-lived isolate cannot accumulate old client IPs forever.
  for (const [ip, window] of requestWindows) {
    if (now - window.start >= WINDOW_MS) requestWindows.delete(ip);
  }
  // Bound memory use if many distinct clients hit the same isolate in one window.
  if (!requestWindows.has(key) && requestWindows.size >= 2048) return false;
  const entry = requestWindows.get(key);
  if (!entry || now - entry.start >= WINDOW_MS) {
    requestWindows.set(key, { start: now, count: 1 });
    return true;
  }
  entry.count += 1;
  return entry.count <= MAX_REQUESTS_PER_WINDOW;
}

function extractText(payload) {
  return (payload?.candidates?.[0]?.content?.parts || [])
    .map(part => part.text || "")
    .join("")
    .trim();
}

export default {
  async fetch(request, env) {
    const origin = allowedOrigin(request, env);
    if (origin === null) return json({ error: "Origin not allowed." }, 403, "null");

    if (request.method === "OPTIONS") return new Response(null, {
      status: 204,
      headers: {
        "access-control-allow-origin": origin,
        "access-control-allow-methods": "GET, POST, OPTIONS",
        "access-control-allow-headers": "content-type",
        "access-control-max-age": "86400",
        "vary": "Origin"
      }
    });

    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "automatic-quiz-api", configured: Boolean(env.GEMINI_API_KEY) }, 200, origin);
    }
    if (request.method !== "POST" || url.pathname !== "/solve") {
      return json({ error: "Not found." }, 404, origin);
    }
    if (!withinBasicRateLimit(request)) {
      return json({ error: "Rate limit reached. Wait a minute and try again." }, 429, origin);
    }
    if (!env.GEMINI_API_KEY) return json({ error: "The backend administrator has not configured the Gemini API key." }, 503, origin);

    let body;
    try {
      const raw = await request.text();
      if (raw.length > 12_000) return json({ error: "Request is too large." }, 413, origin);
      body = JSON.parse(raw);
    } catch {
      return json({ error: "A valid JSON request is required." }, 400, origin);
    }

    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return json({ error: "The request body must be a JSON object." }, 400, origin);
    }
    const question = typeof body.question === "string" ? body.question.trim() : "";
    const choices = body.choices && typeof body.choices === "object" && !Array.isArray(body.choices)
      ? body.choices
      : {};
    if (!question || question.length > MAX_QUESTION_LENGTH) {
      return json({ error: "Question text must contain 1–6000 characters." }, 400, origin);
    }
    const normalizedChoices = {};
    for (const letter of ["A", "B", "C", "D"]) {
      const value = choices[letter];
      if (typeof value === "string" && value.trim()) normalizedChoices[letter] = value.trim().slice(0, 1000);
    }
    if (Object.keys(normalizedChoices).length < 2) {
      return json({ error: "At least two answer choices are required." }, 400, origin);
    }

    const prompt = [
      "You are helping a learner understand a question from a personal book or practice exercise.",
      "Solve it carefully. Do not guess when the text is incomplete or ambiguous.",
      "Return ONLY valid JSON with exactly these fields: answer, explanation, confidence.",
      'answer must be one of "A", "B", "C", "D", or "UNCERTAIN".',
      "explanation must be a concise educational explanation.",
      'confidence must be one of "high", "medium", or "low".',
      "If no option can be justified, use UNCERTAIN and explain what is missing.",
      "",
      "QUESTION:",
      question,
      "",
      "CHOICES:",
      ...Object.entries(normalizedChoices).map(([letter, value]) => letter + ") " + value)
    ].join("\n");

    try {
      const upstream = await fetch(
        "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent",
        {
          method: "POST",
          headers: {
            "content-type": "application/json",
            "x-goog-api-key": env.GEMINI_API_KEY
          },
          body: JSON.stringify({
            contents: [{ role: "user", parts: [{ text: prompt }] }],
            generationConfig: {
              maxOutputTokens: 512,
              responseMimeType: "application/json"
            }
          })
        }
      );

      if (!upstream.ok) {
        // Do not return upstream bodies because they may contain account or request details.
        const status = upstream.status === 429 ? 429 :
          (upstream.status === 500 || upstream.status === 503 ? 503 : 502);
        const message = status === 429
          ? "Gemini quota or request rate limit reached. Try again later."
          : status === 503
            ? "Gemini is temporarily busy. Try again later."
            : "Gemini rejected the request. Check model availability and backend configuration.";
        return json({ error: message }, status, origin);
      }

      const payload = await upstream.json();
      const text = extractText(payload);
      let result;
      try { result = JSON.parse(text); } catch {
        return json({ error: "Gemini returned an unreadable answer. Please retry with clearer text." }, 502, origin);
      }
      const answer = ["A", "B", "C", "D", "UNCERTAIN"].includes(result.answer) ? result.answer : "UNCERTAIN";
      const confidence = ["high", "medium", "low"].includes(result.confidence) ? result.confidence : "low";
      const explanation = typeof result.explanation === "string" ? result.explanation.slice(0, 1600) : "No explanation was returned.";
      return json({ answer, explanation, confidence, model: MODEL }, 200, origin);
    } catch {
      return json({ error: "The AI service is temporarily unavailable. Check your connection and retry." }, 502, origin);
    }
  }
};
