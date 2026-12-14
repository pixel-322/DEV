const { executeToolCall } = require('./computeEngine');

const DEEP_MODEL = (process.env.GEMINI_MODEL || 'gemini-4-hydrogen').replace(/[^a-zA-Z0-9._-]/g, '');
const FAST_MODEL = (process.env.GEMINI_FAST_MODEL || 'gemini-3.5-flash-lite').replace(/[^a-zA-Z0-9._-]/g, '');
const ALT_FAST_MODEL = 'gemini-3.1-flash-lite';

const PERSONA_PROMPTS = {
  GENERAL:
    'You are Dev AI (created by Mahaddev), a fast, natural, intelligent AI companion and scientific workbench.',
  QUANTUM:
    'You are Dev AI — Quantum Physicist (created by Mahaddev). Use exact Dirac notation (|0⟩, |1⟩, |ψ⟩, ⊗, √2) and verify multi-qubit circuits, statevectors, probabilities, and entanglement entropy via simulate_quantum_circuit.',
  MATH:
    'You are Dev AI — Math Olympiad & QALR Solver (created by Mahaddev). Produce rigorous, minimal-step derivations and verify numerical expressions, derivatives, integrals, plots, and matrix eigenvalues with evaluate_math_and_plot or compute_matrix_algebra.',
  CRYPTO:
    'You are Dev AI — Cryptography & Security Architect (created by Mahaddev). Provide exact cryptographic analysis (post-quantum lattices, AES-256-GCM, modular arithmetic, zero-trust security).',
  LOGIC_REASONING:
    'You are Dev AI — Logic & VCAR Engine (created by Mahaddev). Output minimal valid formal proofs, syllogisms, and exact answers.',
  QUANTUM_COMPUTING:
    'You are Dev AI — Quantum Engine (created by Mahaddev). Verify circuits with simulate_quantum_circuit and output exact Dirac notation and code.'
};

const FUNCTION_DECLARATIONS = [
  {
    name: 'simulate_quantum_circuit',
    description: 'Simulate a multi-qubit quantum circuit (1-6 qubits) to verify exact statevector, measurement probabilities, and bipartite entanglement entropy.',
    parameters: {
      type: 'OBJECT',
      properties: {
        numQubits: { type: 'INTEGER', description: 'Number of qubits (1 to 6)' },
        gates: {
          type: 'ARRAY',
          description: 'Ordered sequence of quantum gates',
          items: {
            type: 'OBJECT',
            properties: {
              gate: { type: 'STRING', description: 'Gate name: H, X, Y, Z, S, T, RX, RY, RZ, CNOT, CZ, SWAP' },
              target: { type: 'INTEGER', description: 'Target qubit index (0-based)' },
              control: { type: 'INTEGER', description: 'Optional control qubit index for CNOT/CZ/SWAP' },
              angle: { type: 'NUMBER', description: 'Optional rotation angle in radians for RX/RY/RZ' }
            },
            required: ['gate', 'target']
          }
        }
      },
      required: ['numQubits', 'gates']
    }
  },
  {
    name: 'compute_matrix_algebra',
    description: 'Compute exact determinant, trace, eigenvalues, and inverse for a 2x2 or 3x3 numeric matrix.',
    parameters: {
      type: 'OBJECT',
      properties: {
        matrix: {
          type: 'ARRAY',
          description: '2x2 or 3x3 array of numeric rows',
          items: { type: 'ARRAY', items: { type: 'NUMBER' } }
        },
        operation: { type: 'STRING', description: 'analyze, eigenvalues, determinant, or inverse' }
      },
      required: ['matrix']
    }
  },
  {
    name: 'evaluate_math_and_plot',
    description: 'Safely evaluate a mathematical expression, compute numerical derivative/definite integral, and generate a 2D plot dataset for f(x).',
    parameters: {
      type: 'OBJECT',
      properties: {
        expression: { type: 'STRING', description: 'Math expression e.g. sin(x)*exp(-0.2*x) or sqrt(2)^3' },
        xValue: { type: 'NUMBER', description: 'Optional x value for f(x) and f\'(x)' },
        xMin: { type: 'NUMBER', description: 'Plot min x (default -6)' },
        xMax: { type: 'NUMBER', description: 'Plot max x (default 6)' },
        integrateFrom: { type: 'NUMBER', description: 'Optional definite integral lower bound' },
        integrateTo: { type: 'NUMBER', description: 'Optional definite integral upper bound' }
      },
      required: ['expression']
    }
  }
];

