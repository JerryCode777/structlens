# Contest demo access

A small Cloudflare Worker, not part of the app, that lets the contest judges try the AI of professional
mode without an OpenRouter key of their own. The app sends its requests here instead of to OpenRouter
when the player chooses the demo access; the Worker adds the author's key and forwards them.

- The key is a Worker secret, made for this purpose with a spending limit on OpenRouter. It is never in
  the app or in this repository.
- Nothing is stored or logged: no request, drawing or photo.
- Only the app's own model is accepted, the answer length is capped, providers that keep data are
  excluded, and one address may send at most 20 requests a minute.
- It is open during the judging of the Kotlin Student Coding Competition and closed afterwards
  (`DEMO_OPEN = "false"`). Anyone can use their own key instead, in the app's settings.

It is about 70 lines of JavaScript and is not counted in the app's shared-code figures.

## Deploy

```
cd proxy
npx wrangler login
npx wrangler secret put OPENROUTER_KEY   # paste the key with the spending limit
npx wrangler deploy
```

The deploy prints the Worker's address, `https://structlens-demo.<account>.workers.dev`. The app's demo
access points at `<that address>/v1/chat/completions`.
