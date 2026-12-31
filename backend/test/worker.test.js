import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

const env = { GEMINI_API_KEY: "unit-test-key", ALLOWED_ORIGINS: "" };

function request(path, { method = "GET", body, headers = {}, ip = "192.0.2.1" } = {}) {
  const requestHeaders = new Headers(headers);
  requestHeaders.set("CF-Connecting-IP", ip);
  return new Request("https://worker.example" + path, {
    method,
    headers: requestHeaders,
    body
  });
}

test("health reports service and key configuration without revealing the key", async () => {
  const response = await worker.fetch(request("/health"), env);
  const data = await response.json();
  assert.equal(response.status, 200);
  assert.equal(data.ok, true);
  assert.equal(data.configured, true);
  assert.equal(JSON.stringify(data).includes("unit-test-key"), false);
});

test("health reports an unconfigured secret safely", async () => {
  const response = await worker.fetch(request("/health"), {});
  const data = await response.json();
  assert.equal(response.status, 200);
  assert.equal(data.configured, false);
});

test("unknown routes return 404", async () => {
  const response = await worker.fetch(request("/missing"), env);
  assert.equal(response.status, 404);
});

test("native requests without Origin are accepted", async () => {
  const response = await worker.fetch(request("/health"), env);
  assert.equal(response.headers.get("access-control-allow-origin"), "*");
});

test("browser origins are denied unless explicitly allowlisted", async () => {
  const denied = await worker.fetch(
    request("/health", { headers: { Origin: "https://untrusted.example" } }),
    env
  );
  assert.equal(denied.status, 403);

  const allowed = await worker.fetch(
    request("/health", { headers: { Origin: "https://trusted.example" } }),
    { ...env, ALLOWED_ORIGINS: "https://trusted.example" }
  );
  assert.equal(allowed.status, 200);
  assert.equal(allowed.headers.get("access-control-allow-origin"), "https://trusted.example");
});

test("OPTIONS preflight is handled for native requests", async () => {
  const response = await worker.fetch(request("/solve", { method: "OPTIONS" }), env);
  assert.equal(response.status, 204);
});

test("malformed JSON is rejected", async () => {
  const response = await worker.fetch(
    request("/solve", { method: "POST", body: "{not-json", headers: { "content-type": "application/json" } }),
    env
  );
  assert.equal(response.status, 400);
});

test("empty question is rejected", async () => {
  const response = await worker.fetch(
    request("/solve", {
      method: "POST",
      body: JSON.stringify({ question: " ", choices: { A: "One", B: "Two" } })
    }),
    env
  );
  assert.equal(response.status, 400);
});

test("fewer than two choices are rejected", async () => {
  const response = await worker.fetch(
    request("/solve", {
      method: "POST",
      body: JSON.stringify({ question: "Pick one", choices: { A: "Only one" } })
    }),
    env
  );
  assert.equal(response.status, 400);
});

test("oversized request bodies are rejected", async () => {
  const response = await worker.fetch(
    request("/solve", { method: "POST", body: "x".repeat(12001) }),
    env
  );
  assert.equal(response.status, 413);
});

test("missing Gemini secret is reported without making an upstream request", async () => {
  const response = await worker.fetch(
    request("/solve", {
      method: "POST",
      body: JSON.stringify({ question: "Question", choices: { A: "One", B: "Two" } })
    }),
    {}
  );
  assert.equal(response.status, 503);
});

test("valid solve forwards the secret in a header and parses structured output", async () => {
  const originalFetch = globalThis.fetch;
  let capturedUrl = "";
  let capturedInit;
  globalThis.fetch = async (url, init) => {
    capturedUrl = String(url);
    capturedInit = init;
    return new Response(JSON.stringify({
      candidates: [{
        content: {
          parts: [{
            text: JSON.stringify({
              answer: "B",
              explanation: "Photosynthesis converts light energy into chemical energy.",
              confidence: "high"
            })
          }]
        }
      }]
    }), { status: 200, headers: { "content-type": "application/json" } });
  };

  try {
    const response = await worker.fetch(
      request("/solve", {
        method: "POST",
        ip: "192.0.2.10",
        body: JSON.stringify({
          question: "How do plants make food?",
          choices: { A: "Respiration", B: "Photosynthesis" }
        })
      }),
      env
    );
    const data = await response.json();
    assert.equal(response.status, 200);
    assert.equal(data.answer, "B");
    assert.equal(data.confidence, "high");
    assert.ok(data.explanation.length > 0);
    assert.equal(capturedUrl.includes("key="), false);
    assert.equal(new Headers(capturedInit.headers).get("x-goog-api-key"), "unit-test-key");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Gemini quota errors are returned as 429", async () => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () => new Response("{}", { status: 429 });
  try {
    const response = await worker.fetch(
      request("/solve", {
        method: "POST",
        ip: "192.0.2.11",
        body: JSON.stringify({ question: "Q", choices: { A: "One", B: "Two" } })
      }),
      env
    );
    assert.equal(response.status, 429);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("temporary Gemini service errors are returned as 503", async () => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () => new Response("{}", { status: 503 });
  try {
    const response = await worker.fetch(
      request("/solve", {
        method: "POST",
        ip: "192.0.2.12",
        body: JSON.stringify({ question: "Q", choices: { A: "One", B: "Two" } })
      }),
      env
    );
    assert.equal(response.status, 503);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("per-client request limit blocks the thirteenth request in a window", async () => {
  const ip = "192.0.2.13";
  for (let index = 0; index < 12; index += 1) {
    const response = await worker.fetch(
      request("/solve", { method: "POST", ip, body: "invalid" }),
      env
    );
    assert.equal(response.status, 400);
  }
  const limited = await worker.fetch(
    request("/solve", { method: "POST", ip, body: "invalid" }),
    env
  );
  assert.equal(limited.status, 429);
});

test("JSON null and primitive bodies are rejected without crashing the Worker", async () => {
  for (const body of ["null", "42", '"text"', "[]"]) {
    const response = await worker.fetch(
      request("/solve", { method: "POST", body, ip: "192.0.2.20" + String(body.length) }),
      env
    );
    assert.equal(response.status, 400);
  }
});

test("unreadable Gemini output is returned as a controlled 502", async () => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () => new Response(JSON.stringify({
    candidates: [{ content: { parts: [{ text: "not-json" }] } }]
  }), { status: 200 });
  try {
    const response = await worker.fetch(
      request("/solve", {
        method: "POST",
        ip: "192.0.2.21",
        body: JSON.stringify({ question: "Q", choices: { A: "One", B: "Two" } })
      }),
      env
    );
    assert.equal(response.status, 502);
  } finally {
    globalThis.fetch = originalFetch;
  }
});
