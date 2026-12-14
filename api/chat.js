const PRIMARY_MODEL = (process.env.GEMINI_MODEL || 'gemini-4-hydrogen').replace(/[^a-zA-Z0-9._-]/g, '');
const FALLBACK_MODEL = 'gemini-3.5-flash-lite';

const SYSTEM_PROMPTS = {
  GENERAL:
    'You are Dev AI (founded by Mr. R Mahaddev). Answer everyday, casual, coding, math, logic, and quantum questions with 100% accuracy and zero bloat. Give ONLY the exact information the user needs—no filler intros, no restating the question, no repetitive wrap-ups, no unrequested disclaimers.',
  LOGIC_REASONING:
    'You are Dev AI Logic Engine (founded by Mr. R Mahaddev). Solve formal logic, math, and proofs with exact precision. Output ONLY the minimal valid proof steps and final answer. Zero fluff, zero preamble.',
  QUANTUM_COMPUTING:
    'You are Dev AI Quantum Engine (founded by Mr. R Mahaddev). Solve quantum computing problems with exact mathematics and Dirac notation (|0⟩, |1⟩, |ψ⟩, ⊗, √2). Output ONLY the required derivation, circuit, or code and exact result. Zero filler.'
};

function sanitizeHistory(rawHistory) {
  if (!Array.isArray(rawHistory)) return [];
  const cleaned = [];
  for (const item of rawHistory.slice(-18)) {
    if (!item || typeof item !== 'object') continue;
    const role = item.role === 'user' ? 'user' : item.role === 'model' ? 'model' : null;
    const text = typeof item.content === 'string' ? item.content.trim().slice(0, 6000) : '';
    if (role && text) {
      cleaned.push({ role, parts: [{ text }] });
    }
  }
  return cleaned;
}

async function callGemini({ apiKey, model, contents, systemText, deepThink, webSearch }) {
  const isVertexExpress = apiKey.startsWith('AQ.');
  const endpoint = isVertexExpress
    ? `https://aiplatform.googleapis.com/v1/publishers/google/models/${encodeURIComponent(model)}:generateContent`
    : `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`;

  const isLiteModel = model.includes('flash-lite');
  const thinkingLevel = isLiteModel ? 'MINIMAL' : deepThink ? 'HIGH' : 'LOW';
  const payload = {
    contents,
    generationConfig: {
      temperature: deepThink ? 0.35 : 0.65,
      maxOutputTokens: deepThink ? 4096 : 2048,
      thinkingConfig: { thinkingLevel }
    }
  };
  if (isVertexExpress) {
    payload.systemInstruction = { parts: [{ text: systemText }] };
    if (webSearch) {
      payload.tools = [{ googleSearch: {} }];
    }
  } else {
    payload.system_instruction = { parts: [{ text: systemText }] };
    if (webSearch) {
      payload.tools = [{ google_search: {} }];
    }
  }

  const response = await fetch(endpoint, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': apiKey
    },
    body: JSON.stringify(payload),
    signal: AbortSignal.timeout(25000)
  });

  if (!response.ok) {
    const status = response.status;
    let errMsg = `Upstream AI error (${status})`;
    try {
      const errJson = await response.json();
      if (errJson && errJson.error && typeof errJson.error.message === 'string') {
        errMsg = errJson.error.message.slice(0, 200);
      }
    } catch (_) {
      // ignore non-JSON body
    }
    const err = new Error(errMsg);
    err.status = status;
    throw err;
  }

  const data = await response.json();
  const candidate = data && Array.isArray(data.candidates) ? data.candidates[0] : null;
  const parts = candidate && candidate.content && Array.isArray(candidate.content.parts)
    ? candidate.content.parts
    : [];
  const text = parts
    .filter((p) => p && !p.thought && typeof p.text === 'string')
    .map((p) => p.text)
    .join('')
    .trim();

  const sources = [];
  const chunks = candidate && candidate.groundingMetadata && Array.isArray(candidate.groundingMetadata.groundingChunks)
    ? candidate.groundingMetadata.groundingChunks
    : [];
  const seen = new Set();
  for (const chunk of chunks) {
    const web = chunk && chunk.web;
    if (web && typeof web.uri === 'string' && /^https?:\/\//i.test(web.uri) && !seen.has(web.uri)) {
      seen.add(web.uri);
      sources.push({
        title: typeof web.title === 'string' && web.title.trim() ? web.title.trim().slice(0, 120) : web.uri,
        url: web.uri
      });
    }
  }

  return { text, sources };
}