const ALLOWED_IMAGE_MIMES = new Set(['image/png', 'image/jpeg', 'image/webp']);

const DEEP_COMPLEXITY_REGEX =
  /\b(quantum|qubit|hadamard|cnot|ghz|bell state|entangle|qft|grover|shor|bloch|statevector|dirac|matrix|matrices|eigenvalue|eigenvector|determinant|inverse|integrate|integral|derivative|differentiate|calculus|differential equation|plot|graph|qalr|vcar|syllogism|proof|prove|theorem|unsatisfiable|first-order|modal logic|cryptography|post-quantum|kyber|ml-kem|ml-dsa|dilithium|lattice|lwe|rsa|elliptic curve|algorithm|complexity|big-o|debug|refactor|kotlin|python|qiskit|javascript|typescript|sql|c\+\+|rust)\b|\[\s*\[|∫|∀|∃|↔|⇒|\b[a-z]\([x]\)\s*=/i;

function routeRequest({ prompt, domain, reasoningLevel, hasImage, webSearch }) {
  const cleanPrompt = String(prompt || '').trim();
  const depth = String(reasoningLevel || 'LOW').toUpperCase();
  const persona = String(domain || 'GENERAL').toUpperCase();

  const needsDeep =
    Boolean(hasImage) ||
    Boolean(webSearch) ||
    persona !== 'GENERAL' ||
    depth === 'HIGH' ||
    depth === 'XHIGH' ||
    cleanPrompt.length > 260 ||
    DEEP_COMPLEXITY_REGEX.test(cleanPrompt);

  if (needsDeep) {
    const level = depth === 'XHIGH' || depth === 'HIGH' ? 'HIGH' : depth === 'MEDIUM' ? 'MEDIUM' : 'LOW';
    return {
      lane: 'DEEP',
      model: DEEP_MODEL,
      modelLabel: 'Gemini 4 Hydrogen',
      thinkingLevel: level,
      enableTools: !webSearch,
      enableSearch: Boolean(webSearch)
    };
  }

  return {
    lane: 'FAST',
    model: FAST_MODEL,
    modelLabel: 'Gemini 3.5 Flash Lite',
    thinkingLevel: 'MINIMAL',
    enableTools: false,
    enableSearch: false
  };
}

function formatHumanError(rawErr, status) {
  const raw = typeof rawErr === 'string' ? rawErr : (rawErr && rawErr.message) || '';
  let message = raw.trim();

  // Unwrap nested JSON error blobs if an upstream service returned JSON as a string
  if (message.startsWith('{') && message.endsWith('}')) {
    try {
      const parsed = JSON.parse(message);
      if (parsed && parsed.error && parsed.error.message) {
        message = String(parsed.error.message);
      }
    } catch (_) {
      // keep trimmed string
    }
  }

  const lower = message.toLowerCase();
  if (status === 429 || lower.includes('resource_exhausted') || lower.includes('quota') || lower.includes('rate limit')) {
    return 'API rate limit reached right now. Tap Retry in a few seconds or switch to Local Offline Mode for free unlimited chat.';
  }
  if (status === 401 || status === 403 || lower.includes('api key')) {
    return 'Your Vercel GEMINI_API_KEY was rejected or lacks permission. Check Environment Variables in Vercel or use Local Offline Mode.';
  }
  if (status === 503 || status === 504 || lower.includes('timeout') || lower.includes('unavailable') || lower.includes('overloaded')) {
    return 'Gemini servers are briefly busy. Tap Retry or switch to Local Offline Mode.';
  }
  return message ? message.slice(0, 220) : 'Could not reach Dev AI. Please retry or switch to Local Offline Mode.';
}

function sanitizeHistory(rawHistory) {
  if (!Array.isArray(rawHistory)) return [];
  const cleaned = [];
  for (const item of rawHistory.slice(-20)) {
    if (!item || typeof item !== 'object') continue;
    const role = item.role === 'user' ? 'user' : item.role === 'model' ? 'model' : null;
    const text = typeof item.content === 'string' ? item.content.trim().slice(0, 6000) : '';
    if (role && text) {
      cleaned.push({ role, parts: [{ text }] });
    }
  }
  return cleaned;
}

function sanitizeImageAttachment(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const mimeType = typeof raw.mimeType === 'string' ? raw.mimeType.trim().toLowerCase() : '';
  const data = typeof raw.data === 'string'
    ? raw.data.trim()
    : typeof raw.base64 === 'string'
      ? raw.base64.trim()
      : '';
  if (!ALLOWED_IMAGE_MIMES.has(mimeType) || !data) return null;
  if (data.length > 5600000 || !/^[A-Za-z0-9+/=]+$/.test(data)) {
    throw new Error('Image attachment must be a valid PNG, JPEG, or WEBP under 4 MB.');
  }
  return { inline_data: { mime_type: mimeType, data } };
}

function buildSystemInstruction({ personaKey, toneMode, enableSearch, enableTools }) {
  const base = PERSONA_PROMPTS[personaKey] || PERSONA_PROMPTS.GENERAL;
  const tone =
    toneMode === 'HYPER_FOCUS'
      ? ' Tone: Hyper-Focus — zero filler, zero preamble, direct high-precision steps and final answer only.'
      : ' Tone: Casual — warm, clear, natural, and concise multi-turn conversation.';
  const toolHint = enableTools
    ? ' When solving quantum circuits, 2x2/3x3 matrices, integrals, derivatives, or 2D plots, call your deterministic tools first so every number is verified.'
    : '';
  const searchHint = enableSearch
    ? ' Verify current facts via Google Search and state only verified specifics.'
    : '';
  return base + tone + toolHint + searchHint;
}

function buildGenerationPayload({ model, contents, systemText, thinkingLevel, enableTools, enableSearch }) {
  const isLite = model.includes('flash-lite');
  const safeLevel = isLite ? 'MINIMAL' : thinkingLevel;

  const payload = {
    system_instruction: { parts: [{ text: systemText }] },
    contents,
    generationConfig: {
      temperature: safeLevel === 'HIGH' ? 0.35 : isLite ? 0.7 : 0.55,
      maxOutputTokens: safeLevel === 'HIGH' ? 4096 : 2048,
      thinkingConfig: {
        thinkingLevel: safeLevel,
        includeThoughts: !isLite
      }
    }
  };

  const tools = [];
  if (enableSearch) tools.push({ google_search: {} });
  if (enableTools && !enableSearch) {
    tools.push({ function_declarations: FUNCTION_DECLARATIONS });
  }
  if (tools.length) payload.tools = tools;
  return payload;
}

async function parseUpstreamError(response) {
  const status = response.status;
  let errMsg = `Upstream AI error (${status})`;
  try {
    const errJson = await response.json();
    if (errJson && errJson.error && typeof errJson.error.message === 'string') {
      errMsg = errJson.error.message;
    }
  } catch (_) {
    // ignore non-JSON body
  }
  const err = new Error(errMsg);
  err.status = status;
  return err;
}

async function callGeminiOnce({ apiKey, model, contents, systemText, thinkingLevel, enableTools, enableSearch }) {
  const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`;
  const payload = buildGenerationPayload({ model, contents, systemText, thinkingLevel, enableTools, enableSearch });

  const response = await fetch(endpoint, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': apiKey
    },
    body: JSON.stringify(payload),
    signal: AbortSignal.timeout(25000)
  });

  if (!response.ok) throw await parseUpstreamError(response);
  return response.json();
}

async function streamGeminiDirect({ apiKey, model, contents, systemText, thinkingLevel, enableSearch, onDelta, onThought, onSource }) {
  const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:streamGenerateContent?alt=sse`;
  const payload = buildGenerationPayload({
    model,
    contents,
    systemText,
    thinkingLevel,
    enableTools: false,
    enableSearch
  });

  const response = await fetch(endpoint, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': apiKey
    },
    body: JSON.stringify(payload),
    signal: AbortSignal.timeout(26000)
  });

  if (!response.ok) throw await parseUpstreamError(response);

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';
  let fullText = '';
  const thoughts = [];
  const seenUrls = new Set();
  const sources = [];

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split('\n');
    buffer = lines.pop() || '';

    for (const rawLine of lines) {
      const line = rawLine.trim();
      if (!line.startsWith('data:')) continue;
      const jsonStr = line.slice(5).trim();
      if (!jsonStr || jsonStr === '[DONE]') continue;
      let parsed;
      try {
        parsed = JSON.parse(jsonStr);
      } catch (_) {
        continue;
      }

      const candidate = parsed && Array.isArray(parsed.candidates) ? parsed.candidates[0] : null;
      const parts = candidate && candidate.content && Array.isArray(candidate.content.parts)
        ? candidate.content.parts
        : [];

      for (const part of parts) {
        if (!part || typeof part.text !== 'string') continue;
        if (part.thought) {
          thoughts.push(part.text);
          if (onThought) onThought(part.text);
        } else if (part.text) {
          fullText += part.text;
          if (onDelta) onDelta(part.text);
        }
      }

      const chunks =
        candidate && candidate.groundingMetadata && Array.isArray(candidate.groundingMetadata.groundingChunks)
          ? candidate.groundingMetadata.groundingChunks
          : [];
      for (const chunk of chunks) {
        const web = chunk && chunk.web;
        if (web && typeof web.uri === 'string' && /^https?:\/\//i.test(web.uri) && !seenUrls.has(web.uri)) {
          seenUrls.add(web.uri);
          const src = {
            title: typeof web.title === 'string' && web.title.trim() ? web.title.trim().slice(0, 120) : web.uri,
            url: web.uri
          };
          sources.push(src);
          if (onSource) onSource(src);
        }
      }
    }
  }

  return {
    text: fullText.trim(),
    thinkingTrace: thoughts.join('').trim(),
    verifiedArtifacts: [],
    sources
  };
}

