/**
 * PerkChat Sentinel — Embeddable Chat Widget
 * Version: 1.0.0
 *
 * Usage (add to any HTML page):
 *   <script
 *     src="https://your-domain/widget.js"
 *     data-api-base="http://localhost:8080"
 *     data-api-key="YOUR_TENANT_API_KEY"
 *     data-user-id="employee@company.com"
 *     data-bot-name="PerkBot"
 *     data-primary-color="#6C63FF"
 *   ></script>
 */
(function (window, document) {
  'use strict';

  // ──────────────────────────────────────────────────────────────────────────
  // 1.  Config — read from <script> data attributes
  // ──────────────────────────────────────────────────────────────────────────
  const scriptTag    = document.currentScript;
  const API_BASE     = (scriptTag && scriptTag.getAttribute('data-api-base'))    || 'http://localhost:8080';
  const API_KEY      = (scriptTag && scriptTag.getAttribute('data-api-key'))     || '';
  const USER_ID      = (scriptTag && scriptTag.getAttribute('data-user-id'))     || 'anonymous';
  const BOT_NAME     = (scriptTag && scriptTag.getAttribute('data-bot-name'))    || 'PerkBot';
  const PRIMARY_CLR  = (scriptTag && scriptTag.getAttribute('data-primary-color')) || '#6C63FF';
  const SESSION_ID   = 'perk-' + Math.random().toString(36).slice(2, 11);

  let JWT_TOKEN      = null;
  let isOpen         = false;

  // ──────────────────────────────────────────────────────────────────────────
  // 2.  Inject Widget CSS
  // ──────────────────────────────────────────────────────────────────────────
  const style = document.createElement('link');
  style.rel   = 'stylesheet';
  style.href  = API_BASE + '/widget.css';
  document.head.appendChild(style);

  // ──────────────────────────────────────────────────────────────────────────
  // 3.  Build DOM
  // ──────────────────────────────────────────────────────────────────────────
  function buildWidget() {
    // FAB Launcher button
    const fab = document.createElement('button');
    fab.id = 'perk-fab';
    fab.setAttribute('aria-label', 'Open ' + BOT_NAME + ' chat');
    fab.innerHTML = /* svg */ `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
        stroke-linecap="round" stroke-linejoin="round" width="26" height="26">
        <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
      </svg>`;
    fab.style.setProperty('--clr', PRIMARY_CLR);

    // Chat Window
    const win = document.createElement('div');
    win.id = 'perk-window';
    win.setAttribute('aria-modal', 'true');
    win.setAttribute('role', 'dialog');
    win.setAttribute('aria-label', BOT_NAME + ' chat window');
    win.innerHTML = `
      <div id="perk-header">
        <div id="perk-header-info">
          <div id="perk-avatar">${BOT_NAME[0]}</div>
          <div>
            <div id="perk-bot-name">${escHtml(BOT_NAME)}</div>
            <div id="perk-status">Online</div>
          </div>
        </div>
        <button id="perk-close" aria-label="Close chat">&times;</button>
      </div>
      <div id="perk-messages" role="log" aria-live="polite" aria-label="Conversation"></div>
      <div id="perk-input-area">
        <textarea id="perk-input"
          placeholder="Ask me anything…"
          rows="1"
          aria-label="Type your message"
          maxlength="4000"></textarea>
        <button id="perk-send" aria-label="Send message">
          <svg viewBox="0 0 24 24" fill="currentColor" width="20" height="20">
            <path d="M2 21l21-9L2 3v7l15 2-15 2z"/>
          </svg>
        </button>
      </div>
    `;
    win.style.setProperty('--clr', PRIMARY_CLR);

    document.body.appendChild(fab);
    document.body.appendChild(win);
    return { fab, win };
  }

  // ──────────────────────────────────────────────────────────────────────────
  // 4.  API Calls
  // ──────────────────────────────────────────────────────────────────────────
  async function fetchToken() {
    const res = await fetch(`${API_BASE}/api/v1/auth/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ apiKey: API_KEY, userId: USER_ID }),
    });
    if (!res.ok) throw new Error('Auth failed: ' + res.status);
    const data = await res.json();
    JWT_TOKEN = data.token;
    return data.welcome_message;
  }

  async function sendMessage(message) {
    if (!JWT_TOKEN) throw new Error('Not authenticated.');
    const res = await fetch(`${API_BASE}/api/v1/chat`, {
      method: 'POST',
      headers: {
        'Content-Type':  'application/json',
        'Authorization': 'Bearer ' + JWT_TOKEN,
      },
      body: JSON.stringify({ message, sessionId: SESSION_ID }),
    });
    if (res.status === 401) {
      JWT_TOKEN = null;
      await fetchToken();
      return sendMessage(message); // Retry once after re-auth
    }
    if (!res.ok) throw new Error('Chat API error: ' + res.status);
    return res.json();
  }

  // ──────────────────────────────────────────────────────────────────────────
  // 5.  UI Helpers
  // ──────────────────────────────────────────────────────────────────────────
  function escHtml(str) {
    return str.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
  }

  function appendMessage(container, text, role) {
    const msg  = document.createElement('div');
    msg.className = 'perk-msg perk-msg--' + role;  // bot | user
    // Render in basic markdown: bold, line breaks
    const html = escHtml(text)
      .replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
      .replace(/\n/g, '<br>');
    msg.innerHTML = html;
    container.appendChild(msg);
    container.scrollTop = container.scrollHeight;
    return msg;
  }

  function showTyping(container) {
    const t = document.createElement('div');
    t.className = 'perk-msg perk-msg--bot perk-typing';
    t.innerHTML = '<span></span><span></span><span></span>';
    t.id = 'perk-typing-indicator';
    container.appendChild(t);
    container.scrollTop = container.scrollHeight;
  }

  function hideTyping() {
    const t = document.getElementById('perk-typing-indicator');
    if (t) t.remove();
  }

  function autoResizeTextarea(ta) {
    ta.style.height = 'auto';
    ta.style.height = Math.min(ta.scrollHeight, 120) + 'px';
  }

  // ──────────────────────────────────────────────────────────────────────────
  // 6.  Init
  // ──────────────────────────────────────────────────────────────────────────
  function init() {
    const { fab, win } = buildWidget();
    const messages  = win.querySelector('#perk-messages');
    const input     = win.querySelector('#perk-input');
    const sendBtn   = win.querySelector('#perk-send');
    const closeBtn  = win.querySelector('#perk-close');

    // Open / close
    fab.addEventListener('click', async () => {
      isOpen = !isOpen;
      win.classList.toggle('perk-window--open', isOpen);
      fab.classList.toggle('perk-fab--open', isOpen);

      if (isOpen && !JWT_TOKEN) {
        appendMessage(messages, '⏳ Connecting…', 'bot');
        try {
          const welcome = await fetchToken();
          messages.innerHTML = '';
          appendMessage(messages, welcome, 'bot');
          input.focus();
        } catch (e) {
          messages.innerHTML = '';
          appendMessage(messages, '⚠️ Could not connect. Please try again later.', 'bot');
        }
      } else if (isOpen) {
        input.focus();
      }
    });

    closeBtn.addEventListener('click', () => {
      isOpen = false;
      win.classList.remove('perk-window--open');
      fab.classList.remove('perk-fab--open');
      fab.focus();
    });

    // Send message
    async function handleSend() {
      const text = input.value.trim();
      if (!text) return;

      appendMessage(messages, text, 'user');
      input.value = '';
      input.style.height = 'auto';
      sendBtn.disabled = true;
      input.disabled   = true;

      showTyping(messages);
      try {
        const res = await sendMessage(text);
        hideTyping();
        appendMessage(messages, res.response, 'bot');
      } catch (e) {
        hideTyping();
        appendMessage(messages, '⚠️ Something went wrong. Please try again.', 'bot');
      } finally {
        sendBtn.disabled = false;
        input.disabled   = false;
        input.focus();
      }
    }

    sendBtn.addEventListener('click', handleSend);
    input.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSend(); }
    });
    input.addEventListener('input', () => autoResizeTextarea(input));

    // Keyboard: ESC to close
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && isOpen) {
        isOpen = false;
        win.classList.remove('perk-window--open');
        fab.classList.remove('perk-fab--open');
        fab.focus();
      }
    });
  }

  // Bootstrap after DOM is ready
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }

}(window, document));
