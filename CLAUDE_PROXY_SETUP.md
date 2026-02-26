# Claude Proxy Setup

This app now calls a backend proxy instead of calling Anthropic directly from Android.

## 1) Start the proxy server

From project root:

```bash
cd proxy
npm install
cp .env.example .env
```

Edit `proxy/.env`:
- set `ANTHROPIC_API_KEY` to your Anthropic key,
- optionally change `CLAUDE_PROXY_TOKEN`,
- optionally change `PORT` (default `8787`).

Run:

```bash
npm run dev
```

## 2) Configure Android app

In `local.properties` (project root), add:

```properties
CLAUDE_PROXY_BASE_URL=http://10.0.2.2:8787
CLAUDE_PROXY_TOKEN=change_me_for_local_security
```

Notes:
- `10.0.2.2` is Android emulator access to your machine's localhost.
- If `CLAUDE_PROXY_TOKEN` is empty in proxy env, remove it from `local.properties` too.

## 3) Verify

- Proxy health check: `http://localhost:8787/health`
- In app, call `SketchViewModel.requestClaude("hello")` and verify `claudeReply` updates.

## Security

- Keep `ANTHROPIC_API_KEY` only in `proxy/.env`, never in Android build config.
- For production, restrict proxy origin/auth and deploy over HTTPS.