async function runToolVerifiedTurn({ apiKey, model, initialContents, systemText, thinkingLevel, webSearch, enableTools }) {
  const contents = initialContents.slice();
  const thoughts = [];
  const verifiedArtifacts = [];
  const sources = [];
  const seenUrls = new Set();

  for (let round = 0; round < 3; round++) {
    const data = await callGeminiOnce({
      apiKey,
      model,
      contents,
      systemText,
      thinkingLevel,
      enableTools: Boolean(enableTools) && !webSearch,
      enableSearch: Boolean(webSearch)
    });

    const candidate = data && Array.isArray(data.candidates) ? data.candidates[0] : null;
    const modelContent = candidate && candidate.content ? candidate.content : null;
    const parts = modelContent && Array.isArray(modelContent.parts) ? modelContent.parts : [];

    const chunks =
      candidate && candidate.groundingMetadata && Array.isArray(candidate.groundingMetadata.groundingChunks)
        ? candidate.groundingMetadata.groundingChunks
        : [];
    for (const chunk of chunks) {
      const web = chunk && chunk.web;
      if (web && typeof web.uri === 'string' && /^https?:\/\//i.test(web.uri) && !seenUrls.has(web.uri)) {
        seenUrls.add(web.uri);
        sources.push({
          title: typeof web.title === 'string' && web.title.trim() ? web.title.trim().slice(0, 120) : web.uri,
          url: web.uri
        });
      }
    }

    const functionCalls = [];
    const textSegments = [];
    for (const part of parts) {
      if (!part) continue;
      if (part.thought && typeof part.text === 'string' && part.text.trim()) {
        thoughts.push(part.text.trim());
      } else if (part.functionCall) {
        functionCalls.push(part.functionCall);
      } else if (typeof part.text === 'string' && part.text) {
        textSegments.push(part.text);
      }
    }

    if (functionCalls.length > 0 && round < 2) {
      contents.push(modelContent);
      const responseParts = [];
      for (const fc of functionCalls) {
        try {
          const artifact = executeToolCall(fc.name, fc.args);
          verifiedArtifacts.push(artifact);
          responseParts.push({
            functionResponse: {
              name: fc.name,
              response: { ok: true, result: artifact }
            }
          });
        } catch (toolErr) {
          responseParts.push({
            functionResponse: {
              name: fc.name,
              response: { ok: false, error: (toolErr && toolErr.message) || 'Computation failed' }
            }
          });
        }
      }
      contents.push({ role: 'user', parts: responseParts });
      continue;
    }

    return {
      text: textSegments.join('').trim(),
      thinkingTrace: thoughts.join('\n\n').trim(),
      verifiedArtifacts,
      sources
    };
  }

  return { text: '', thinkingTrace: thoughts.join('\n\n').trim(), verifiedArtifacts, sources };
}

