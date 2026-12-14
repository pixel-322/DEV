(() => {
  const STORAGE_KEY = 'dev_ai_obsidian_sessions_v1';

  const els = {
    sidebar: document.getElementById('sidebar'),
    backdrop: document.getElementById('drawer-backdrop'),
    openDrawerBtn: document.getElementById('open-drawer-btn'),
    closeDrawerBtn: document.getElementById('close-drawer-btn'),
    drawerNewChatBtn: document.getElementById('drawer-new-chat-btn'),
    headerNewChatBtn: document.getElementById('header-new-chat-btn'),
    historySearch: document.getElementById('history-search'),
    sessionList: document.getElementById('session-list'),
    exportAllMdBtn: document.getElementById('export-all-md-btn'),
    exportAllJsonBtn: document.getElementById('export-all-json-btn'),
    exportChatBtn: document.getElementById('export-chat-btn'),
    clearAllBtn: document.getElementById('clear-all-btn'),
    statusDot: document.getElementById('status-dot'),
    statusBanner: document.getElementById('status-banner'),
    emptyHero: document.getElementById('empty-hero'),
    messagesFeed: document.getElementById('messages-feed'),
    promptInput: document.getElementById('prompt-input'),
    sendBtn: document.getElementById('send-btn'),
    micBtn: document.getElementById('mic-btn'),
    pillDeepThink: document.getElementById('pill-deep-think'),
    pillWeb: document.getElementById('pill-web'),
    domainSelect: document.getElementById('domain-select'),
    installBtn: document.getElementById('install-app-btn'),
    installModal: document.getElementById('install-modal'),
    installModalText: document.getElementById('install-modal-text'),
    installModalClose: document.getElementById('install-modal-close'),
    toast: document.getElementById('toast')
  };

  let sessions = loadSessions();
  let activeSessionId = sessions.length ? sessions[0].id : null;
  let deepThink = false;
  let webSearch = false;
  let isBusy = false;
  let lastError = null;
  let deferredInstallPrompt = null;
  let toastTimer = null;
  let recognition = null;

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

  function updateOnlineUi() {
    const online = navigator.onLine;
    els.statusDot.classList.toggle('online', online);
    els.statusDot.classList.toggle('offline', !online);
    if (!online) {
      els.statusBanner.textContent = 'Offline — saved chats and exports work locally. Reconnect to chat with Dev AI.';
      els.statusBanner.classList.remove('hidden');
    } else if (els.statusBanner.dataset.mode !== 'setup') {
      els.statusBanner.classList.add('hidden');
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
          'One-time Vercel setup: add a free GEMINI_API_KEY (from aistudio.google.com/apikey) in Vercel → Settings → Environment Variables, then click Redeploy.';
        els.statusBanner.classList.remove('hidden');
      }
    } catch (_) {
      // Ignore offline/local preview fetch failures
    }
  }

  function autoResizeInput() {
    els.promptInput.style.height = 'auto';
    els.promptInput.style.height = Math.min(els.promptInput.scrollHeight, 140) + 'px';
    els.sendBtn.disabled = isBusy || !els.promptInput.value.trim();
  }

  // Strictly XSS-safe Markdown renderer using DOM nodes & textContent only
  function appendInlineNodes(parent, line) {
    const regex = /(\*\*[^*]+\*\*|`[^`]+`)/g;
    let last = 0;
    let match;
    while ((match = regex.exec(line)) !== null) {
      if (match.index > last) {
        parent.appendChild(document.createTextNode(line.slice(last, match.index)));
      }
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
    if (last < line.length) {
      parent.appendChild(document.createTextNode(line.slice(last)));
    }
  }

  function renderRichMarkdown(container, rawText) {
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
      if (match.index > cursor) {
        appendProse(rawText.slice(cursor, match.index).trim());
      }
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
      head.appendChild(langSpan);
      head.appendChild(copyBtn);

      const pre = document.createElement('pre');
      pre.className = 'code-body';
      pre.textContent = code;

      block.appendChild(head);
      block.appendChild(pre);
      container.appendChild(block);
      cursor = codeRegex.lastIndex;
    }

    if (cursor < rawText.length) {
      appendProse(rawText.slice(cursor).trim());
    }
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(() => showToast('Copied to clipboard')).catch(() => showToast('Copy failed'));
    }
  }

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
      empty.style.padding = '16px 8px';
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

      const del = document.createElement('button');
      del.className = 'session-del';
      del.type = 'button';
      del.setAttribute('aria-label', 'Delete chat');
      del.textContent = '×';
      del.addEventListener('click', (e) => {
        e.stopPropagation();
        sessions = sessions.filter((s) => s.id !== session.id);
        if (activeSessionId === session.id) {
          activeSessionId = sessions.length ? sessions[0].id : null;
        }
        saveSessions();
        renderAll();
      });

      row.appendChild(title);
      row.appendChild(del);
      els.sessionList.appendChild(row);
    }
  }

  function renderMessages() {
    const session = getActiveSession();
    const msgs = session ? session.messages : [];
    const hasContent = msgs.length > 0 || isBusy || Boolean(lastError);

    els.emptyHero.classList.toggle('hidden', hasContent);
    els.messagesFeed.classList.toggle('hidden', !hasContent);
    els.exportChatBtn.classList.toggle('hidden', msgs.length === 0);

    els.messagesFeed.textContent = '';

    for (const msg of msgs) {
      const row = document.createElement('div');
      row.className = 'msg-row ' + (msg.role === 'user' ? 'user' : 'model');

      if (msg.role === 'user') {
        const bubble = document.createElement('div');
        bubble.className = 'user-bubble surface-25d';
        bubble.textContent = msg.content;
        row.appendChild(bubble);
      } else {
        const wrap = document.createElement('div');
        wrap.className = 'ai-wrap';

        const header = document.createElement('div');
        header.className = 'ai-header';

        const avWrap = document.createElement('span');
        avWrap.className = 'ai-avatar-wrap';
        const img = document.createElement('img');
        img.src = '/icon-192.png';
        img.alt = 'Dev AI';
        img.className = 'ai-avatar';
        avWrap.appendChild(img);

        const label = document.createElement('span');
        label.className = 'ai-label';
        label.textContent = msg.usedFallback ? 'Dev AI • Fast' : 'Dev AI';

        const copyBtn = document.createElement('button');
        copyBtn.className = 'copy-mini';
        copyBtn.type = 'button';
        copyBtn.textContent = 'Copy';
        copyBtn.addEventListener('click', () => copyText(msg.content));

        header.appendChild(avWrap);
        header.appendChild(label);
        header.appendChild(copyBtn);

        const card = document.createElement('div');
        card.className = 'ai-card surface-25d';
        renderRichMarkdown(card, msg.content);

        wrap.appendChild(header);
        wrap.appendChild(card);

        if (Array.isArray(msg.sources) && msg.sources.length) {
          const sourcesRow = document.createElement('div');
          sourcesRow.className = 'sources-row';
          for (const src of msg.sources) {
            if (!src || typeof src.url !== 'string' || !/^https?:\/\//i.test(src.url)) continue;
            const a = document.createElement('a');
            a.className = 'source-chip';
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
    }

    if (isBusy) {
      const row = document.createElement('div');
      row.className = 'msg-row model thinking';
      const wrap = document.createElement('div');
      wrap.className = 'ai-wrap';

      const header = document.createElement('div');
      header.className = 'ai-header';
      const avWrap = document.createElement('span');
      avWrap.className = 'ai-avatar-wrap';
      const img = document.createElement('img');
      img.src = '/icon-192.png';
      img.alt = 'Dev AI thinking';
      img.className = 'ai-avatar';
      avWrap.appendChild(img);

      const label = document.createElement('span');
      label.className = 'ai-label';
      label.style.color = 'var(--primary)';
      label.textContent = 'Thinking…';

      header.appendChild(avWrap);
      header.appendChild(label);

      const card = document.createElement('div');
      card.className = 'ai-card surface-25d';
      const typingRow = document.createElement('div');
      typingRow.className = 'typing-row';
      for (let i = 0; i < 3; i++) {
        const orb = document.createElement('span');
        orb.className = 'glow-orb';
        typingRow.appendChild(orb);
      }
      const cap = document.createElement('span');
      cap.className = 'typing-caption';
      cap.textContent = 'Composing precise answer';
      typingRow.appendChild(cap);
      card.appendChild(typingRow);

      wrap.appendChild(header);
      wrap.appendChild(card);
      row.appendChild(wrap);
      els.messagesFeed.appendChild(row);
    }

    if (lastError && !isBusy) {
      const errRow = document.createElement('div');
      errRow.className = 'msg-row model';
      const errCard = document.createElement('div');
      errCard.className = 'error-card surface-25d';

      const errText = document.createElement('div');
      errText.className = 'error-text';
      errText.textContent = lastError.message;

      const actions = document.createElement('div');
      actions.className = 'error-actions';

      const dismissBtn = document.createElement('button');
      dismissBtn.type = 'button';
      dismissBtn.className = 'copy-mini';
      dismissBtn.textContent = 'Dismiss';
      dismissBtn.addEventListener('click', () => {
        lastError = null;
        renderAll();
      });

      actions.appendChild(dismissBtn);

      if (lastError.retryPrompt) {
        const retryBtn = document.createElement('button');
        retryBtn.type = 'button';
        retryBtn.className = 'retry-mini';
        retryBtn.textContent = 'Retry';
        const promptToRetry = lastError.retryPrompt;
        retryBtn.addEventListener('click', () => {
          lastError = null;
          sendPrompt(promptToRetry);
        });
        actions.appendChild(retryBtn);
      }

      errCard.appendChild(errText);
      errCard.appendChild(actions);
      errRow.appendChild(errCard);
      els.messagesFeed.appendChild(errRow);
    }

    els.messagesFeed.scrollTop = els.messagesFeed.scrollHeight;
  }

  function renderAll() {
    renderSessionList();
    renderMessages();
    autoResizeInput();
  }

  async function sendPrompt(overridePrompt, overrideDomain) {
    if (isBusy) return;
    if (overrideDomain) els.domainSelect.value = overrideDomain;
    const text = (overridePrompt !== undefined ? overridePrompt : els.promptInput.value).trim();
    if (!text) return;

    if (!navigator.onLine) {
      if (overridePrompt !== undefined) {
        els.promptInput.value = text;
        autoResizeInput();
      }
      showToast('Offline — draft saved. Reconnect to send.');
      return;
    }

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

    const historyForApi = session.messages.slice(-18).map((m) => ({
      role: m.role,
      content: m.content
    }));

    session.messages.push({ role: 'user', content: text, ts: Date.now() });
    session.updatedAt = Date.now();
    saveSessions();

    els.promptInput.value = '';
    lastError = null;
    isBusy = true;
    renderAll();

    try {
      const response = await fetch('/api/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          prompt: text,
          history: historyForApi,
          domain: els.domainSelect.value,
          deepThink,
          webSearch
        })
      });

      const data = await response.json().catch(() => ({}));
      if (!response.ok || !data.text) {
        throw new Error(data.error || `Request failed (${response.status})`);
      }

      session.messages.push({
        role: 'model',
        content: data.text,
        sources: Array.isArray(data.sources) ? data.sources : [],
        usedFallback: Boolean(data.usedFallback),
        ts: Date.now()
      });
      session.updatedAt = Date.now();
      saveSessions();
    } catch (err) {
      const msg = (err && err.message) || 'Could not reach Dev AI';
      lastError = { message: msg, retryPrompt: text };
      showToast(msg);
    } finally {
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

  function formatSessionMarkdown(session) {
    const lines = [`# ${session.title || 'Untitled Chat'}`, ''];
    for (const m of session.messages || []) {
      lines.push(`### ${m.role === 'user' ? 'You' : 'Dev AI'}`);
      lines.push(m.content || '');
      lines.push('');
    }
    return lines.join('\n').trim();
  }

  function startVoiceDictation() {
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) {
      showToast('Voice dictation is not supported in this browser');
      return;
    }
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

  // PWA install prompt wiring
  const isStandalone = window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true;
  if (isStandalone) {
    els.installBtn.classList.add('hidden');
  }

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
      ? 'On iPhone/iPad Safari: tap the Share button at the bottom of your screen, then choose "Add to Home Screen".'
      : 'Open your browser menu (⋮) and tap "Install app" or "Add to Home screen" to install Dev AI for free.';
    els.installModal.classList.remove('hidden');
  });

  els.installModalClose.addEventListener('click', () => els.installModal.classList.add('hidden'));

  // Event listeners
  els.openDrawerBtn.addEventListener('click', () => toggleDrawer(true));
  els.closeDrawerBtn.addEventListener('click', () => toggleDrawer(false));
  els.backdrop.addEventListener('click', () => toggleDrawer(false));

  const startNewChat = () => {
    activeSessionId = null;
    els.promptInput.value = '';
    toggleDrawer(false);
    renderAll();
    els.promptInput.focus();
  };
  els.drawerNewChatBtn.addEventListener('click', startNewChat);
  els.headerNewChatBtn.addEventListener('click', startNewChat);

  els.historySearch.addEventListener('input', renderSessionList);

  els.exportChatBtn.addEventListener('click', () => {
    const s = getActiveSession();
    if (!s || !s.messages.length) return;
    const slug = (s.title || 'dev_chat').toLowerCase().replace(/[^a-z0-9]+/g, '_').slice(0, 32) || 'dev_chat';
    downloadFile(slug + '.md', 'text/markdown;charset=utf-8', formatSessionMarkdown(s));
  });

  els.exportAllMdBtn.addEventListener('click', () => {
    if (!sessions.length) return showToast('No chats to export');
    const content = sessions.map(formatSessionMarkdown).join('\n\n---\n\n');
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

  els.pillDeepThink.addEventListener('click', () => {
    deepThink = !deepThink;
    els.pillDeepThink.classList.toggle('active', deepThink);
  });

  els.pillWeb.addEventListener('click', () => {
    webSearch = !webSearch;
    els.pillWeb.classList.toggle('active', webSearch);
  });

  els.promptInput.addEventListener('input', autoResizeInput);
  els.promptInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      sendPrompt();
    }
  });
  els.sendBtn.addEventListener('click', () => sendPrompt());
  els.micBtn.addEventListener('click', startVoiceDictation);

  document.querySelectorAll('.starter-chip').forEach((chip) => {
    chip.addEventListener('click', () => {
      sendPrompt(chip.dataset.prompt, chip.dataset.domain);
    });
  });

  window.addEventListener('online', updateOnlineUi);
  window.addEventListener('offline', updateOnlineUi);

  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/sw.js').catch(() => {});
    });
  }

  updateOnlineUi();
  checkBackendHealth();
  renderAll();
})();
