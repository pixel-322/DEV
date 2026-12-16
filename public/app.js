(() => {
  'use strict';

  const STORAGE_KEY = 'dev_ai_obsidian_sessions_v1';
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const MAX_IMAGE_BYTES = 4 * 1024 * 1024;
  const ALLOWED_IMAGE_TYPES = new Set(['image/png', 'image/jpeg', 'image/webp']);

  const NEURAL_METRICS_KEY = 'dev_ai_neural_metrics_v1';

  const els = {
    sidebar: document.getElementById('sidebar'),
    backdrop: document.getElementById('drawer-backdrop'),
    openDrawerBtn: document.getElementById('open-drawer-btn'),
    closeDrawerBtn: document.getElementById('close-drawer-btn'),
    drawerNewChatBtn: document.getElementById('drawer-new-chat-btn'),
    headerNewChatBtn: document.getElementById('header-new-chat-btn'),
    historySearch: document.getElementById('history-search'),
    sessionList: document.getElementById('session-list'),
    vaultUploadBtn: document.getElementById('vault-upload-btn'),
    vaultFileInput: document.getElementById('vault-file-input'),
    packQuantum: document.getElementById('pack-quantum'),
    packPqc: document.getElementById('pack-pqc'),
    vaultDocList: document.getElementById('vault-doc-list'),
    exportAllMdBtn: document.getElementById('export-all-md-btn'),
    exportAllJsonBtn: document.getElementById('export-all-json-btn'),
    exportChatBtn: document.getElementById('export-chat-btn'),
    clearAllBtn: document.getElementById('clear-all-btn'),
    modeOnlineBtn: document.getElementById('mode-online-btn'),
    modeOfflineBtn: document.getElementById('mode-offline-btn'),
    statusBanner: document.getElementById('status-banner'),
    neuralBar: document.getElementById('neural-bar'),
    neuralStatusText: document.getElementById('neural-status-text'),
    neuralLiveChip: document.getElementById('neural-live-chip'),
    neuralProgressLabel: document.getElementById('neural-progress-label'),
    neuralMetricsBtn: document.getElementById('neural-metrics-btn'),
    neuralLoadBtn: document.getElementById('neural-load-btn'),
    neuralUnloadBtn: document.getElementById('neural-unload-btn'),
    neuralProgressTrack: document.getElementById('neural-progress-track'),
    neuralProgressFill: document.getElementById('neural-progress-fill'),
    emptyHero: document.getElementById('empty-hero'),
    heroTitle: document.getElementById('hero-title'),
    heroSubtitle: document.getElementById('hero-subtitle'),
    messagesFeed: document.getElementById('messages-feed'),
    composer: document.getElementById('composer'),
    imagePreviewBar: document.getElementById('image-preview-bar'),
    imagePreviewThumb: document.getElementById('image-preview-thumb'),
    imagePreviewName: document.getElementById('image-preview-name'),
    imagePreviewRemove: document.getElementById('image-preview-remove'),
    promptInput: document.getElementById('prompt-input'),
    sendBtn: document.getElementById('send-btn'),
    sendIcon: document.getElementById('send-icon'),
    stopIcon: document.getElementById('stop-icon'),
    attachImgBtn: document.getElementById('attach-img-btn'),
    imageFileInput: document.getElementById('image-file-input'),
    micBtn: document.getElementById('mic-btn'),
    toneToggleBtn: document.getElementById('tone-toggle-btn'),
    pillWeb: document.getElementById('pill-web'),
    domainSelect: document.getElementById('domain-select'),
    depthSelect: document.getElementById('depth-select'),
    installBtn: document.getElementById('install-app-btn'),
    installModal: document.getElementById('install-modal'),
    installModalText: document.getElementById('install-modal-text'),
    installModalClose: document.getElementById('install-modal-close'),
    metricsModal: document.getElementById('metrics-modal'),
    metricsBackendBadge: document.getElementById('metrics-backend-badge'),
    metricsSubtitle: document.getElementById('metrics-subtitle'),
    metricsRefreshBtn: document.getElementById('metrics-refresh-btn'),
    metricsModalClose: document.getElementById('metrics-modal-close'),
    metricSpeedVal: document.getElementById('metric-speed-val'),
    metricSpeedSub: document.getElementById('metric-speed-sub'),
    metricTtftVal: document.getElementById('metric-ttft-val'),
    metricTtftSub: document.getElementById('metric-ttft-sub'),
    metricMemVal: document.getElementById('metric-mem-val'),
    metricMemSub: document.getElementById('metric-mem-sub'),
    metricTokVal: document.getElementById('metric-tok-val'),
    metricTokSub: document.getElementById('metric-tok-sub'),
    metricsChartWrap: document.getElementById('metrics-chart-wrap'),
    metricsLoadTime: document.getElementById('metrics-load-time'),
    metricCacheLabel: document.getElementById('metric-cache-label'),
    metricCacheFill: document.getElementById('metric-cache-fill'),
    metricCacheSub: document.getElementById('metric-cache-sub'),
    metricHeapLabel: document.getElementById('metric-heap-label'),
    metricHeapFill: document.getElementById('metric-heap-fill'),
    metricHeapSub: document.getElementById('metric-heap-sub'),
    metricsHwChips: document.getElementById('metrics-hw-chips'),
    metricsRunsCount: document.getElementById('metrics-runs-count'),
    metricsRunsList: document.getElementById('metrics-runs-list'),
    metricsClearBtn: document.getElementById('metrics-clear-btn'),
    metricsToggleModelBtn: document.getElementById('metrics-toggle-model-btn'),
    metricsDoneBtn: document.getElementById('metrics-done-btn'),
    exportModal: document.getElementById('export-modal'),
    exportModalSubtitle: document.getElementById('export-modal-subtitle'),
    exportModalClose: document.getElementById('export-modal-close'),
    exportFormatGroup: document.getElementById('export-format-group'),
    expOptMeta: document.getElementById('exp-opt-meta'),
    expOptTimestamps: document.getElementById('exp-opt-timestamps'),
    expOptArtifacts: document.getElementById('exp-opt-artifacts'),
    expOptTrace: document.getElementById('exp-opt-trace'),
    exportMetaBadge: document.getElementById('export-meta-badge'),
    exportPreview: document.getElementById('export-preview'),
    exportCopyBtn: document.getElementById('export-copy-btn'),
    exportDownloadBtn: document.getElementById('export-download-btn'),
    toast: document.getElementById('toast')
  };

  let sessions = loadSessions();
  let activeSessionId = sessions.length ? sessions[0].id : null;
  let webSearch = false; // Off by default so simple chat never hits Search 429 limits
  let toneMode = 'CASUAL'; // 'CASUAL' | 'HYPER_FOCUS'
  let engineMode = 'ONLINE'; // 'ONLINE' | 'OFFLINE'
  let isBusy = false;
  let activeAbortController = null;
  let activeStreamingMsg = null;
  let lastError = null;
  let pendingImage = null;
  let exportTargetSessionId = null;
  let exportFormat = 'md';
  let deferredInstallPrompt = null;
  let toastTimer = null;
  let recognition = null;
  let metricsPollTimer = null;

  function loadNeuralRuns() {
    try {
      const raw = localStorage.getItem(NEURAL_METRICS_KEY);
      const parsed = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed : [];
    } catch (_) {
      return [];
    }
  }

  function saveNeuralRuns(runs) {
    try {
      localStorage.setItem(NEURAL_METRICS_KEY, JSON.stringify(runs.slice(-24)));
    } catch (_) {
      // ignore quota errors
    }
  }

  // Offline Neural Web Worker runtime state + live telemetry
  const neural = {
    worker: null,
    state: 'idle', // idle | downloading | ready | generating | error
    backend: 'wasm',
    percent: 0,
    activeRequestId: null,
    resolveGen: null,
    rejectGen: null,
    onToken: null,
    runs: loadNeuralRuns(),
    liveMetrics: null,
    telemetry: null,
    memory: null,
    browserProbe: null
  };

  function loadSessions() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      const parsed = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed : [];
    } catch (_) {
      return [];
    }
  }

  function saveSessions() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(sessions));
    } catch (_) {
      showToast('Storage quota reached');
    }
  }

  function getActiveSession() {
    return sessions.find((s) => s.id === activeSessionId) || null;
  }

  function showToast(msg) {
    els.toast.textContent = msg;
    els.toast.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => els.toast.classList.add('hidden'), 2600);
  }

  function toggleDrawer(open) {
    els.sidebar.classList.toggle('open', open);
    els.backdrop.classList.toggle('hidden', !open);
  }

  function isUsingLocalOffline() {
    return engineMode === 'OFFLINE' || !navigator.onLine;
  }

  // ---------------- In-Browser Qwen2.5-0.5B-Instruct Neural Worker ----------------
  function ensureNeuralWorker() {
    if (neural.worker) return neural.worker;
    const worker = new Worker('/neuralWorker.js', { type: 'module' });
    worker.addEventListener('message', (event) => {
      const msg = event.data || {};
      if (msg.type === 'status') {
        neural.state = msg.state || 'downloading';
        neural.backend = msg.backend || neural.backend;
        neural.percent = msg.percent || 0;
        renderNeuralBar(msg.detail);
      } else if (msg.type === 'progress') {
        neural.state = 'downloading';
        neural.backend = msg.backend || neural.backend;
        neural.percent = msg.percent || 0;
        const sizeHint = msg.loadedMb && msg.totalMb ? ` (${msg.loadedMb}/${msg.totalMb} MB)` : '';
        renderNeuralBar(`Downloading Qwen2.5-0.5B (${neural.backend.toUpperCase()})${sizeHint}`);
      } else if (msg.type === 'ready') {
        neural.state = 'ready';
        neural.backend = msg.backend || neural.backend;
        neural.percent = 100;
        if (msg.metrics) neural.telemetry = msg.metrics;
        if (msg.memory) neural.memory = msg.memory;
        renderNeuralBar();
        if (isMetricsModalOpen()) renderMetricsDashboard();
        showToast(`Local Qwen2.5 Neural ready (${neural.backend.toUpperCase()})`);
      } else if (msg.type === 'unloaded') {
        neural.state = 'idle';
        neural.percent = 0;
        neural.liveMetrics = null;
        if (msg.metrics) neural.telemetry = msg.metrics;
        if (msg.memory) neural.memory = msg.memory;
        renderNeuralBar();
        if (isMetricsModalOpen()) renderMetricsDashboard();
        showToast('Unloaded local neural weights');
      } else if (msg.type === 'telemetry') {
        neural.backend = msg.backend || neural.backend;
        if (msg.metrics) neural.telemetry = msg.metrics;
        if (msg.memory) neural.memory = msg.memory;
        if (isMetricsModalOpen()) renderMetricsDashboard();
      } else if (msg.type === 'metrics_tick' && msg.requestId === neural.activeRequestId) {
        neural.liveMetrics = msg.liveMetrics || null;
        renderNeuralBar();
        if (isMetricsModalOpen()) renderMetricsDashboard();
      } else if (msg.type === 'error') {
        neural.state = 'error';
        renderNeuralBar(msg.message);
        if (isMetricsModalOpen()) renderMetricsDashboard();
        showToast(msg.message || 'Neural model load error');
      } else if (msg.type === 'token' && msg.requestId === neural.activeRequestId) {
        if (neural.onToken) neural.onToken(msg.text || '');
      } else if (msg.type === 'gen_done' && msg.requestId === neural.activeRequestId) {
        neural.state = 'ready';
        neural.liveMetrics = null;
        if (msg.metrics) neural.telemetry = msg.metrics;
        if (msg.memory) neural.memory = msg.memory;
        if (msg.runMetrics) {
          neural.runs.push(msg.runMetrics);
          if (neural.runs.length > 24) neural.runs = neural.runs.slice(-24);
          saveNeuralRuns(neural.runs);
        }
        renderNeuralBar();
        if (isMetricsModalOpen()) renderMetricsDashboard();
        const res = neural.resolveGen;
        neural.activeRequestId = null;
        neural.resolveGen = null;
        neural.rejectGen = null;
        neural.onToken = null;
        if (res) {
          res({
            text: msg.text || '',
            backend: msg.backend || neural.backend,
            latencyMs: msg.latencyMs || 0,
            tokensPerSec: msg.runMetrics ? msg.runMetrics.tokensPerSec : null
          });
        }
      } else if (msg.type === 'gen_error' && msg.requestId === neural.activeRequestId) {
        neural.state = 'ready';
        neural.liveMetrics = null;
        renderNeuralBar();
        const rej = neural.rejectGen;
        neural.activeRequestId = null;
        neural.resolveGen = null;
        neural.rejectGen = null;
        neural.onToken = null;
        if (rej) rej(new Error(msg.message || 'Local neural generation failed'));
      }
    });
    worker.addEventListener('error', () => {
      neural.state = 'error';
      renderNeuralBar('Web Worker unavailable in this browser');
    });
    neural.worker = worker;
    return worker;
  }

  function loadLocalNeuralModel() {
    if (neural.state === 'downloading' || neural.state === 'ready') return;
    neural.state = 'downloading';
    neural.percent = 1;
    renderNeuralBar('Starting Qwen2.5-0.5B download…');
    ensureNeuralWorker().postMessage({ type: 'load' });
    if (isMetricsModalOpen()) renderMetricsDashboard();
  }

  function unloadLocalNeuralModel() {
    if (!neural.worker) return;
    neural.worker.postMessage({ type: 'unload' });
  }

  function generateWithNeuralWorker({ messages, ragContext, onToken }) {
    return new Promise((resolve, reject) => {
      const requestId = 'nr_' + Date.now() + '_' + Math.random().toString(36).slice(2, 6);
      neural.state = 'generating';
      neural.liveMetrics = null;
      neural.activeRequestId = requestId;
      neural.resolveGen = resolve;
      neural.rejectGen = reject;
      neural.onToken = onToken;
      ensureNeuralWorker().postMessage({
        type: 'generate',
        requestId,
        messages,
        toneMode,
        ragContext
      });
    });
  }

  function renderNeuralBar(detailText) {
    const show = isUsingLocalOffline();
    els.neuralBar.classList.toggle('hidden', !show);
    if (!show) return;

    const beLabel = neural.backend === 'webgpu' ? 'WebGPU' : 'Wasm';
    const lastRun = neural.runs.length ? neural.runs[neural.runs.length - 1] : null;
    const liveSpeed = neural.liveMetrics ? neural.liveMetrics.tokensPerSec : (lastRun ? lastRun.tokensPerSec : null);

    if (neural.state === 'generating' && liveSpeed) {
      els.neuralLiveChip.textContent = `${liveSpeed} tok/s live`;
      els.neuralLiveChip.classList.remove('hidden');
    } else if (neural.state === 'ready' && liveSpeed) {
      const heapNote = neural.memory && neural.memory.heapUsedMb ? ` · ${neural.memory.heapUsedMb} MB` : '';
      els.neuralLiveChip.textContent = `${liveSpeed} tok/s${heapNote}`;
      els.neuralLiveChip.classList.remove('hidden');
    } else if (neural.memory && neural.memory.heapUsedMb && neural.state === 'ready') {
      els.neuralLiveChip.textContent = `${neural.memory.heapUsedMb} MB RAM`;
      els.neuralLiveChip.classList.remove('hidden');
    } else {
      els.neuralLiveChip.classList.add('hidden');
    }

    if (neural.state === 'idle') {
      els.neuralStatusText.textContent = 'Local Qwen2.5-0.5B Neural (WebGPU / Wasm) · Optional (~350 MB cached)';
      els.neuralProgressLabel.classList.add('hidden');
      els.neuralProgressTrack.classList.add('hidden');
      els.neuralLoadBtn.classList.remove('hidden');
      els.neuralLoadBtn.disabled = false;
      els.neuralLoadBtn.textContent = 'Load Local AI (~350 MB)';
      els.neuralUnloadBtn.classList.add('hidden');
    } else if (neural.state === 'downloading') {
      els.neuralStatusText.textContent = detailText || `Downloading Qwen2.5-0.5B (${beLabel})…`;
      els.neuralProgressLabel.textContent = `${neural.percent}%`;
      els.neuralProgressLabel.classList.remove('hidden');
      els.neuralProgressTrack.classList.remove('hidden');
      els.neuralProgressFill.style.width = `${neural.percent}%`;
      els.neuralLoadBtn.classList.remove('hidden');
      els.neuralLoadBtn.disabled = true;
      els.neuralLoadBtn.textContent = 'Caching…';
      els.neuralUnloadBtn.classList.add('hidden');
    } else if (neural.state === 'ready' || neural.state === 'generating') {
      els.neuralStatusText.textContent = `Local Qwen2.5 Neural (${beLabel}) · Ready (0 network)`;
      els.neuralProgressLabel.classList.add('hidden');
      els.neuralProgressTrack.classList.add('hidden');
      els.neuralLoadBtn.classList.add('hidden');
      els.neuralUnloadBtn.classList.remove('hidden');
    } else {
      els.neuralStatusText.textContent = detailText || 'Local Neural Engine unavailable — deterministic & RAG engine active';
      els.neuralProgressLabel.classList.add('hidden');
      els.neuralProgressTrack.classList.add('hidden');
      els.neuralLoadBtn.classList.remove('hidden');
      els.neuralLoadBtn.disabled = false;
      els.neuralLoadBtn.textContent = 'Retry Load';
      els.neuralUnloadBtn.classList.add('hidden');
    }
  }

  // ---------------- Qwen2.5 WebGPU / Wasm Telemetry Dashboard ----------------
  function isMetricsModalOpen() {
    return els.metricsModal && !els.metricsModal.classList.contains('hidden');
  }

  async function collectBrowserProbe() {
    const probe = {
      mainHeapUsedMb: null,
      mainHeapLimitMb: null,
      storageUsedMb: null,
      storageQuotaMb: null,
      webgpuSupported: Boolean(navigator.gpu),
      adapterName: null,
      maxBufferMb: null,
      maxStorageBindingMb: null,
      hardwareThreads: navigator.hardwareConcurrency || null,
      deviceMemoryGb: typeof navigator.deviceMemory === 'number' ? navigator.deviceMemory : null
    };

    try {
      const mem = performance && performance.memory;
      if (mem && typeof mem.usedJSHeapSize === 'number') {
        probe.mainHeapUsedMb = Number((mem.usedJSHeapSize / (1024 * 1024)).toFixed(1));
        probe.mainHeapLimitMb = Number((mem.jsHeapSizeLimit / (1024 * 1024)).toFixed(1));
      }
    } catch (_) {}

    try {
      if (navigator.storage && typeof navigator.storage.estimate === 'function') {
        const est = await navigator.storage.estimate();
        if (typeof est.usage === 'number') probe.storageUsedMb = Number((est.usage / (1024 * 1024)).toFixed(1));
        if (typeof est.quota === 'number') probe.storageQuotaMb = Number((est.quota / (1024 * 1024)).toFixed(1));
      }
    } catch (_) {}

    if (navigator.gpu) {
      try {
        const adapter = await navigator.gpu.requestAdapter();
        if (adapter) {
          const info = adapter.info || {};
          const limits = adapter.limits || {};
          probe.adapterName = info.description || info.device || info.vendor || 'WebGPU Adapter';
          if (typeof limits.maxBufferSize === 'number') {
            probe.maxBufferMb = Math.round(limits.maxBufferSize / (1024 * 1024));
          }
          if (typeof limits.maxStorageBufferBindingSize === 'number') {
            probe.maxStorageBindingMb = Math.round(limits.maxStorageBufferBindingSize / (1024 * 1024));
          }
        }
      } catch (_) {}
    }

    neural.browserProbe = probe;
    return probe;
  }

  async function refreshTelemetrySnapshot() {
    if (neural.worker) {
      neural.worker.postMessage({ type: 'get_telemetry' });
    }
    await collectBrowserProbe();
    if (isMetricsModalOpen()) renderMetricsDashboard();
  }

  function renderMetricsChartSvg(runs) {
    els.metricsChartWrap.textContent = '';
    if (!runs.length) {
      const empty = document.createElement('div');
      empty.className = 'metrics-empty-chart';
      empty.textContent = 'Run at least one local Qwen2.5 prompt to plot live inference speed (tok/s) and TTFT latency.';
      els.metricsChartWrap.appendChild(empty);
      return;
    }

    const recent = runs.slice(-16);
    const width = 560;
    const height = 148;
    const padL = 36;
    const padR = 38;
    const padT = 18;
    const padB = 24;
    const plotW = width - padL - padR;
    const plotH = height - padT - padB;

    const maxSpeed = Math.max(5, ...recent.map((r) => Number(r.tokensPerSec) || 0)) * 1.15;
    const maxTtft = Math.max(200, ...recent.map((r) => Number(r.ttftMs) || 0)) * 1.15;

    const svg = svgEl('svg', {
      viewBox: `0 0 ${width} ${height}`,
      width: '100%',
      height: 148,
      role: 'img',
      'aria-label': 'Qwen2.5 inference speed and first-token latency chart'
    });

    // Subtle horizontal grid lines
    for (let i = 0; i <= 2; i++) {
      const y = padT + (plotH * i) / 2;
      svg.appendChild(svgEl('line', {
        x1: padL, y1: y, x2: width - padR, y2: y,
        stroke: '#182236', 'stroke-width': 1, 'stroke-dasharray': i < 2 ? '3 3' : '0'
      }));
    }

    const n = recent.length;
    const slotW = plotW / Math.max(1, n);
    const barW = Math.min(24, Math.max(8, slotW * 0.54));
    const ttftPoints = [];

    recent.forEach((run, i) => {
      const speed = Number(run.tokensPerSec) || 0;
      const ttft = Number(run.ttftMs) || 0;
      const cx = padL + slotW * i + slotW / 2;
      const barH = Math.max(3, (speed / maxSpeed) * plotH);
      const barY = padT + plotH - barH;

      svg.appendChild(svgEl('rect', {
        x: (cx - barW / 2).toFixed(1),
        y: barY.toFixed(1),
        width: barW.toFixed(1),
        height: barH.toFixed(1),
        rx: 3,
        fill: i === n - 1 ? '#60a5fa' : '#2979ff',
        opacity: i === n - 1 ? '0.95' : '0.68'
      }));

      const ty = padT + plotH - (ttft / maxTtft) * plotH;
      ttftPoints.push({ x: cx, y: ty });
    });

    if (ttftPoints.length >= 2) {
      const d = ttftPoints.map((pt, i) => `${i === 0 ? 'M' : 'L'} ${pt.x.toFixed(1)} ${pt.y.toFixed(1)}`).join(' ');
      svg.appendChild(svgEl('path', {
        d, fill: 'none', stroke: '#ff4d6d', 'stroke-width': 2, 'stroke-linejoin': 'round'
      }));
    }
    for (const pt of ttftPoints) {
      svg.appendChild(svgEl('circle', {
        cx: pt.x.toFixed(1), cy: pt.y.toFixed(1), r: 3.2,
        fill: '#ff1744', stroke: '#050507', 'stroke-width': 1
      }));
    }

    svg.appendChild(svgEl('text', {
      x: padL - 4, y: padT + 4, 'text-anchor': 'end', fill: '#60a5fa',
      'font-size': 9.5, 'font-family': 'Source Code Pro, monospace'
    }, `${Math.round(maxSpeed)}`));
    svg.appendChild(svgEl('text', {
      x: padL - 4, y: padT + plotH + 3, 'text-anchor': 'end', fill: '#9ca6ba',
      'font-size': 9.5, 'font-family': 'Source Code Pro, monospace'
    }, '0'));
    svg.appendChild(svgEl('text', {
      x: width - padR + 4, y: padT + 4, 'text-anchor': 'start', fill: '#ff4d6d',
      'font-size': 9.5, 'font-family': 'Source Code Pro, monospace'
    }, `${Math.round(maxTtft)}ms`));
    svg.appendChild(svgEl('text', {
      x: padL, y: height - 5, fill: '#9ca6ba',
      'font-size': 9.5, 'font-family': 'Source Code Pro, monospace'
    }, `Last ${recent.length} run${recent.length > 1 ? 's' : ''} (tok/s left · TTFT right)`));

    els.metricsChartWrap.appendChild(svg);
  }

  function renderMetricsDashboard() {
    const t = neural.telemetry || {};
    const m = neural.memory || {};
    const p = neural.browserProbe || {};
    const runs = neural.runs || [];
    const lastRun = runs.length ? runs[runs.length - 1] : null;
    const live = neural.liveMetrics;

    // Backend badge & subtitle
    const be = t.backend || neural.backend || (p.webgpuSupported ? 'webgpu' : 'wasm');
    const isLoaded = neural.state === 'ready' || neural.state === 'generating';
    els.metricsBackendBadge.className = 'metrics-backend-badge mono-num';
    if (neural.state === 'generating') {
      els.metricsBackendBadge.textContent = `${be.toUpperCase()} · STREAMING`;
      els.metricsBackendBadge.classList.add('crimson');
    } else if (isLoaded) {
      els.metricsBackendBadge.textContent = `${be.toUpperCase()} · LOADED`;
    } else if (neural.state === 'downloading') {
      els.metricsBackendBadge.textContent = `${be.toUpperCase()} · ${neural.percent}%`;
    } else {
      els.metricsBackendBadge.textContent = `${p.webgpuSupported ? 'WEBGPU READY' : 'WASM READY'} · STANDBY`;
    }

    const adapterLabel = t.adapterName || p.adapterName || (p.webgpuSupported ? 'WebGPU Compatible GPU' : 'WebAssembly SIMD CPU');
    els.metricsSubtitle.textContent = `onnx-community/Qwen2.5-0.5B-Instruct (q4) · ${adapterLabel}`;

    // KPI 1: Inference speed
    const curSpeed = live ? live.tokensPerSec : (t.lastTokensPerSec ?? (lastRun ? lastRun.tokensPerSec : null));
    const peakSpeed = Math.max(t.peakTokensPerSec || 0, ...runs.map((r) => Number(r.tokensPerSec) || 0));
    els.metricSpeedVal.textContent = curSpeed !== null && curSpeed !== undefined ? `${curSpeed} tok/s` : '-- tok/s';
    els.metricSpeedVal.className = 'metric-kpi-val mono-num ' + (curSpeed ? 'accent-blue' : '');
    els.metricSpeedSub.textContent = peakSpeed > 0 ? `Peak: ${peakSpeed.toFixed(1)} tok/s` : 'Peak: -- tok/s';

    // KPI 2: First token latency (TTFT) & Average speed
    const curTtft = live ? live.ttftMs : (t.lastTtftMs ?? (lastRun ? lastRun.ttftMs : null));
    const avgSpeed = runs.length
      ? (runs.reduce((acc, r) => acc + (Number(r.tokensPerSec) || 0), 0) / runs.length).toFixed(1)
      : null;
    els.metricTtftVal.textContent = curTtft !== null && curTtft !== undefined ? `${curTtft} ms` : '-- ms';
    els.metricTtftVal.className = 'metric-kpi-val mono-num ' + (curTtft ? 'accent-crimson' : '');
    els.metricTtftSub.textContent = avgSpeed ? `Avg: ${avgSpeed} tok/s (${runs.length} runs)` : 'Avg: -- tok/s';

    // KPI 3: Memory footprint
    const workerHeap = m.heapUsedMb;
    const mainHeap = p.mainHeapUsedMb;
    const totalHeap = (workerHeap !== null && workerHeap !== undefined) || (mainHeap !== null && mainHeap !== undefined)
      ? Number(((workerHeap || 0) + (mainHeap || 0)).toFixed(1))
      : null;
    const storageMb = m.storageUsedMb ?? p.storageUsedMb;

    if (totalHeap !== null) {
      els.metricMemVal.textContent = `${totalHeap} MB`;
      els.metricMemSub.textContent = `Worker ${workerHeap ?? '--'} MB · UI ${mainHeap ?? '--'} MB`;
    } else if (storageMb !== null && storageMb !== undefined) {
      els.metricMemVal.textContent = `${storageMb} MB`;
      els.metricMemSub.textContent = 'Cached storage (JS heap restricted)';
    } else {
      els.metricMemVal.textContent = '~350 MB';
      els.metricMemSub.textContent = 'Q4 weight footprint when cached';
    }

    // KPI 4: Tokens processed
    const totalGen = Math.max(
      t.totalTokensGenerated || 0,
      runs.reduce((acc, r) => acc + (Number(r.generatedTokens) || 0), 0)
    );
    const lastIn = live ? live.promptTokens : (t.lastPromptTokens ?? (lastRun ? lastRun.promptTokens : 0));
    const lastOut = live ? live.tokensGenerated : (t.lastGeneratedTokens ?? (lastRun ? lastRun.generatedTokens : 0));
    els.metricTokVal.textContent = String(totalGen);
    els.metricTokSub.textContent = `Last: ${lastIn || 0} in / ${lastOut || 0} out`;

    // Chart
    renderMetricsChartSvg(runs);

    // Load time & breakdown meters
    els.metricsLoadTime.textContent = t.loadDurationMs
      ? `Init & compile: ${(t.loadDurationMs / 1000).toFixed(2)}s`
      : 'Init & compile: --';

    // Storage / Cache meter
    const usedMb = m.storageUsedMb ?? p.storageUsedMb;
    const quotaMb = m.storageQuotaMb ?? p.storageQuotaMb;
    const dlMb = m.downloadedMb;
    const totMb = m.totalModelMb;
    if (usedMb !== null && usedMb !== undefined && quotaMb) {
      const pct = Math.max(2, Math.min(100, (usedMb / Math.min(quotaMb, Math.max(usedMb * 2, 2048))) * 100));
      els.metricCacheLabel.textContent = `${usedMb} MB / ${(quotaMb / 1024).toFixed(1)} GB quota`;
      els.metricCacheFill.style.width = `${pct.toFixed(1)}%`;
      els.metricCacheSub.textContent = dlMb
        ? `Session weights fetched: ${dlMb}${totMb ? ` / ${totMb}` : ''} MB (persisted in browser Cache)`
        : 'Includes cached ONNX Q4 weights & encrypted RAG vault';
    } else {
      els.metricCacheLabel.textContent = dlMb ? `${dlMb} MB` : 'Unavailable';
      els.metricCacheFill.style.width = dlMb ? '35%' : '0%';
      els.metricCacheSub.textContent = 'Browser storage estimate unavailable in this context';
    }

    // JS Heap meter
    const workerLimit = m.heapLimitMb || p.mainHeapLimitMb;
    if (totalHeap !== null && workerLimit) {
      const heapPct = Math.max(2, Math.min(100, (totalHeap / workerLimit) * 100));
      els.metricHeapLabel.textContent = `${totalHeap} / ${workerLimit} MB (${heapPct.toFixed(1)}%)`;
      els.metricHeapFill.style.width = `${heapPct.toFixed(1)}%`;
      els.metricHeapSub.textContent = `Worker heap: ${workerHeap ?? '--'} MB · WebGPU VRAM stays browser-isolated`;
    } else {
      els.metricHeapLabel.textContent = 'Browser Restricted';
      els.metricHeapFill.style.width = '0%';
      els.metricHeapSub.textContent = 'Detailed JS heap telemetry requires Chromium performance.memory';
    }

    // Hardware chips
    els.metricsHwChips.textContent = '';
    const addHwChip = (txt) => {
      const chip = document.createElement('span');
      chip.className = 'stat-chip';
      chip.textContent = txt;
      els.metricsHwChips.appendChild(chip);
    };
    addHwChip(`Runtime: ${be.toUpperCase()}`);
    if (t.maxBufferMb || p.maxBufferMb) addHwChip(`Max GPU Buffer: ${t.maxBufferMb || p.maxBufferMb} MB`);
    if (t.maxStorageBindingMb || p.maxStorageBindingMb) {
      addHwChip(`Max Storage Binding: ${t.maxStorageBindingMb || p.maxStorageBindingMb} MB`);
    }
    if (t.hardwareThreads || p.hardwareThreads) addHwChip(`CPU Threads: ${t.hardwareThreads || p.hardwareThreads}`);
    if (t.deviceMemoryGb || p.deviceMemoryGb) addHwChip(`Device RAM: ~${t.deviceMemoryGb || p.deviceMemoryGb} GB`);

    // Runs list
    els.metricsRunsCount.textContent = `${runs.length} run${runs.length === 1 ? '' : 's'}`;
    els.metricsRunsList.textContent = '';
    if (!runs.length) {
      const hint = document.createElement('div');
      hint.className = 'typing-caption';
      hint.textContent = 'No local Qwen2.5 inference runs recorded yet.';
      els.metricsRunsList.appendChild(hint);
    } else {
      for (const run of [...runs].reverse()) {
        const row = document.createElement('div');
        row.className = 'metric-run-row';

        const timeEl = document.createElement('span');
        const dt = run.timestamp ? new Date(run.timestamp) : new Date();
        timeEl.textContent = dt.toTimeString().slice(0, 8);

        const beEl = document.createElement('span');
        beEl.className = 'metric-run-backend';
        beEl.textContent = String(run.backend || 'wasm').toUpperCase();

        const tokEl = document.createElement('span');
        tokEl.textContent = `${run.promptTokens || 0}→${run.generatedTokens || 0} tok`;

        const ttftEl = document.createElement('span');
        ttftEl.className = 'metric-run-ttft';
        ttftEl.textContent = `TTFT ${run.ttftMs || 0}ms`;

        const spdEl = document.createElement('span');
        spdEl.className = 'metric-run-speed';
        spdEl.textContent = `${run.tokensPerSec || 0} tok/s`;

        row.append(timeEl, beEl, tokEl, ttftEl, spdEl);
        els.metricsRunsList.appendChild(row);
      }
    }

    // Footer model toggle button state
    if (neural.state === 'ready' || neural.state === 'generating') {
      els.metricsToggleModelBtn.textContent = 'Unload Weights';
      els.metricsToggleModelBtn.disabled = neural.state === 'generating';
    } else if (neural.state === 'downloading') {
      els.metricsToggleModelBtn.textContent = `Caching (${neural.percent}%)…`;
      els.metricsToggleModelBtn.disabled = true;
    } else {
      els.metricsToggleModelBtn.textContent = 'Load Local AI (~350 MB)';
      els.metricsToggleModelBtn.disabled = false;
    }
  }

  async function openMetricsModal() {
    els.metricsModal.classList.remove('hidden');
    await refreshTelemetrySnapshot();
    clearInterval(metricsPollTimer);
    metricsPollTimer = setInterval(() => {
      if (isMetricsModalOpen()) refreshTelemetrySnapshot();
    }, 1500);
  }

  function closeMetricsModal() {
    els.metricsModal.classList.add('hidden');
    clearInterval(metricsPollTimer);
    metricsPollTimer = null;
  }

  function updateModeUi() {
    const localMode = isUsingLocalOffline();
    els.modeOnlineBtn.classList.toggle('active', !localMode);
    els.modeOfflineBtn.classList.toggle('active', localMode);
    els.composer.classList.toggle('online-focus', !localMode);

    if (localMode) {
      els.heroTitle.textContent = 'Local Offline';
      els.heroSubtitle.textContent =
        'Zero network traffic. Exact math, matrices, quantum circuits, AES-256 notes, and optional in-browser Qwen2.5 neural chat.';
      if (!navigator.onLine) {
        els.statusBanner.textContent = 'Browser is offline — running Local Offline Mode automatically.';
        els.statusBanner.classList.remove('hidden');
      } else if (els.statusBanner.dataset.mode !== 'setup') {
        els.statusBanner.classList.add('hidden');
      }
    } else {
      els.heroTitle.textContent = 'Hello';
      els.heroSubtitle.textContent = 'Ask anything — fast chat or tool-verified deep reasoning.';
      if (els.statusBanner.dataset.mode !== 'setup') {
        els.statusBanner.classList.add('hidden');
      }
    }

    els.pillWeb.disabled = localMode;
    els.pillWeb.style.opacity = localMode ? '0.4' : '1';
    renderNeuralBar();
    updateSendButtonUi();
  }

  function updateSendButtonUi() {
    const localMode = isUsingLocalOffline();
    els.sendBtn.classList.remove('online', 'offline', 'stopping');
    if (isBusy) {
      els.sendBtn.classList.add('stopping');
      els.sendBtn.disabled = false;
      els.sendBtn.setAttribute('aria-label', 'Stop generation');
      els.sendIcon.classList.add('hidden');
      els.stopIcon.classList.remove('hidden');
    } else {
      els.sendBtn.classList.add(localMode ? 'offline' : 'online');
      els.sendBtn.disabled = !els.promptInput.value.trim() && !pendingImage;
      els.sendBtn.setAttribute('aria-label', 'Send prompt');
      els.sendIcon.classList.remove('hidden');
      els.stopIcon.classList.add('hidden');
    }
  }

  async function checkBackendHealth() {
    if (!navigator.onLine) return;
    try {
      const res = await fetch('/api/health');
      if (!res.ok) return;
      const data = await res.json();
      if (data && data.configured === false) {
        els.statusBanner.dataset.mode = 'setup';
        els.statusBanner.textContent =
          'Vercel setup: add GEMINI_API_KEY in Vercel → Settings → Environment Variables, then Redeploy. Local Offline (Free) works right now.';
        els.statusBanner.classList.remove('hidden');
      }
    } catch (_) {
      // Ignore offline/local preview fetch failures
    }
  }

  function autoResizeInput() {
    els.promptInput.style.height = 'auto';
    els.promptInput.style.height = Math.min(els.promptInput.scrollHeight, 140) + 'px';
    updateSendButtonUi();
  }

  function setPendingImage(file) {
    if (!file) return;
    if (!ALLOWED_IMAGE_TYPES.has(file.type)) {
      showToast('Only PNG, JPEG, or WEBP images are supported');
      return;
    }
    if (file.size > MAX_IMAGE_BYTES) {
      showToast('Image must be 4 MB or smaller');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const dataUrl = String(reader.result || '');
      const comma = dataUrl.indexOf(',');
      if (comma < 0) return;
      pendingImage = {
        name: file.name || 'equation.png',
        mimeType: file.type,
        base64: dataUrl.slice(comma + 1),
        dataUrl
      };
      els.imagePreviewThumb.src = dataUrl;
      els.imagePreviewName.textContent = pendingImage.name;
      els.imagePreviewBar.classList.remove('hidden');
      autoResizeInput();
    };
    reader.readAsDataURL(file);
  }

  function clearPendingImage() {
    pendingImage = null;
    els.imagePreviewThumb.removeAttribute('src');
    els.imagePreviewName.textContent = '';
    els.imagePreviewBar.classList.add('hidden');
    els.imageFileInput.value = '';
    autoResizeInput();
  }

  // ---------------- Safe SVG Verified Artifact Renderers (Electric Blue — ZERO GREEN, ZERO innerHTML) ----------------
  function svgEl(tag, attrs, text) {
    const el = document.createElementNS(SVG_NS, tag);
    if (attrs) {
      for (const [k, v] of Object.entries(attrs)) {
        el.setAttribute(k, String(v));
      }
    }
    if (text !== undefined) el.textContent = String(text);
    return el;
  }

  function renderQuantumSvg(artifact) {
    const n = Math.max(1, Math.min(6, artifact.numQubits || 2));
    const gates = Array.isArray(artifact.gates) ? artifact.gates : [];
    const cols = Math.max(1, gates.length);
    const padX = 48;
    const stepX = 56;
    const stepY = 36;
    const padY = 22;
    const width = Math.max(260, padX + cols * stepX + 34);
    const height = padY * 2 + (n - 1) * stepY;

    const svg = svgEl('svg', {
      viewBox: `0 0 ${width} ${height}`,
      width: '100%',
      height: Math.min(230, height + 10),
      role: 'img',
      'aria-label': `${n}-qubit quantum circuit diagram`
    });

    for (let q = 0; q < n; q++) {
      const y = padY + q * stepY;
      svg.appendChild(svgEl('text', { x: 8, y: y + 4, fill: '#9ca6ba', 'font-size': 11, 'font-family': 'Source Code Pro, monospace' }, `q${q}`));
      svg.appendChild(svgEl('line', { x1: 32, y1: y, x2: width - 16, y2: y, stroke: '#1f2c46', 'stroke-width': 1.6 }));
    }

    gates.forEach((g, idx) => {
      const x = padX + idx * stepX + 12;
      const name = String(g.gate || '').toUpperCase();
      const yT = padY + (g.target || 0) * stepY;
      if ((name === 'CNOT' || name === 'CX' || name === 'CZ' || name === 'SWAP') && Number.isInteger(g.control)) {
        const yC = padY + g.control * stepY;
        svg.appendChild(svgEl('line', { x1: x, y1: yC, x2: x, y2: yT, stroke: '#60a5fa', 'stroke-width': 2 }));
        if (name === 'SWAP') {
          for (const yy of [yC, yT]) {
            svg.appendChild(svgEl('line', { x1: x - 6, y1: yy - 6, x2: x + 6, y2: yy + 6, stroke: '#ff4d6d', 'stroke-width': 2 }));
            svg.appendChild(svgEl('line', { x1: x - 6, y1: yy + 6, x2: x + 6, y2: yy - 6, stroke: '#ff4d6d', 'stroke-width': 2 }));
          }
        } else {
          svg.appendChild(svgEl('circle', { cx: x, cy: yC, r: 5, fill: '#60a5fa' }));
          if (name === 'CZ') {
            svg.appendChild(svgEl('circle', { cx: x, cy: yT, r: 5, fill: '#60a5fa' }));
          } else {
            svg.appendChild(svgEl('circle', { cx: x, cy: yT, r: 10, fill: '#07090f', stroke: '#2979ff', 'stroke-width': 2 }));
            svg.appendChild(svgEl('line', { x1: x - 6, y1: yT, x2: x + 6, y2: yT, stroke: '#60a5fa', 'stroke-width': 1.8 }));
            svg.appendChild(svgEl('line', { x1: x, y1: yT - 6, x2: x, y2: yT + 6, stroke: '#60a5fa', 'stroke-width': 1.8 }));
          }
        }
      } else {
        svg.appendChild(svgEl('rect', { x: x - 14, y: yT - 12, width: 28, height: 24, rx: 6, fill: '#0a0c13', stroke: '#60a5fa', 'stroke-width': 1.5 }));
        svg.appendChild(svgEl('text', { x, y: yT + 4, 'text-anchor': 'middle', fill: '#f2f4f8', 'font-size': 11, 'font-weight': 600, 'font-family': 'Source Code Pro, monospace' }, name.slice(0, 3)));
      }
    });
    return svg;
  }

  function renderMathPlotSvg(artifact) {
    const pts = Array.isArray(artifact.points) ? artifact.points : [];
    const width = 420;
    const height = 175;
    const pad = 26;
    const svg = svgEl('svg', { viewBox: `0 0 ${width} ${height}`, width: '100%', height: 175, role: 'img', 'aria-label': `2D plot of ${artifact.expression}` });

    let xMin = pts[0].x, xMax = pts[0].x, yMin = pts[0].y, yMax = pts[0].y;
    for (const p of pts) {
      if (p.x < xMin) xMin = p.x;
      if (p.x > xMax) xMax = p.x;
      if (p.y < yMin) yMin = p.y;
      if (p.y > yMax) yMax = p.y;
    }
    if (Math.abs(xMax - xMin) < 1e-6) { xMin -= 1; xMax += 1; }
    if (Math.abs(yMax - yMin) < 1e-6) { yMin -= 1; yMax += 1; }
    const yPad = (yMax - yMin) * 0.12;
    yMin -= yPad; yMax += yPad;

    const sx = (x) => pad + ((x - xMin) / (xMax - xMin)) * (width - 2 * pad);
    const sy = (y) => height - pad - ((y - yMin) / (yMax - yMin)) * (height - 2 * pad);

    if (yMin <= 0 && yMax >= 0) {
      const y0 = sy(0);
      svg.appendChild(svgEl('line', { x1: pad, y1: y0, x2: width - pad, y2: y0, stroke: '#1f2c46', 'stroke-width': 1 }));
    }
    if (xMin <= 0 && xMax >= 0) {
      const x0 = sx(0);
      svg.appendChild(svgEl('line', { x1: x0, y1: pad, x2: x0, y2: height - pad, stroke: '#1f2c46', 'stroke-width': 1 }));
    }

    const d = pts.map((p, idx) => `${idx === 0 ? 'M' : 'L'} ${sx(p.x).toFixed(2)} ${sy(p.y).toFixed(2)}`).join(' ');
    svg.appendChild(svgEl('path', { d, fill: 'none', stroke: '#60a5fa', 'stroke-width': 2.2, 'stroke-linejoin': 'round' }));
    svg.appendChild(svgEl('text', { x: pad, y: height - 6, fill: '#9ca6ba', 'font-size': 10, 'font-family': 'Source Code Pro, monospace' }, `x ∈ [${xMin.toFixed(1)}, ${xMax.toFixed(1)}]`));
    svg.appendChild(svgEl('text', { x: width - pad, y: 14, 'text-anchor': 'end', fill: '#60a5fa', 'font-size': 10, 'font-family': 'Source Code Pro, monospace' }, `y ∈ [${yMin.toFixed(2)}, ${yMax.toFixed(2)}]`));
    return svg;
  }

  function renderVerifiedArtifactCard(artifact) {
    const card = document.createElement('div');
    card.className = 'artifact-card';

    const head = document.createElement('div');
    head.className = 'artifact-head';
    const title = document.createElement('span');
    title.className = 'artifact-title';
    const badge = document.createElement('span');
    badge.className = 'verified-badge';
    badge.textContent = 'VERIFIED';

    if (artifact.type === 'quantum') {
      title.textContent = `Quantum Circuit (${artifact.numQubits} Qubits)`;
      head.append(title, badge);
      card.appendChild(head);

      const svgWrap = document.createElement('div');
      svgWrap.className = 'artifact-svg-wrap';
      svgWrap.appendChild(renderQuantumSvg(artifact));
      card.appendChild(svgWrap);

      if (artifact.ket) {
        const ket = document.createElement('div');
        ket.className = 'artifact-ket';
        ket.textContent = `|ψ⟩ = ${artifact.ket}`;
        card.appendChild(ket);
      }

      if (Array.isArray(artifact.probabilities) && artifact.probabilities.length) {
        const probList = document.createElement('div');
        probList.className = 'prob-list';
        for (const p of artifact.probabilities.slice(0, 6)) {
          const row = document.createElement('div');
          row.className = 'prob-row';
          const lbl = document.createElement('span');
          lbl.textContent = p.state;
          const track = document.createElement('div');
          track.className = 'prob-track';
          const fill = document.createElement('div');
          fill.className = 'prob-fill';
          const probVal = p.probability !== undefined ? p.probability : p.prob || 0;
          fill.style.width = `${Math.max(2, Math.min(100, probVal * 100)).toFixed(1)}%`;
          track.appendChild(fill);
          const pct = document.createElement('span');
          pct.textContent = `${(probVal * 100).toFixed(1)}%`;
          row.append(lbl, track, pct);
          probList.appendChild(row);
        }
        card.appendChild(probList);
      }

      const stats = document.createElement('div');
      stats.className = 'artifact-stats';
      const sEnt = document.createElement('span');
      sEnt.className = 'stat-chip';
      sEnt.textContent = `Entropy S(ρ₀) = ${artifact.entanglementEntropy ?? 0} ebits`;
      const sNorm = document.createElement('span');
      sNorm.className = 'stat-chip';
      sNorm.textContent = `‖ψ‖² = ${artifact.norm ?? 1}`;
      stats.append(sEnt, sNorm);
      card.appendChild(stats);
    } else if (artifact.type === 'matrix') {
      title.textContent = `${artifact.rows}×${artifact.cols} Matrix Solver`;
      head.append(title, badge);
      card.appendChild(head);

      const stats = document.createElement('div');
      stats.className = 'artifact-stats';
      const addChip = (txt) => {
        const c = document.createElement('span');
        c.className = 'stat-chip';
        c.textContent = txt;
        stats.appendChild(c);
      };
      addChip(`det = ${artifact.determinant}`);
      addChip(`tr = ${artifact.trace}`);
      if (Array.isArray(artifact.eigenvalues) && artifact.eigenvalues.length) {
        addChip(`λ = ${artifact.eigenvalues.join(', ')}`);
      }
      card.appendChild(stats);

      if (Array.isArray(artifact.inverse)) {
        const invLabel = document.createElement('div');
        invLabel.className = 'typing-caption';
        invLabel.style.margin = '10px 0 4px';
        invLabel.textContent = 'Inverse A⁻¹:';
        card.appendChild(invLabel);

        const grid = document.createElement('div');
        grid.className = 'matrix-grid';
        grid.style.gridTemplateColumns = `repeat(${artifact.cols}, auto)`;
        for (const row of artifact.inverse) {
          for (const val of row) {
            const cell = document.createElement('span');
            cell.textContent = String(val);
            grid.appendChild(cell);
          }
        }
        card.appendChild(grid);
      }
    } else if (artifact.type === 'math') {
      title.textContent = `Verified Math: ${artifact.expression}`;
      head.append(title, badge);
      card.appendChild(head);

      if (Array.isArray(artifact.points) && artifact.points.length >= 2) {
        const svgWrap = document.createElement('div');
        svgWrap.className = 'artifact-svg-wrap';
        svgWrap.appendChild(renderMathPlotSvg(artifact));
        card.appendChild(svgWrap);
      }

      const stats = document.createElement('div');
      stats.className = 'artifact-stats';
      const addChip = (txt) => {
        const c = document.createElement('span');
        c.className = 'stat-chip';
        c.textContent = txt;
        stats.appendChild(c);
      };
      if (artifact.value !== null && artifact.value !== undefined) {
        addChip(artifact.hasVariableX ? `f(${artifact.xAt}) = ${artifact.value}` : `= ${artifact.value}`);
      }
      if (artifact.derivative !== null && artifact.derivative !== undefined) {
        addChip(`f'(${artifact.xAt}) ≈ ${artifact.derivative}`);
      }
      if (artifact.integral && artifact.integral.value !== undefined) {
        addChip(`∫[${artifact.integral.a}, ${artifact.integral.b}] ≈ ${artifact.integral.value}`);
      }
      card.appendChild(stats);
    }

    return card;
  }

  // Strictly XSS-safe Markdown renderer (DOM nodes & textContent only)
  function appendInlineNodes(parent, line) {
    const regex = /(\*\*[^*]+\*\*|`[^`]+`)/g;
    let last = 0;
    let match;
    while ((match = regex.exec(line)) !== null) {
      if (match.index > last) parent.appendChild(document.createTextNode(line.slice(last, match.index)));
      const token = match[0];
      if (token.startsWith('**') && token.endsWith('**')) {
        const strong = document.createElement('strong');
        strong.textContent = token.slice(2, -2);
        parent.appendChild(strong);
      } else if (token.startsWith('`') && token.endsWith('`')) {
        const code = document.createElement('code');
        code.className = 'inline-code';
        code.textContent = token.slice(1, -1);
        parent.appendChild(code);
      }
      last = regex.lastIndex;
    }
    if (last < line.length) parent.appendChild(document.createTextNode(line.slice(last)));
  }

  function renderRichMarkdown(container, rawText, showCursor, isOnlineStream) {
    const codeRegex = /```([a-zA-Z0-9_+-]*)\n?([\s\S]*?)```/g;
    let cursor = 0;
    let match;

    const appendProse = (prose) => {
      const lines = prose.split('\n');
      for (const rawLine of lines) {
        const trimmed = rawLine.trimStart();
        if (!trimmed) continue;
        let el;
        if (trimmed.startsWith('### ')) {
          el = document.createElement('h3');
          el.textContent = trimmed.slice(4);
        } else if (trimmed.startsWith('## ')) {
          el = document.createElement('h2');
          el.textContent = trimmed.slice(3);
        } else {
          el = document.createElement('p');
          const clean = trimmed.startsWith('- ') || trimmed.startsWith('* ')
            ? '• ' + trimmed.slice(2)
            : rawLine;
          appendInlineNodes(el, clean);
        }
        container.appendChild(el);
      }
    };

    while ((match = codeRegex.exec(rawText)) !== null) {
      if (match.index > cursor) appendProse(rawText.slice(cursor, match.index).trim());
      const lang = (match[1] || 'code').toLowerCase();
      const code = match[2].replace(/\s+$/, '');

      const block = document.createElement('div');
      block.className = 'code-block';

      const head = document.createElement('div');
      head.className = 'code-head';
      const langSpan = document.createElement('span');
      langSpan.textContent = lang;
      const copyBtn = document.createElement('button');
      copyBtn.className = 'copy-mini';
      copyBtn.type = 'button';
      copyBtn.textContent = 'Copy';
      copyBtn.addEventListener('click', () => copyText(code));
      head.append(langSpan, copyBtn);

      const pre = document.createElement('pre');
      pre.className = 'code-body';
      pre.textContent = code;

      block.append(head, pre);
      container.appendChild(block);
      cursor = codeRegex.lastIndex;
    }

    if (cursor < rawText.length) appendProse(rawText.slice(cursor).trim());

    if (showCursor) {
      const target = container.lastElementChild || container;
      const curSpan = document.createElement('span');
      curSpan.className = 'stream-cursor' + (isOnlineStream ? ' online' : '');
      target.appendChild(curSpan);
    }
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(() => showToast('Copied to clipboard')).catch(() => showToast('Copy failed'));
    }
  }

  // ---------------- Offline Vault Sidebar UI ----------------
  function renderVaultDocs() {
    if (!window.DevOfflineEngine) return;
    const packs = window.DevOfflineEngine.getPackSettings();
    els.packQuantum.checked = packs.quantum;
    els.packPqc.checked = packs.pqc;

    const docs = window.DevOfflineEngine.listVaultDocuments();
    els.vaultDocList.textContent = '';
    if (!docs.length) {
      const hint = document.createElement('div');
      hint.className = 'typing-caption';
      hint.textContent = 'Upload .txt/.md notes for encrypted offline RAG';
      els.vaultDocList.appendChild(hint);
      return;
    }
    for (const d of docs) {
      const row = document.createElement('div');
      row.className = 'vault-doc-item';
      const name = document.createElement('span');
      name.className = 'vault-doc-name';
      name.textContent = (d.encrypted ? '🔒 ' : '') + d.title;
      const del = document.createElement('button');
      del.className = 'session-act-btn';
      del.type = 'button';
      del.setAttribute('aria-label', 'Delete vault note');
      del.textContent = '×';
      del.addEventListener('click', () => {
        window.DevOfflineEngine.deleteVaultDocument(d.id);
        renderVaultDocs();
        showToast('Removed note from vault');
      });
      row.append(name, del);
      els.vaultDocList.appendChild(row);
    }
  }

  // ---------------- Export Modal Dialog ----------------
  function formatTimestamp(ms) {
    if (!ms) return '';
    try {
      return new Date(ms).toISOString().replace('T', ' ').slice(0, 16);
    } catch (_) {
      return '';
    }
  }

  function buildCustomSessionExport(session, format, opts) {
    const msgs = Array.isArray(session.messages) ? session.messages : [];
    const title = session.title || 'Untitled Chat';
    const slug = title.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '').slice(0, 32) || 'dev_chat';

    if (format === 'json') {
      const root = {};
      if (opts.includeMeta) {
        root.app = 'Dev AI';
        root.title = title;
        root.exportedAt = new Date().toISOString();
        root.messageCount = msgs.length;
      }
      root.messages = msgs.map((m) => {
        const entry = { role: m.role, content: m.content || '' };
        if (m.modelLabel) entry.model = m.modelLabel;
        if (opts.includeTimestamps && m.ts) entry.timestamp = new Date(m.ts).toISOString();
        if (m.attachmentName) entry.attachmentName = m.attachmentName;
        if (opts.includeTrace && m.thinkingTrace) entry.thinkingTrace = m.thinkingTrace;
        if (opts.includeArtifacts) {
          if (Array.isArray(m.verifiedArtifacts) && m.verifiedArtifacts.length) entry.verifiedArtifacts = m.verifiedArtifacts;
          if (Array.isArray(m.sources) && m.sources.length) entry.sources = m.sources;
        }
        return entry;
      });
      return { fileName: `${slug}.json`, mime: 'application/json;charset=utf-8', content: JSON.stringify(root, null, 2) };
    }

    if (format === 'txt') {
      const lines = [];
      if (opts.includeMeta) {
        lines.push(`DEV AI — ${title}`);
        lines.push(`Exported: ${formatTimestamp(Date.now())} | Messages: ${msgs.length}`);
        lines.push('='.repeat(48));
        lines.push('');
      }
      for (const m of msgs) {
        const who = m.role === 'user' ? 'YOU' : `DEV AI (${m.modelLabel || 'AI'})`;
        const ts = opts.includeTimestamps && m.ts ? ` [${formatTimestamp(m.ts)}]` : '';
        lines.push(`${who}${ts}:`);
        if (m.attachmentName) lines.push(`[Attachment: ${m.attachmentName}]`);
        if (opts.includeTrace && m.thinkingTrace) {
          lines.push('--- Reasoning Trace ---');
          lines.push(m.thinkingTrace);
          lines.push('-----------------------');
        }
        lines.push(m.content || '');
        if (opts.includeArtifacts && Array.isArray(m.sources) && m.sources.length) {
          lines.push('Sources: ' + m.sources.map((s) => `${s.title} (${s.url})`).join('; '));
        }
        lines.push('');
      }
      return { fileName: `${slug}.txt`, mime: 'text/plain;charset=utf-8', content: lines.join('\n').trim() };
    }

    const lines = [];
    if (opts.includeMeta) {
      lines.push(`# ${title}`);
      lines.push(`_Exported from Dev AI · ${formatTimestamp(Date.now())} · ${msgs.length} messages_`);
      lines.push('');
    }
    for (const m of msgs) {
      const who = m.role === 'user' ? 'You' : `Dev AI · ${m.modelLabel || 'Gemini'}`;
      const ts = opts.includeTimestamps && m.ts ? ` (${formatTimestamp(m.ts)})` : '';
      lines.push(`### ${who}${ts}`);
      if (m.attachmentName) lines.push(`> Attachment: \`${m.attachmentName}\``);
      if (opts.includeTrace && m.thinkingTrace) {
        lines.push('<details><summary>Reasoning Trace</summary>\n\n```text\n' + m.thinkingTrace + '\n```\n</details>\n');
      }
      lines.push(m.content || '');
      if (opts.includeArtifacts) {
        if (Array.isArray(m.verifiedArtifacts) && m.verifiedArtifacts.length) {
          for (const a of m.verifiedArtifacts) {
            if (a.type === 'quantum') lines.push(`> **Verified Quantum State:** \`${a.ket}\` · Entropy \`${a.entanglementEntropy} ebits\``);
            if (a.type === 'matrix') lines.push(`> **Verified Matrix:** det=\`${a.determinant}\`, tr=\`${a.trace}\`, λ=\`${(a.eigenvalues || []).join(', ')}\``);
            if (a.type === 'math') lines.push(`> **Verified Math (\`${a.expression}\`):** value=\`${a.value}\``);
          }
        }
        if (Array.isArray(m.sources) && m.sources.length) {
          lines.push('\n**Sources:**');
          for (const s of m.sources) lines.push(`- [${s.title || s.url}](${s.url})`);
        }
      }
      lines.push('');
    }
    return { fileName: `${slug}.md`, mime: 'text/markdown;charset=utf-8', content: lines.join('\n').trim() };
  }

  function getExportOptions() {
    return {
      includeMeta: els.expOptMeta.checked,
      includeTimestamps: els.expOptTimestamps.checked,
      includeArtifacts: els.expOptArtifacts.checked,
      includeTrace: els.expOptTrace.checked
    };
  }

  function updateExportPreview() {
    const session = sessions.find((s) => s.id === exportTargetSessionId);
    if (!session) return;
    const payload = buildCustomSessionExport(session, exportFormat, getExportOptions());
    els.exportPreview.textContent = payload.content;
    const kb = Math.max(0.1, payload.content.length / 1024).toFixed(1);
    els.exportMetaBadge.textContent = `${payload.fileName} · ${kb} KB`;
  }

  function openExportModal(sessionId) {
    const session = sessions.find((s) => s.id === sessionId);
    if (!session || !session.messages || !session.messages.length) {
      showToast('No messages in this chat to export');
      return;
    }
    exportTargetSessionId = session.id;
    els.exportModalSubtitle.textContent = `${session.title || 'Untitled Chat'} · ${session.messages.length} messages`;
    updateExportPreview();
    els.exportModal.classList.remove('hidden');
  }

  function closeExportModal() {
    els.exportModal.classList.add('hidden');
  }

  // ---------------- Session List & Streaming Message Feed ----------------
  function renderSessionList() {
    const query = (els.historySearch.value || '').trim().toLowerCase();
    els.sessionList.textContent = '';
    const filtered = sessions.filter((s) => {
      if (!query) return true;
      if ((s.title || '').toLowerCase().includes(query)) return true;
      return (s.messages || []).some((m) => (m.content || '').toLowerCase().includes(query));
    });

    if (!filtered.length) {
      const empty = document.createElement('div');
      empty.className = 'typing-caption';
      empty.style.padding = '14px 6px';
      empty.textContent = query ? 'No matching chats' : 'Your conversations appear here';
      els.sessionList.appendChild(empty);
      return;
    }

    for (const session of filtered) {
      const row = document.createElement('div');
      row.className = 'session-item' + (session.id === activeSessionId ? ' active' : '');

      const title = document.createElement('span');
      title.className = 'session-title';
      title.textContent = session.title || 'Untitled Chat';
      title.addEventListener('click', () => {
        activeSessionId = session.id;
        toggleDrawer(false);
        renderAll();
      });

      const expBtn = document.createElement('button');
      expBtn.className = 'session-act-btn';
      expBtn.type = 'button';
      expBtn.setAttribute('aria-label', 'Export chat session');
      expBtn.title = 'Export session';
      expBtn.textContent = '↓';
      expBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        toggleDrawer(false);
        openExportModal(session.id);
      });

      const del = document.createElement('button');
      del.className = 'session-act-btn';
      del.type = 'button';
      del.setAttribute('aria-label', 'Delete chat');
      del.textContent = '×';
      del.addEventListener('click', (e) => {
        e.stopPropagation();
        sessions = sessions.filter((s) => s.id !== session.id);
        if (activeSessionId === session.id) activeSessionId = sessions.length ? sessions[0].id : null;
        saveSessions();
        renderAll();
      });

      row.append(title, expBtn, del);
      els.sessionList.appendChild(row);
    }
  }

  function renderMessages() {
    const session = getActiveSession();
    const msgs = session ? session.messages : [];
    const hasContent = msgs.length > 0 || Boolean(activeStreamingMsg) || Boolean(lastError);

    els.emptyHero.classList.toggle('hidden', hasContent);
    els.messagesFeed.classList.toggle('hidden', !hasContent);
    els.exportChatBtn.classList.toggle('hidden', msgs.length === 0);

    els.messagesFeed.textContent = '';

    const allToRender = activeStreamingMsg ? [...msgs, activeStreamingMsg] : msgs;

    allToRender.forEach((msg, idx) => {
      const isStreamingThis = msg === activeStreamingMsg;
      const row = document.createElement('div');
      row.className = 'msg-row ' + (msg.role === 'user' ? 'user' : 'model');

      if (msg.role === 'user') {
        const bubble = document.createElement('div');
        bubble.className = 'user-bubble';
        if (msg.attachmentName) {
          const badge = document.createElement('div');
          badge.className = 'user-attach-badge';
          badge.textContent = `📎 ${msg.attachmentName}`;
          bubble.appendChild(badge);
        }
        const textNode = document.createElement('div');
        textNode.textContent = msg.content;
        bubble.appendChild(textNode);
        row.appendChild(bubble);
      } else {
        const wrap = document.createElement('div');
        wrap.className = 'ai-wrap';

        // Unboxed ·-separated Metadata Header
        const metaBar = document.createElement('div');
        metaBar.className = 'ai-meta-bar';
        const metaText = document.createElement('span');
        metaText.className = 'ai-meta-text ' + (msg.isLocalOffline ? 'offline' : 'online');
        const label = msg.modelLabel || (msg.isLocalOffline ? 'Local Offline' : 'Gemini 3.5 Flash Lite');
        const latencyPart = msg.latencyMs ? ` · ${(msg.latencyMs / 1000).toFixed(2)}s` : (isStreamingThis ? ' · streaming…' : '');
        const speedPart = msg.tokensPerSec ? ` · ${msg.tokensPerSec} tok/s` : '';
        metaText.textContent = `Dev AI · ${label}${latencyPart}${speedPart}`;
        metaBar.appendChild(metaText);

        if (!isStreamingThis) {
          const actions = document.createElement('div');
          actions.className = 'ai-meta-actions';

          const copyBtn = document.createElement('button');
          copyBtn.className = 'copy-mini';
          copyBtn.type = 'button';
          copyBtn.textContent = 'Copy';
          copyBtn.addEventListener('click', () => copyText(msg.content));
          actions.appendChild(copyBtn);

          // Allow Regenerate on the latest model response
          if (idx === msgs.length - 1 && !isBusy) {
            const regenBtn = document.createElement('button');
            regenBtn.className = 'copy-mini';
            regenBtn.type = 'button';
            regenBtn.textContent = 'Regenerate';
            regenBtn.addEventListener('click', regenerateLastReply);
            actions.appendChild(regenBtn);
          }

          metaBar.appendChild(actions);
        }
        wrap.appendChild(metaBar);

        if (msg.thinkingTrace) {
          const details = document.createElement('details');
          details.className = 'trace-accordion';
          const summary = document.createElement('summary');
          summary.className = 'trace-summary';
          summary.textContent = '▸ Reasoning Trace';
          const pre = document.createElement('pre');
          pre.className = 'trace-body';
          pre.textContent = msg.thinkingTrace;
          details.append(summary, pre);
          wrap.appendChild(details);
        }

        if (Array.isArray(msg.verifiedArtifacts) && msg.verifiedArtifacts.length) {
          const stack = document.createElement('div');
          stack.className = 'artifact-stack';
          for (const art of msg.verifiedArtifacts) {
            stack.appendChild(renderVerifiedArtifactCard(art));
          }
          wrap.appendChild(stack);
        }

        const prose = document.createElement('div');
        prose.className = 'ai-prose';
        renderRichMarkdown(prose, msg.content || '', isStreamingThis, !msg.isLocalOffline);
        wrap.appendChild(prose);

        if (msg.fallbackNote) {
          const note = document.createElement('div');
          note.className = 'fallback-note';
          note.textContent = msg.fallbackNote;
          wrap.appendChild(note);
        }

        if (Array.isArray(msg.sources) && msg.sources.length) {
          const sourcesRow = document.createElement('div');
          sourcesRow.className = 'sources-row';
          for (const src of msg.sources) {
            if (!src || typeof src.url !== 'string' || !/^https?:\/\//i.test(src.url)) continue;
            const a = document.createElement('a');
            a.className = 'source-link';
            a.href = src.url;
            a.target = '_blank';
            a.rel = 'noopener noreferrer';
            a.textContent = src.title || src.url;
            sourcesRow.appendChild(a);
          }
          if (sourcesRow.childNodes.length) wrap.appendChild(sourcesRow);
        }

        row.appendChild(wrap);
      }

      els.messagesFeed.appendChild(row);
    });

    if (lastError && !isBusy) {
      const errRow = document.createElement('div');
      errRow.className = 'msg-row model';
      const errCard = document.createElement('div');
      errCard.className = 'error-card';
      const errText = document.createElement('div');
      errText.className = 'error-text';
      errText.textContent = lastError.message;

      const actions = document.createElement('div');
      actions.className = 'error-actions';
      const dismissBtn = document.createElement('button');
      dismissBtn.type = 'button';
      dismissBtn.className = 'copy-mini';
      dismissBtn.textContent = 'Dismiss';
      dismissBtn.addEventListener('click', () => { lastError = null; renderAll(); });
      actions.appendChild(dismissBtn);

      if (!isUsingLocalOffline()) {
        const switchOfflineBtn = document.createElement('button');
        switchOfflineBtn.type = 'button';
        switchOfflineBtn.className = 'offline-switch-mini';
        switchOfflineBtn.textContent = 'Switch to Local Offline';
        const promptToCarry = lastError.retryPrompt;
        switchOfflineBtn.addEventListener('click', () => {
          engineMode = 'OFFLINE';
          lastError = null;
          updateModeUi();
          if (promptToCarry) sendPrompt(promptToCarry, undefined, true);
        });
        actions.appendChild(switchOfflineBtn);
      }

      if (lastError.retryPrompt) {
        const retryBtn = document.createElement('button');
        retryBtn.type = 'button';
        retryBtn.className = 'retry-mini';
        retryBtn.textContent = 'Retry';
        const promptToRetry = lastError.retryPrompt;
        retryBtn.addEventListener('click', () => {
          lastError = null;
          sendPrompt(promptToRetry, undefined, true);
        });
        actions.appendChild(retryBtn);
      }

      errCard.append(errText, actions);
      errRow.appendChild(errCard);
      els.messagesFeed.appendChild(errRow);
    }

    els.messagesFeed.scrollTop = els.messagesFeed.scrollHeight;
  }

  function renderAll() {
    renderSessionList();
    renderVaultDocs();
    renderMessages();
    autoResizeInput();
  }

  function stopActiveGeneration() {
    if (!isBusy) return;
    if (activeAbortController) {
      activeAbortController.abort();
      activeAbortController = null;
    }
    if (neural.worker && neural.activeRequestId) {
      neural.worker.postMessage({ type: 'abort', requestId: neural.activeRequestId });
    }
  }

  function regenerateLastReply() {
    if (isBusy) return;
    const session = getActiveSession();
    if (!session || session.messages.length < 2) return;
    const last = session.messages[session.messages.length - 1];
    const prevUser = session.messages[session.messages.length - 2];
    if (last.role !== 'model' || prevUser.role !== 'user') return;
    session.messages.pop();
    saveSessions();
    sendPrompt(prevUser.content, undefined, true);
  }

  async function streamOnlineSse({ body, onMeta, onDelta, onThought, onArtifact, onSource, onDone, signal }) {
    const response = await fetch('/api/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...body, stream: true }),
      signal
    });

    const contentType = response.headers.get('content-type') || '';
    if (!response.ok || contentType.includes('application/json')) {
      const data = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(data.error || `Request failed (${response.status})`);
      if (data.thinkingTrace) onThought(data.thinkingTrace);
      for (const a of data.verifiedArtifacts || []) onArtifact(a);
      for (const s of data.sources || []) onSource(s);
      if (data.text) onDelta(data.text);
      onDone({
        modelLabel: data.modelLabel || 'Gemini',
        latencyMs: data.latencyMs || 0,
        usedFallback: Boolean(data.usedFallback),
        fallbackNote: data.fallbackNote || null
      });
      return;
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    let eventName = 'message';
    let doneMeta = null;

    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const blocks = buffer.split('\n\n');
      buffer = blocks.pop() || '';

      for (const block of blocks) {
        const lines = block.split('\n');
        eventName = 'message';
        const dataLines = [];
        for (const line of lines) {
          if (line.startsWith('event:')) eventName = line.slice(6).trim();
          else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim());
        }
        if (!dataLines.length) continue;
        let payload;
        try {
          payload = JSON.parse(dataLines.join('\n'));
        } catch (_) {
          continue;
        }
        if (eventName === 'meta') onMeta(payload);
        else if (eventName === 'delta' && payload.text) onDelta(payload.text);
        else if (eventName === 'thought' && payload.text) onThought(payload.text);
        else if (eventName === 'artifact') onArtifact(payload);
        else if (eventName === 'source') onSource(payload);
        else if (eventName === 'done') { doneMeta = payload; onDone(payload); }
        else if (eventName === 'error') throw new Error(payload.error || 'Online AI request failed');
      }
    }

    if (!doneMeta) onDone({});
  }

  async function sendPrompt(overridePrompt, overrideDomain, skipAppendUser) {
    if (isBusy) return;
    if (overrideDomain) els.domainSelect.value = overrideDomain;
    const rawText = (overridePrompt !== undefined ? overridePrompt : els.promptInput.value).trim();
    const attached = pendingImage ? { ...pendingImage } : null;
    if (!rawText && !attached) return;

    const text = rawText || 'Solve and explain the attached equation or diagram precisely.';

    let session = getActiveSession();
    if (!session) {
      session = {
        id: 'chat_' + Date.now(),
        title: text.replace(/\s+/g, ' ').slice(0, 42),
        updatedAt: Date.now(),
        messages: []
      };
      sessions.unshift(session);
      activeSessionId = session.id;
    }

    const historyForModel = session.messages.slice(-20).map((m) => ({
      role: m.role,
      content: m.content
    }));

    if (!skipAppendUser) {
      session.messages.push({
        role: 'user',
        content: text,
        attachmentName: attached ? attached.name : null,
        ts: Date.now()
      });
      session.updatedAt = Date.now();
      saveSessions();
    }

    els.promptInput.value = '';
    clearPendingImage();
    lastError = null;
    isBusy = true;

    const startedAt = Date.now();
    const localMode = isUsingLocalOffline();

    activeStreamingMsg = {
      role: 'model',
      content: '',
      thinkingTrace: '',
      verifiedArtifacts: [],
      sources: [],
      modelLabel: localMode
        ? (neural.state === 'ready' ? `Local Qwen2.5 Neural (${neural.backend.toUpperCase()})` : 'Local Offline')
        : 'Routing…',
      isLocalOffline: localMode,
      fallbackNote: null,
      latencyMs: 0,
      ts: Date.now()
    };

    renderAll();

    try {
      if (localMode) {
        if (!window.DevOfflineEngine) throw new Error('Offline engine is still initializing');

        // 1. Check deterministic exact solver first (quantum circuits, matrices, calculus/plots)
        const deterministic = window.DevOfflineEngine.tryDeterministicSolve(text);
        if (deterministic) {
          activeStreamingMsg.content = deterministic.text;
          activeStreamingMsg.thinkingTrace = deterministic.thinkingTrace || '';
          activeStreamingMsg.verifiedArtifacts = deterministic.verifiedArtifacts || [];
          activeStreamingMsg.modelLabel = deterministic.modelLabel || 'Local Verified Engine';
          activeStreamingMsg.latencyMs = Date.now() - startedAt;
        } else if (neural.state === 'ready') {
          // 2. Real in-browser Qwen2.5-0.5B Neural Web Worker streaming + encrypted BM25 RAG!
          const hits = await window.DevOfflineEngine.searchLocalVault(text, 2);
          const ragContext = hits.map((h) => `[${h.sourceTitle}]: ${h.text}`).join('\n');
          if (hits.length) {
            activeStreamingMsg.thinkingTrace = `Injected ${hits.length} encrypted local RAG excerpt(s) into Qwen2.5 context.`;
          }
          const messagesForWorker = [
            ...historyForModel.slice(-14),
            { role: 'user', content: text }
          ];
          const genRes = await generateWithNeuralWorker({
            messages: messagesForWorker,
            ragContext,
            onToken: (tok) => {
              if (!activeStreamingMsg) return;
              activeStreamingMsg.content += tok;
              renderMessages();
            }
          });
          activeStreamingMsg.content = activeStreamingMsg.content.trim() || genRes.text || '(Stopped)';
          activeStreamingMsg.modelLabel = `Local Qwen2.5 Neural (${(genRes.backend || neural.backend).toUpperCase()})`;
          activeStreamingMsg.latencyMs = genRes.latencyMs || (Date.now() - startedAt);
          if (genRes.tokensPerSec) activeStreamingMsg.tokensPerSec = genRes.tokensPerSec;
        } else {
          // 3. Instant fallback before Qwen2.5 weights are downloaded (casual greetings + BM25 RAG)
          const res = await window.DevOfflineEngine.solveOffline(text, els.domainSelect.value, toneMode);
          activeStreamingMsg.content = res.text;
          activeStreamingMsg.thinkingTrace = res.thinkingTrace || '';
          activeStreamingMsg.verifiedArtifacts = res.verifiedArtifacts || [];
          activeStreamingMsg.modelLabel = res.modelLabel || 'Local Offline';
          activeStreamingMsg.latencyMs = Date.now() - startedAt;
        }
      } else {
        activeAbortController = new AbortController();
        const body = {
          prompt: text,
          history: historyForModel,
          domain: els.domainSelect.value,
          reasoningLevel: els.depthSelect.value,
          toneMode,
          webSearch
        };
        if (attached) {
          body.imageAttachment = { mimeType: attached.mimeType, data: attached.base64 };
        }

        await streamOnlineSse({
          body,
          signal: activeAbortController.signal,
          onMeta: (m) => {
            if (!activeStreamingMsg) return;
            if (m.modelLabel) activeStreamingMsg.modelLabel = m.modelLabel;
            renderMessages();
          },
          onDelta: (delta) => {
            if (!activeStreamingMsg) return;
            activeStreamingMsg.content += delta;
            renderMessages();
          },
          onThought: (t) => {
            if (!activeStreamingMsg) return;
            activeStreamingMsg.thinkingTrace = activeStreamingMsg.thinkingTrace
              ? activeStreamingMsg.thinkingTrace + t
              : t;
            renderMessages();
          },
          onArtifact: (art) => {
            if (!activeStreamingMsg) return;
            activeStreamingMsg.verifiedArtifacts.push(art);
            renderMessages();
          },
          onSource: (src) => {
            if (!activeStreamingMsg) return;
            activeStreamingMsg.sources.push(src);
            renderMessages();
          },
          onDone: (doneMeta) => {
            if (!activeStreamingMsg) return;
            if (doneMeta.modelLabel) activeStreamingMsg.modelLabel = doneMeta.modelLabel;
            activeStreamingMsg.usedFallback = Boolean(doneMeta.usedFallback);
            activeStreamingMsg.fallbackNote = doneMeta.fallbackNote || null;
            activeStreamingMsg.latencyMs = doneMeta.latencyMs || (Date.now() - startedAt);
          }
        });
      }

      if (activeStreamingMsg && activeStreamingMsg.content.trim()) {
        session.messages.push({ ...activeStreamingMsg, ts: Date.now() });
        session.updatedAt = Date.now();
        saveSessions();
      }
    } catch (err) {
      if (err && err.name === 'AbortError') {
        if (activeStreamingMsg && activeStreamingMsg.content.trim()) {
          activeStreamingMsg.latencyMs = Date.now() - startedAt;
          session.messages.push({ ...activeStreamingMsg, ts: Date.now() });
          saveSessions();
        }
        showToast('Stopped');
      } else {
        const msg = (err && err.message) || 'Could not reach Dev AI. Tap Retry or switch to Local Offline.';
        lastError = { message: msg, retryPrompt: text };
      }
    } finally {
      activeAbortController = null;
      activeStreamingMsg = null;
      isBusy = false;
      renderAll();
    }
  }

  function downloadFile(filename, mime, content) {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    showToast('Exported ' + filename);
  }

  function startVoiceDictation() {
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) return showToast('Voice dictation is not supported in this browser');
    if (recognition) {
      recognition.stop();
      recognition = null;
      els.micBtn.classList.remove('recording');
      return;
    }
    recognition = new SpeechRec();
    recognition.lang = navigator.language || 'en-US';
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;
    els.micBtn.classList.add('recording');
    recognition.onresult = (event) => {
      const transcript = event.results && event.results[0] && event.results[0][0]
        ? event.results[0][0].transcript.trim()
        : '';
      if (transcript) {
        const cur = els.promptInput.value.trimEnd();
        els.promptInput.value = cur ? cur + ' ' + transcript : transcript;
        autoResizeInput();
      }
    };
    recognition.onerror = () => showToast('Voice input stopped');
    recognition.onend = () => {
      recognition = null;
      els.micBtn.classList.remove('recording');
    };
    recognition.start();
  }

  // PWA install wiring
  const isStandalone = window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true;
  if (isStandalone) els.installBtn.classList.add('hidden');

  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    deferredInstallPrompt = e;
    els.installBtn.classList.remove('hidden');
  });

  window.addEventListener('appinstalled', () => {
    deferredInstallPrompt = null;
    els.installBtn.classList.add('hidden');
    showToast('Dev AI installed!');
  });

  els.installBtn.addEventListener('click', async () => {
    if (deferredInstallPrompt) {
      deferredInstallPrompt.prompt();
      await deferredInstallPrompt.userChoice;
      deferredInstallPrompt = null;
      return;
    }
    const isIos = /iphone|ipad|ipod/i.test(navigator.userAgent);
    els.installModalText.textContent = isIos
      ? 'On iPhone/iPad Safari: tap Share at the bottom of your screen, then choose "Add to Home Screen".'
      : 'Open your browser menu (⋮) and tap "Install app" or "Add to Home screen" to install Dev AI for free.';
    els.installModal.classList.remove('hidden');
  });
  els.installModalClose.addEventListener('click', () => els.installModal.classList.add('hidden'));

  // Engine mode switcher
  els.modeOnlineBtn.addEventListener('click', () => {
    engineMode = 'ONLINE';
    updateModeUi();
  });
  els.modeOfflineBtn.addEventListener('click', () => {
    engineMode = 'OFFLINE';
    updateModeUi();
  });

  // Offline Neural loader + Telemetry Dashboard buttons
  els.neuralLoadBtn.addEventListener('click', loadLocalNeuralModel);
  els.neuralUnloadBtn.addEventListener('click', unloadLocalNeuralModel);
  els.neuralMetricsBtn.addEventListener('click', openMetricsModal);
  els.neuralLiveChip.addEventListener('click', openMetricsModal);
  els.metricsModalClose.addEventListener('click', closeMetricsModal);
  els.metricsDoneBtn.addEventListener('click', closeMetricsModal);
  els.metricsRefreshBtn.addEventListener('click', refreshTelemetrySnapshot);
  els.metricsModal.addEventListener('click', (e) => {
    if (e.target === els.metricsModal) closeMetricsModal();
  });
  els.metricsClearBtn.addEventListener('click', () => {
    neural.runs = [];
    saveNeuralRuns([]);
    renderNeuralBar();
    renderMetricsDashboard();
    showToast('Cleared inference metrics history');
  });
  els.metricsToggleModelBtn.addEventListener('click', () => {
    if (neural.state === 'ready') unloadLocalNeuralModel();
    else loadLocalNeuralModel();
  });

  // Casual vs Hyper-Focus toggle
  els.toneToggleBtn.addEventListener('click', () => {
    toneMode = toneMode === 'CASUAL' ? 'HYPER_FOCUS' : 'CASUAL';
    els.toneToggleBtn.textContent = toneMode === 'CASUAL' ? 'Casual' : 'Hyper-Focus';
    els.toneToggleBtn.classList.toggle('casual', toneMode === 'CASUAL');
    els.toneToggleBtn.classList.toggle('hyper', toneMode === 'HYPER_FOCUS');
  });

  // Drawer & chat controls
  els.openDrawerBtn.addEventListener('click', () => toggleDrawer(true));
  els.closeDrawerBtn.addEventListener('click', () => toggleDrawer(false));
  els.backdrop.addEventListener('click', () => toggleDrawer(false));

  const startNewChat = () => {
    stopActiveGeneration();
    activeSessionId = null;
    lastError = null;
    els.promptInput.value = '';
    clearPendingImage();
    toggleDrawer(false);
    renderAll();
    els.promptInput.focus();
  };
  els.drawerNewChatBtn.addEventListener('click', startNewChat);
  els.headerNewChatBtn.addEventListener('click', startNewChat);
  els.historySearch.addEventListener('input', renderSessionList);

  // Vault controls
  els.vaultUploadBtn.addEventListener('click', () => els.vaultFileInput.click());
  els.vaultFileInput.addEventListener('change', async () => {
    const file = els.vaultFileInput.files && els.vaultFileInput.files[0];
    els.vaultFileInput.value = '';
    if (!file || !window.DevOfflineEngine) return;
    try {
      const text = await file.text();
      await window.DevOfflineEngine.addVaultDocument(file.name, text);
      renderVaultDocs();
      showToast(`Encrypted & indexed "${file.name}"`);
    } catch (err) {
      showToast((err && err.message) || 'Could not add note');
    }
  });
  els.packQuantum.addEventListener('change', () => {
    if (window.DevOfflineEngine) window.DevOfflineEngine.setPackEnabled('quantum', els.packQuantum.checked);
  });
  els.packPqc.addEventListener('change', () => {
    if (window.DevOfflineEngine) window.DevOfflineEngine.setPackEnabled('pqc', els.packPqc.checked);
  });

  // Export Modal wiring
  els.exportChatBtn.addEventListener('click', () => {
    if (activeSessionId) openExportModal(activeSessionId);
  });
  els.exportModalClose.addEventListener('click', closeExportModal);
  els.exportModal.addEventListener('click', (e) => {
    if (e.target === els.exportModal) closeExportModal();
  });
  window.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      if (!els.exportModal.classList.contains('hidden')) closeExportModal();
      if (isMetricsModalOpen()) closeMetricsModal();
    }
  });

  els.exportFormatGroup.querySelectorAll('.format-seg').forEach((btn) => {
    btn.addEventListener('click', () => {
      exportFormat = btn.dataset.format || 'md';
      els.exportFormatGroup.querySelectorAll('.format-seg').forEach((b) => b.classList.toggle('active', b === btn));
      updateExportPreview();
    });
  });

  [els.expOptMeta, els.expOptTimestamps, els.expOptArtifacts, els.expOptTrace].forEach((cb) => {
    cb.addEventListener('change', updateExportPreview);
  });

  els.exportCopyBtn.addEventListener('click', () => {
    const session = sessions.find((s) => s.id === exportTargetSessionId);
    if (!session) return;
    copyText(buildCustomSessionExport(session, exportFormat, getExportOptions()).content);
  });

  els.exportDownloadBtn.addEventListener('click', () => {
    const session = sessions.find((s) => s.id === exportTargetSessionId);
    if (!session) return;
    const payload = buildCustomSessionExport(session, exportFormat, getExportOptions());
    downloadFile(payload.fileName, payload.mime, payload.content);
    closeExportModal();
  });

  els.exportAllMdBtn.addEventListener('click', () => {
    if (!sessions.length) return showToast('No chats to export');
    const opts = { includeMeta: true, includeTimestamps: true, includeArtifacts: true, includeTrace: false };
    const content = sessions.map((s) => buildCustomSessionExport(s, 'md', opts).content).join('\n\n---\n\n');
    downloadFile('dev_ai_history.md', 'text/markdown;charset=utf-8', content);
  });

  els.exportAllJsonBtn.addEventListener('click', () => {
    if (!sessions.length) return showToast('No chats to export');
    downloadFile('dev_ai_history.json', 'application/json;charset=utf-8', JSON.stringify({ app: 'Dev AI', sessions }, null, 2));
  });

  els.clearAllBtn.addEventListener('click', () => {
    if (!sessions.length) return;
    sessions = [];
    activeSessionId = null;
    saveSessions();
    toggleDrawer(false);
    renderAll();
    showToast('All chats cleared');
  });

  // Image attachment + paste + drag-and-drop
  els.attachImgBtn.addEventListener('click', () => els.imageFileInput.click());
  els.imageFileInput.addEventListener('change', () => {
    const f = els.imageFileInput.files && els.imageFileInput.files[0];
    if (f) setPendingImage(f);
  });
  els.imagePreviewRemove.addEventListener('click', clearPendingImage);

  els.promptInput.addEventListener('paste', (e) => {
    const items = e.clipboardData && e.clipboardData.items;
    if (!items) return;
    for (const item of items) {
      if (item.type && item.type.startsWith('image/')) {
        const f = item.getAsFile();
        if (f) { setPendingImage(f); e.preventDefault(); break; }
      }
    }
  });

  els.composer.addEventListener('dragover', (e) => { e.preventDefault(); });
  els.composer.addEventListener('drop', (e) => {
    e.preventDefault();
    const f = e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files[0];
    if (f && f.type && f.type.startsWith('image/')) setPendingImage(f);
  });

  els.pillWeb.addEventListener('click', () => {
    webSearch = !webSearch;
    els.pillWeb.classList.toggle('active', webSearch);
  });

  els.promptInput.addEventListener('input', autoResizeInput);
  els.promptInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      if (!isBusy) sendPrompt();
    }
  });
  els.sendBtn.addEventListener('click', () => {
    if (isBusy) stopActiveGeneration();
    else sendPrompt();
  });
  els.micBtn.addEventListener('click', startVoiceDictation);

  window.addEventListener('online', updateModeUi);
  window.addEventListener('offline', updateModeUi);

  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/sw.js').catch(() => {});
    });
  }

  updateModeUi();
  checkBackendHealth();
  renderAll();
})();
