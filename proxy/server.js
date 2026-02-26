import cors from "cors";
import dotenv from "dotenv";
import express from "express";

dotenv.config();

const app = express();
app.use(cors());
app.use(express.json({ limit: "1mb" }));

const port = Number(process.env.PORT || 8787);
const anthropicApiKey = process.env.ANTHROPIC_API_KEY || "";
const anthropicModel = process.env.ANTHROPIC_MODEL || "claude-sonnet-4-20250514";
const proxyToken = process.env.CLAUDE_PROXY_TOKEN || "";

app.get("/health", (_req, res) => {
  res.json({ ok: true });
});

app.post("/api/claude", async (req, res) => {
  try {
    if (proxyToken) {
      const incomingToken = req.header("x-proxy-token") || "";
      if (incomingToken !== proxyToken) {
        res.status(401).json({ error: "Unauthorized proxy token." });
        return;
      }
    }

    if (!anthropicApiKey) {
      res.status(500).json({ error: "ANTHROPIC_API_KEY is not configured on the proxy." });
      return;
    }

    const prompt = String(req.body?.prompt || "").trim();
    if (!prompt) {
      res.status(400).json({ error: "prompt is required." });
      return;
    }

    const requestedMaxTokens = Number(req.body?.maxTokens || 512);
    const maxTokens = Number.isFinite(requestedMaxTokens)
      ? Math.max(1, Math.min(4096, Math.floor(requestedMaxTokens)))
      : 512;

    const anthropicResponse = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: {
        "x-api-key": anthropicApiKey,
        "anthropic-version": "2023-06-01",
        "content-type": "application/json"
      },
      body: JSON.stringify({
        model: anthropicModel,
        max_tokens: maxTokens,
        messages: [
          {
            role: "user",
            content: prompt
          }
        ]
      })
    });

    const data = await anthropicResponse.json();
    if (!anthropicResponse.ok) {
      const details = data?.error?.message || JSON.stringify(data);
      res.status(anthropicResponse.status).json({ error: `Anthropic error: ${details}` });
      return;
    }

    const text = (data?.content || [])
      .filter((block) => block?.type === "text")
      .map((block) => block?.text || "")
      .join("")
      .trim();

    if (!text) {
      res.status(502).json({ error: "Anthropic response did not include text content." });
      return;
    }

    res.json({ text });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unknown proxy error.";
    res.status(500).json({ error: message });
  }
});

app.listen(port, () => {
  console.log(`Claude proxy listening on http://localhost:${port}`);
});
