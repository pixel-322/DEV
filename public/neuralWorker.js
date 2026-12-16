// Dedicated ES Module Web Worker for In-Browser Offline Neural AI
// Runs onnx-community/Qwen2.5-0.5B-Instruct (q4, ~350 MB, browser-cached)
// via @huggingface/transformers v3 with automatic WebGPU -> WebAssembly CPU fallback
// and real-time inference speed & memory telemetry.

const MODEL_ID = 'onnx-community/Qwen2.5-0.5B-Instruct';
const TRANSFORMERS_CDN = 'https://cdn.jsdelivr.net/npm/@huggingface/transformers@3.5.1/dist/transformers.min.js';

let transformersMod = null;
let tokenizer = null;
let model = null;
let activeBackend = 'wasm';
let stoppingCriteria = null;
let isLoading = false;

const runtimeMetrics = {
  modelId: MODEL_ID,
  quantization: 'q4',
  backend: 'wasm',
  adapterName: null,
  adapterVendor: null,
  adapterArch: null,
  maxBufferMb: null,
  maxStorageBindingMb: null,
  hardwareThreads: typeof navigator !== 'undefined' ? (navigator.hardwareConcurrency || null) : null,
  deviceMemoryGb: typeof navigator !== 'undefined' && typeof navigator.deviceMemory === 'number'
    ? navigator.deviceMemory
    : null,
  downloadedBytes: 0,
  totalModelBytes: 0,
  loadDurationMs: 0,
  lastTtftMs: null,
  lastTokensPerSec: null,
  peakTokensPerSec: 0,
  lastLatencyMs: null,
  lastPromptTokens: 0,
  lastGeneratedTokens: 0,
  totalTokensGenerated: 0,
  totalRuns: 0
};

async function detectBackendInfo() {
  try {
    if (typeof navigator !== 'undefined' && navigator.gpu) {
      const adapter = await navigator.gpu.requestAdapter();
      if (adapter) {
        const info = adapter.info || {};
        const limits = adapter.limits || {};
        runtimeMetrics.adapterVendor = info.vendor || null;
        runtimeMetrics.adapterArch = info.architecture || null;
        runtimeMetrics.adapterName = info.description || info.device || info.vendor || 'WebGPU Adapter';
        runtimeMetrics.maxBufferMb = typeof limits.maxBufferSize === 'number'
          ? Math.round(limits.maxBufferSize / (1024 * 1024))
          : null;
        runtimeMetrics.maxStorageBindingMb = typeof limits.maxStorageBufferBindingSize === 'number'
          ? Math.round(limits.maxStorageBufferBindingSize / (1024 * 1024))
          : null;
        return 'webgpu';
      }
    }
  } catch (_) {
    // Fallback to wasm
  }
  runtimeMetrics.adapterName = 'WebAssembly SIMD CPU';
  return 'wasm';
}

async function sampleWorkerResources() {
  let heapUsedMb = null;
  let heapTotalMb = null;
  let heapLimitMb = null;

  try {
    const mem = typeof performance !== 'undefined' ? performance.memory : null;
    if (mem && typeof mem.usedJSHeapSize === 'number') {
      heapUsedMb = Number((mem.usedJSHeapSize / (1024 * 1024)).toFixed(1));
      heapTotalMb = Number((mem.totalJSHeapSize / (1024 * 1024)).toFixed(1));
      heapLimitMb = Number((mem.jsHeapSizeLimit / (1024 * 1024)).toFixed(1));
    }
  } catch (_) {
    // Restricted by browser
  }

  let storageUsedMb = null;
  let storageQuotaMb = null;
  try {
    if (typeof navigator !== 'undefined' && navigator.storage && typeof navigator.storage.estimate === 'function') {
      const est = await navigator.storage.estimate();
      if (typeof est.usage === 'number') storageUsedMb = Number((est.usage / (1024 * 1024)).toFixed(1));
      if (typeof est.quota === 'number') storageQuotaMb = Number((est.quota / (1024 * 1024)).toFixed(1));
    }
  } catch (_) {
    // Ignore storage estimate failure
  }

  return {
    heapUsedMb,
    heapTotalMb,
    heapLimitMb,
    storageUsedMb,
    storageQuotaMb,
    downloadedMb: runtimeMetrics.downloadedBytes > 0
      ? Number((runtimeMetrics.downloadedBytes / (1024 * 1024)).toFixed(1))
      : null,
    totalModelMb: runtimeMetrics.totalModelBytes > 0
      ? Number((runtimeMetrics.totalModelBytes / (1024 * 1024)).toFixed(1))
      : null
  };
}