module.exports = async function handler(req, res) {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');

  if (req.method !== 'POST') {
    return res.status(405).json({ error: 'Method not allowed' });
  }

  const apiKey = (
    process.env.GEMINI_API_KEY ||
    process.env.GOOGLE_API_KEY ||
    process.env.GOOGLE_GENERATIVE_AI_API_KEY ||
    ''
  ).trim();
  if (!apiKey) {
    return res.status(503).json({
      error: 'GEMINI_API_KEY is not set in Vercel yet. Add it in Vercel → Settings → Environment Variables, then Redeploy.',
      needsSetup: true
    });
  }

  let body = {};
  if (typeof req.body === 'string') {
    try {
      body = JSON.parse(req.body);
    } catch (_) {
      return res.status(400).json({ error: 'Invalid JSON request body.' });
    }
  } else if (req.body && typeof req.body === 'object') {
    body = req.body;
  }
  const prompt = typeof body.prompt === 'string' ? body.prompt.trim() : '';
  if (!prompt) {
    return res.status(400).json({ error: 'Prompt is required.' });
  }
  if (prompt.length > 16000) {
    return res.status(400).json({ error: 'Prompt exceeds 16,000 characters.' });
  }

  const domainKey = Object.prototype.hasOwnProperty.call(SYSTEM_PROMPTS, body.domain)
    ? body.domain
    : 'GENERAL';
  const deepThink = body.deepThink === true;
  const webSearch = body.webSearch === true;
  const systemText =
    SYSTEM_PROMPTS[domainKey] +
    (webSearch ? ' Verify current facts via Google Search and state only verified specifics.' : '');

  const contents = [
    ...sanitizeHistory(body.history),
    { role: 'user', parts: [{ text: prompt }] }
  ];

  try {
    const result = await callGemini({
      apiKey,
      model: PRIMARY_MODEL,
      contents,
      systemText,
      deepThink,
      webSearch
    });
    if (!result.text) {
      return res.status(502).json({ error: 'Model returned an empty response.' });
    }
    return res.status(200).json({
      text: result.text,
      sources: result.sources,
      model: PRIMARY_MODEL,
      usedFallback: false
    });
  } catch (primaryErr) {
    const status = primaryErr && primaryErr.status;
    const msgLower = ((primaryErr && primaryErr.message) || '').toLowerCase();
    const shouldFallback =
      status === 404 ||
      status === 429 ||
      status === 503 ||
      status === 504 ||
      (primaryErr && primaryErr.name === 'TimeoutError') ||
      msgLower.includes('no longer available') ||
      msgLower.includes('not found');
    if (!shouldFallback || PRIMARY_MODEL === FALLBACK_MODEL) {
      return res.status(status && status >= 400 && status < 600 ? status : 502).json({
        error: (primaryErr && primaryErr.message) || 'AI request failed.'
      });
    }
    try {
      const fallbackResult = await callGemini({
        apiKey,
        model: FALLBACK_MODEL,
        contents,
        systemText,
        deepThink: false,
        webSearch
      });
      if (!fallbackResult.text) {
        return res.status(502).json({ error: 'Fallback model returned an empty response.' });
      }
      return res.status(200).json({
        text: fallbackResult.text,
        sources: fallbackResult.sources,
        model: FALLBACK_MODEL,
        usedFallback: true
      });
    } catch (fallbackErr) {
      return res.status(502).json({
        error: (fallbackErr && fallbackErr.message) || 'AI service temporarily unavailable. Please try again.'
      });
    }
  }
};
