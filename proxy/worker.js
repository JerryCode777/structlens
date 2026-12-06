// The contest demo access of StructLens: a Cloudflare Worker that forwards the app's requests to
// OpenRouter with the author's key, so that judges can try the AI without a key of their own.
//
// The key lives only in this Worker's secrets (OPENROUTER_KEY), never in the app or the repository.
// It is a key made for this purpose, with a spending limit set on OpenRouter. The Worker keeps nothing:
// no request, drawing or photo is stored or logged. It accepts only the app's own model and caps what
// each request may ask for. DEMO_OPEN = "false" closes it; after the judging it is closed for good.

const ENDPOINT = "https://openrouter.ai/api/v1/chat/completions";
// The models the app sends; anything else is refused.
const MODELS = new Set(["anthropic/claude-haiku-5.5"]);
const MAX_TOKENS = 4000;
// A drawing and a few photos, as the app sends them, fit well under this.
const MAX_BODY_BYTES = 12 * 1024 * 1024;

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
    if (env.DEMO_OPEN !== "true") return error(503, "The demo access is closed.");
    const url = new URL(request.url);
    if (request.method !== "POST" || url.pathname !== "/v1/chat/completions") return error(404, "Not found.");

    const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
    if (env.PER_IP) {
      const { success } = await env.PER_IP.limit({ key: ip });
      if (!success) return error(429, "Too many requests from this device. Wait a minute.");
    }

    const length = Number(request.headers.get("Content-Length") ?? "0");
    if (length > MAX_BODY_BYTES) return error(413, "Request too large.");
    const text = await request.text();
    if (text.length > MAX_BODY_BYTES) return error(413, "Request too large.");

    let body;
    try {
      body = JSON.parse(text);
    } catch {
      return error(400, "Not JSON.");
    }
    if (!MODELS.has(body.model)) return error(400, "Model not allowed on the demo access.");
    if (!Array.isArray(body.messages)) return error(400, "No messages.");
    body.max_tokens = Math.min(Number(body.max_tokens) || MAX_TOKENS, MAX_TOKENS);
    // Only providers that do not keep the data, whatever the request said.
    body.provider = { ...(body.provider ?? {}), data_collection: "deny" };
    body.stream = false;

    const upstream = await fetch(ENDPOINT, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${env.OPENROUTER_KEY}`,
        "Content-Type": "application/json",
        "X-Title": "StructLens contest demo",
      },
      body: JSON.stringify(body),
    });
    // The provider's answer, as it is; the key is never in it, but it is removed if it ever were.
    const answer = (await upstream.text()).split(env.OPENROUTER_KEY).join("[key]");
    return new Response(answer, {
      status: upstream.status,
      headers: { "Content-Type": "application/json", ...CORS },
    });
  },
};

const CORS = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "Content-Type" };

function error(status, message) {
  return new Response(JSON.stringify({ error: { code: status, message } }), {
    status,
    headers: { "Content-Type": "application/json", ...CORS },
  });
}