async function emitTelemetry(type = 'telemetry') {
  const memory = await sampleWorkerResources();
  self.postMessage({
    type,
    backend: activeBackend,
    loaded: Boolean(model && tokenizer),
    metrics: { ...runtimeMetrics, backend: activeBackend },
    memory
  });
}

async function ensureTransformers() {
  if (!transformersMod) {
    transformersMod = await import(TRANSFORMERS_CDN);
    if (transformersMod.env) {
      transformersMod.env.allowLocalModels = false;
      transformersMod.env.useBrowserCache = true;
    }
  }
  return transformersMod;
}

async function loadModel() {
  if (model && tokenizer) {
    const memory = await sampleWorkerResources();
    self.postMessage({
      type: 'ready',
      backend: activeBackend,
      modelId: MODEL_ID,
      metrics: { ...runtimeMetrics, backend: activeBackend },
      memory
    });
    return;
  }
  if (isLoading) return;
  isLoading = true;
  const loadStart = Date.now();

  try {
    activeBackend = await detectBackendInfo();
    runtimeMetrics.backend = activeBackend;
    self.postMessage({
      type: 'status',
      state: 'downloading',
      backend: activeBackend,
      percent: 1,
      detail: `Initializing ${activeBackend === 'webgpu' ? 'WebGPU' : 'WebAssembly CPU'} runtime…`
    });

    const tf = await ensureTransformers();
    const { AutoTokenizer, AutoModelForCausalLM } = tf;

    const fileProgress = new Map();
    const onProgress = (info) => {
      if (!info) return;
      const file = info.file || 'weights';
      if (typeof info.loaded === 'number' && typeof info.total === 'number' && info.total > 0) {
        fileProgress.set(file, { loaded: info.loaded, total: info.total });
        let sumLoaded = 0;
        let sumTotal = 0;
        for (const v of fileProgress.values()) {
          sumLoaded += v.loaded;
          sumTotal += v.total;
        }
        runtimeMetrics.downloadedBytes = sumLoaded;
        runtimeMetrics.totalModelBytes = sumTotal;
        const pct = Math.max(1, Math.min(99, Math.round((sumLoaded / sumTotal) * 100)));
        self.postMessage({
          type: 'progress',
          percent: pct,
          file,
          backend: activeBackend,
          loadedMb: (sumLoaded / (1024 * 1024)).toFixed(1),
          totalMb: (sumTotal / (1024 * 1024)).toFixed(1)
        });
      } else if (typeof info.progress === 'number') {
        self.postMessage({
          type: 'progress',
          percent: Math.max(1, Math.min(99, Math.round(info.progress))),
          file,
          backend: activeBackend
        });
      }
    };

    tokenizer = await AutoTokenizer.from_pretrained(MODEL_ID, { progress_callback: onProgress });

    try {
      model = await AutoModelForCausalLM.from_pretrained(MODEL_ID, {
        dtype: 'q4',
        device: activeBackend,
        progress_callback: onProgress
      });
    } catch (gpuErr) {
      if (activeBackend === 'webgpu') {
        activeBackend = 'wasm';
        runtimeMetrics.backend = 'wasm';
        runtimeMetrics.adapterName = 'WebAssembly SIMD CPU (Fallback)';
        self.postMessage({
          type: 'status',
          state: 'downloading',
          backend: 'wasm',
          percent: 50,
          detail: 'Switching cleanly to WebAssembly CPU runtime…'
        });
        model = await AutoModelForCausalLM.from_pretrained(MODEL_ID, {
          dtype: 'q4',
          device: 'wasm',
          progress_callback: onProgress
        });
      } else {
        throw gpuErr;
      }
    }

    runtimeMetrics.loadDurationMs = Date.now() - loadStart;
    const memory = await sampleWorkerResources();
    self.postMessage({
      type: 'ready',
      backend: activeBackend,
      modelId: MODEL_ID,
      metrics: { ...runtimeMetrics, backend: activeBackend },
      memory
    });
  } catch (err) {
    model = null;
    tokenizer = null;
    self.postMessage({
      type: 'error',
      message: (err && err.message) || 'Could not load in-browser Qwen2.5 neural model.'
    });
  } finally {
    isLoading = false;
  }
}