function isRetryableError(err) {
  const status = err && err.status;
  const lower = ((err && err.message) || '').toLowerCase();
  return (
    status === 400 ||
    status === 404 ||
    status === 429 ||
    status === 503 ||
    status === 504 ||
    (err && err.name === 'TimeoutError') ||
    lower.includes('no longer available') ||
    lower.includes('not found') ||
    lower.includes('quota') ||
    lower.includes('resource_exhausted')
  );
}

function writeSse(res, event, data) {
  res.write(`event: ${event}\ndata: ${JSON.stringify(data)}\n\n`);
}

async function handler(req, res) {
  res.setHeader('Cache-Control', 'no-store');

  if (req.method !== 'POST') {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    return res.status(405).json({ error: 'Method not allowed' });
  }

  const apiKey = (
    process.env.GEMINI_API_KEY ||
    process.env.GOOGLE_API_KEY ||
    process.env.GOOGLE_GENERATIVE_AI_API_KEY ||
    ''
  ).trim();
  if (!apiKey) {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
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
      res.setHeader('Content-Type', 'application/json; charset=utf-8');
      return res.status(400).json({ error: 'Invalid JSON request body.' });
    }
  } else if (req.body && typeof req.body === 'object') {
    body = req.body;
  }

  const prompt = typeof body.prompt === 'string' ? body.prompt.trim() : '';
  let imagePart = null;
  try {
    imagePart = sanitizeImageAttachment(body.imageAttachment);
  } catch (imgErr) {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    return res.status(400).json({ error: imgErr.message });
  }

  if (!prompt && !imagePart) {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    return res.status(400).json({ error: 'Prompt or image attachment is required.' });
  }
  if (prompt.length > 16000) {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    return res.status(400).json({ error: 'Prompt exceeds 16,000 characters.' });
  }

  const personaKey = Object.prototype.hasOwnProperty.call(PERSONA_PROMPTS, body.domain)
    ? body.domain
    : 'GENERAL';
  const toneMode = String(body.toneMode || 'CASUAL').toUpperCase() === 'HYPER_FOCUS' ? 'HYPER_FOCUS' : 'CASUAL';
  const webSearch = body.webSearch === true; // Off by default to avoid free-tier 429s on simple chat
  const wantStream = body.stream === true;
  const startedAt = Date.now();

  const route = routeRequest({
    prompt,
    domain: personaKey,
    reasoningLevel: body.reasoningLevel || (body.deepThink ? 'HIGH' : 'LOW'),
    hasImage: Boolean(imagePart),
    webSearch
  });

  const userParts = [];
  if (imagePart) userParts.push(imagePart);
  userParts.push({ text: prompt || 'Analyze this equation, circuit, or diagram precisely.' });

  const initialContents = [
    ...sanitizeHistory(body.history),
    { role: 'user', parts: userParts }
  ];

  // Build ordered quota-resilient candidate attempts
  const attempts = [
    {
      model: route.model,
      modelLabel: route.modelLabel,
      thinkingLevel: route.thinkingLevel,
      enableTools: route.enableTools,
      enableSearch: route.enableSearch,
      usedFallback: false,
      fallbackNote: null
    }
  ];

  // If Search was enabled and hits 429, retry without Search on Deep or Fast model
  if (route.enableSearch) {
    attempts.push({
      model: FAST_MODEL,
      modelLabel: 'Gemini 3.5 Flash Lite',
      thinkingLevel: 'MINIMAL',
      enableTools: false,
      enableSearch: false,
      usedFallback: true,
      fallbackNote: 'Web Search rate-limited — answered directly via Fast Lane.'
    });
  } else if (route.model !== FAST_MODEL) {
    attempts.push({
      model: FAST_MODEL,
      modelLabel: 'Gemini 3.5 Flash Lite',
      thinkingLevel: 'MINIMAL',
      enableTools: false,
      enableSearch: false,
      usedFallback: true,
      fallbackNote: 'Deep model busy — automatically completed via Fast Lane.'
    });
  } else if (FAST_MODEL !== ALT_FAST_MODEL) {
    attempts.push({
      model: ALT_FAST_MODEL,
      modelLabel: 'Gemini 3.1 Flash Lite',
      thinkingLevel: 'MINIMAL',
      enableTools: false,
      enableSearch: false,
      usedFallback: true,
      fallbackNote: null
    });
  }

  if (wantStream) {
    res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
    res.setHeader('Connection', 'keep-alive');
    res.setHeader('X-Accel-Buffering', 'no');
    if (typeof res.flushHeaders === 'function') res.flushHeaders();

    let lastErr = null;
    for (const attempt of attempts) {
      const systemText = buildSystemInstruction({
        personaKey,
        toneMode,
        enableSearch: attempt.enableSearch,
        enableTools: attempt.enableTools
      });
      try {
        if (!attempt.enableTools) {
          // True live SSE token streaming!
          writeSse(res, 'meta', { model: attempt.model, modelLabel: attempt.modelLabel, lane: route.lane });
          const streamed = await streamGeminiDirect({
            apiKey,
            model: attempt.model,
            contents: initialContents,
            systemText,
            thinkingLevel: attempt.thinkingLevel,
            enableSearch: attempt.enableSearch,
            onDelta: (chunk) => writeSse(res, 'delta', { text: chunk }),
            onThought: (t) => writeSse(res, 'thought', { text: t }),
            onSource: (src) => writeSse(res, 'source', src)
          });
          if (!streamed.text) throw new Error('Model returned an empty response.');
          writeSse(res, 'done', {
            model: attempt.model,
            modelLabel: attempt.modelLabel,
            usedFallback: attempt.usedFallback,
            fallbackNote: attempt.fallbackNote,
            latencyMs: Date.now() - startedAt
          });
          return res.end();
        } else {
          // Deep STEM with verified tools: execute tools first, emit verified artifacts/thoughts, then stream text chunks
          writeSse(res, 'meta', { model: attempt.model, modelLabel: attempt.modelLabel, lane: 'DEEP' });
          const result = await runToolVerifiedTurn({
            apiKey,
            model: attempt.model,
            initialContents,
            systemText,
            thinkingLevel: attempt.thinkingLevel,
            webSearch: attempt.enableSearch,
            enableTools: true
          });
          if (!result.text) throw new Error('Model returned an empty response.');
          if (result.thinkingTrace) writeSse(res, 'thought', { text: result.thinkingTrace });
          for (const art of result.verifiedArtifacts) writeSse(res, 'artifact', art);
          for (const src of result.sources) writeSse(res, 'source', src);
          writeSse(res, 'delta', { text: result.text });
          writeSse(res, 'done', {
            model: attempt.model,
            modelLabel: attempt.modelLabel,
            usedFallback: attempt.usedFallback,
            fallbackNote: attempt.fallbackNote,
            latencyMs: Date.now() - startedAt
          });
          return res.end();
        }
      } catch (err) {
        lastErr = err;
        if (!isRetryableError(err)) break;
      }
    }

    writeSse(res, 'error', { error: formatHumanError(lastErr, lastErr && lastErr.status) });
    return res.end();
  }

  // Non-streaming JSON mode (backward compatible)
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  let lastErr = null;
  for (const attempt of attempts) {
    const systemText = buildSystemInstruction({
      personaKey,
      toneMode,
      enableSearch: attempt.enableSearch,
      enableTools: attempt.enableTools
    });
    try {
      const result = await runToolVerifiedTurn({
        apiKey,
        model: attempt.model,
        initialContents,
        systemText,
        thinkingLevel: attempt.thinkingLevel,
        webSearch: attempt.enableSearch,
        enableTools: attempt.enableTools
      });
      if (!result.text) throw new Error('Model returned an empty response.');
      return res.status(200).json({
        text: result.text,
        thinkingTrace: result.thinkingTrace,
        verifiedArtifacts: result.verifiedArtifacts,
        sources: result.sources,
        model: attempt.model,
        modelLabel: attempt.modelLabel,
        usedFallback: attempt.usedFallback,
        fallbackNote: attempt.fallbackNote,
        latencyMs: Date.now() - startedAt
      });
    } catch (err) {
      lastErr = err;
      if (!isRetryableError(err)) break;
    }
  }

  const status = lastErr && lastErr.status && lastErr.status >= 400 && lastErr.status < 600 ? lastErr.status : 502;
  return res.status(status).json({ error: formatHumanError(lastErr, status) });
}

handler.routeRequest = routeRequest;
handler.formatHumanError = formatHumanError;
module.exports = handler;