async function generateReply({ requestId, messages, toneMode, ragContext }) {
  if (!model || !tokenizer) {
    self.postMessage({ type: 'gen_error', requestId, message: 'Offline neural model is not loaded yet.' });
    return;
  }

  const startedAt = performance.now();
  let firstTokenAt = null;
  let tokenEvents = 0;
  let lastTickAt = 0;

  try {
    const tf = await ensureTransformers();
    const { TextStreamer, InterruptableStoppingCriteria } = tf;

    stoppingCriteria = new InterruptableStoppingCriteria();

    const toneInstruction =
      toneMode === 'HYPER_FOCUS'
        ? 'Be direct, technical, and concise with zero filler.'
        : 'Be warm, natural, helpful, and conversational.';

    let systemPrompt = `You are Dev AI running completely offline in the browser (Qwen2.5-0.5B Neural Engine). ${toneInstruction}`;
    if (ragContext && typeof ragContext === 'string' && ragContext.trim()) {
      systemPrompt += `\n\nUse these verified local notes when relevant:\n${ragContext.trim().slice(0, 1800)}`;
    }

    const chatMessages = [{ role: 'system', content: systemPrompt }];
    for (const m of (Array.isArray(messages) ? messages : []).slice(-12)) {
      if (!m || !m.content) continue;
      chatMessages.push({
        role: m.role === 'model' || m.role === 'assistant' ? 'assistant' : 'user',
        content: String(m.content).slice(0, 2000)
      });
    }

    const inputs = tokenizer.apply_chat_template(chatMessages, {
      add_generation_prompt: true,
      return_dict: true
    });

    const promptTokens = Number(inputs?.input_ids?.dims?.[1] || inputs?.input_ids?.size || 0);

    let fullText = '';
    const streamer = new TextStreamer(tokenizer, {
      skip_prompt: true,
      skip_special_tokens: true,
      callback_function: (tokenText) => {
        if (!tokenText) return;
        const now = performance.now();
        if (firstTokenAt === null) firstTokenAt = now;
        tokenEvents += 1;
        fullText += tokenText;
        self.postMessage({ type: 'token', requestId, text: tokenText });

        if (now - lastTickAt >= 180) {
          lastTickAt = now;
          const decodeSec = Math.max(0.05, (now - firstTokenAt) / 1000);
          const tokPerSec = tokenEvents > 1
            ? Number(((tokenEvents - 1) / decodeSec).toFixed(1))
            : Number((tokenEvents / Math.max(0.05, (now - startedAt) / 1000)).toFixed(1));
          if (tokPerSec > runtimeMetrics.peakTokensPerSec) {
            runtimeMetrics.peakTokensPerSec = tokPerSec;
          }
          self.postMessage({
            type: 'metrics_tick',
            requestId,
            liveMetrics: {
              tokensGenerated: tokenEvents,
              promptTokens,
              ttftMs: Math.round(firstTokenAt - startedAt),
              elapsedMs: Math.round(now - startedAt),
              tokensPerSec: tokPerSec,
              peakTokensPerSec: runtimeMetrics.peakTokensPerSec,
              backend: activeBackend
            }
          });
        }
      }
    });

    const outputSequences = await model.generate({
      ...inputs,
      max_new_tokens: toneMode === 'HYPER_FOCUS' ? 320 : 384,
      do_sample: toneMode !== 'HYPER_FOCUS',
      temperature: toneMode === 'HYPER_FOCUS' ? 0.2 : 0.65,
      top_p: 0.9,
      repetition_penalty: 1.08,
      streamer,
      stopping_criteria: stoppingCriteria
    });

    const endedAt = performance.now();
    const latencyMs = Math.max(1, Math.round(endedAt - startedAt));
    const totalOutSeqLen = Number(outputSequences?.dims?.[1] || 0);
    const exactGeneratedTokens = totalOutSeqLen > promptTokens && promptTokens > 0
      ? totalOutSeqLen - promptTokens
      : tokenEvents;
    const ttftMs = firstTokenAt !== null ? Math.max(1, Math.round(firstTokenAt - startedAt)) : latencyMs;
    const decodeWindowSec = firstTokenAt !== null && endedAt > firstTokenAt
      ? (endedAt - firstTokenAt) / 1000
      : latencyMs / 1000;
    const tokensPerSec = exactGeneratedTokens > 0
      ? Number((exactGeneratedTokens / Math.max(0.05, decodeWindowSec)).toFixed(1))
      : 0;

    runtimeMetrics.lastTtftMs = ttftMs;
    runtimeMetrics.lastTokensPerSec = tokensPerSec;
    if (tokensPerSec > runtimeMetrics.peakTokensPerSec) {
      runtimeMetrics.peakTokensPerSec = tokensPerSec;
    }
    runtimeMetrics.lastLatencyMs = latencyMs;
    runtimeMetrics.lastPromptTokens = promptTokens;
    runtimeMetrics.lastGeneratedTokens = exactGeneratedTokens;
    runtimeMetrics.totalTokensGenerated += exactGeneratedTokens;
    runtimeMetrics.totalRuns += 1;

    const memory = await sampleWorkerResources();

    self.postMessage({
      type: 'gen_done',
      requestId,
      text: fullText.trim(),
      backend: activeBackend,
      latencyMs,
      runMetrics: {
        backend: activeBackend,
        promptTokens,
        generatedTokens: exactGeneratedTokens,
        ttftMs,
        latencyMs,
        tokensPerSec,
        peakTokensPerSec: runtimeMetrics.peakTokensPerSec,
        timestamp: Date.now()
      },
      metrics: { ...runtimeMetrics, backend: activeBackend },
      memory
    });
  } catch (err) {
    self.postMessage({
      type: 'gen_error',
      requestId,
      message: (err && err.message) || 'Offline neural generation failed.'
    });
  } finally {
    stoppingCriteria = null;
  }
}

async function unloadModel() {
  try {
    if (stoppingCriteria) stoppingCriteria.interrupt();
    if (model && typeof model.dispose === 'function') {
      await model.dispose();
    }
  } catch (_) {
    // ignore dispose errors
  }
  model = null;
  tokenizer = null;
  const memory = await sampleWorkerResources();
  self.postMessage({ type: 'unloaded', memory, metrics: { ...runtimeMetrics } });
}

self.addEventListener('message', (event) => {
  const msg = event.data || {};
  if (msg.type === 'load') {
    loadModel();
  } else if (msg.type === 'generate') {
    generateReply(msg);
  } else if (msg.type === 'abort') {
    if (stoppingCriteria) stoppingCriteria.interrupt();
  } else if (msg.type === 'unload') {
    unloadModel();
  } else if (msg.type === 'get_telemetry') {
    emitTelemetry('telemetry');
  }
});
