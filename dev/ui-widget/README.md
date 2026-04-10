<div align="center">

# 💬 PerkChat — UI Widget

### Zero-Dependency Embeddable Chat Interface

The **PerkChat Widget** is a self-contained, pixel-perfect chat UI that any web portal can embed with a single `<script>` tag. It handles authentication, message rendering, error recovery, and a fully responsive layout — with no external dependencies, no npm, and no build step required.

**Tech Stack**: Vanilla JavaScript (ES6+) · Modern CSS (Custom Properties, `color-mix`, `oklch`)

</div>

---

## ✨ What Makes It Special?

- **Zero dependencies**: The entire widget — auth, UI, and communication — is one `widget.js` file + one `widget.css` file. Drop it anywhere.
- **Branding-ready**: Change the entire color scheme with one data attribute (`data-primary-color`). The design uses CSS `color-mix` to auto-generate hover and active states.
- **Secure by design**: The widget never stores credentials. It exchanges the tenant API key for a short-lived JWT on first open, then authenticates every message with a Bearer token.
- **Self-healing**: If the JWT expires mid-session, the widget silently re-authenticates and retries the message automatically.
- **Accessibility**: Full keyboard navigation (Enter to send, Escape to close), ARIA roles (`dialog`, `log`, `polite`), and focus management on open/close.

---

## 🚀 Integration — 60 Seconds to Live

### Step 1: Obtain your API key
Your API key is generated when a tenant is onboarded via the [Admin API](../admin-api/README.md):  
`POST http://localhost:3000/admin/onboard` → copy `tenant.api_key`

### Step 2: Embed the script

Add this snippet **before `</body>`** in your HTML portal:

```html
<script
  src="http://your-perkchat-server/widget/widget.js"
  data-api-base="http://your-perkchat-server"
  data-api-key="YOUR_64_CHAR_TENANT_API_KEY"
  data-user-id="employee@company.com"
  data-bot-name="PerkBot"
  data-primary-color="#6C63FF"
></script>
```

That's it. The chat bubble appears at the bottom-right corner of the page.

---

## ⚙️ Configuration Attributes

All configuration is passed via `data-*` attributes on the `<script>` tag — no JavaScript initialization code needed.

| Attribute | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `data-api-base` | ✅ Yes | `http://localhost:8080` | URL of your Chat Backend server |
| `data-api-key` | ✅ Yes | — | 64-character API key from tenant onboarding |
| `data-user-id` | ✅ Yes | `anonymous` | Employee identifier (email or UUID) — scopes the conversation |
| `data-bot-name` | No | `PerkBot` | Display name shown in the chat header |
| `data-primary-color` | No | `#6C63FF` | Accent color for the FAB, header, and send button |

---

## 🎨 Theming & Customization

The widget's visual design is driven by **CSS Custom Properties**. You can override these in your portal's stylesheet to make it feel native to your brand:

```css
/* In your host page <style> tag — override after widget CSS loads */
:root {
  /* Layout */
  --perk-radius: 12px;          /* Widget corner radius (default 16px) */
  --perk-z:      10000;         /* z-index (default: max int for layering) */
  
  /* Colors — derived automatically from data-primary-color */
  --perk-bg:         #0f0f13;   /* Widget window background */
  --perk-surface:    #1a1a24;   /* Message bubble background (bot) */
  --perk-text:       #e8e8f0;   /* Primary text */
  --perk-text-muted: #8888aa;   /* Secondary text */
}
```

The primary color set via `data-primary-color` is applied as `--clr`, and the widget automatically derives a darker variant using `color-mix(in oklch)` — meaning a single hex code controls the entire theme.

---

## 🔐 Authentication Flow

The widget implements a **secure, stateless token exchange**:

```
1. Employee opens widget (first time)
        │
        ▼
2. Widget → POST /api/v1/auth/token
   {apiKey: "64-char-hex", userId: "employee@company.com"}
        │
        ▼
3. Backend validates apiKey against chatbot.tenants table
   Returns JWT (24h expiry, tenant-scoped, user-scoped)
        │
        ▼
4. JWT stored in memory (never localStorage / cookies)
        │
        ▼
5. Every message: GET /api/v1/chat
   Header: Authorization: Bearer <jwt>
        │
        ▼
6. If JWT expires (401 response):
   Widget silently re-fetches token → retries message
```

---

## 🛠️ Developer Setup & Testing

### Run the Widget Dev Server
The `server.js` in this directory is a lightweight zero-dependency Node.js static file server:

```bash
cd dev/ui-widget
node server.js
# → http://localhost:3001
```

It serves `test.html`, `widget.js`, `widget.css`, and `chat.html` on port 3001.

### Premium Test Harness
Navigate to **[http://localhost:3001/test.html](http://localhost:3001/test.html)** for the full test dashboard:

- **Live config panel**: Change API key, user ID, bot name, and accent color without editing code.
- **Backend ping**: Tests `GET /actuator/health` and shows UP/DOWN status.
- **Real-time event log**: All auth attempts, widget loads, and errors are timestamped.
- **Quick-fire questions**: 6 preset HR questions that auto-inject into the open chat.
- **Embed snippet generator**: Generates the copy-paste `<script>` tag for your exact configuration.

### Demo Page
**[http://localhost:3001/chat.html](http://localhost:3001/chat.html)** — a minimal embedding demo showing the widget in the context of a real page.

---

## 📁 File Reference

| File | Description |
| :--- | :--- |
| `widget.js` | The core widget: DOM construction, auth, message handling, retry logic |
| `widget.css` | Full stylesheet: FAB, window, messages, typing indicator, responsive |
| `test.html` | Premium developer test harness (config panel + live log + quick-fire) |
| `chat.html` | Minimal embedding demo page |
| `server.js` | Zero-dependency Node.js static file server (port 3001) |

---

## 🌐 Browser Support

The widget uses modern CSS features (`color-mix`, `oklch`, `dvh`) and ES6+ JavaScript. Supported in:

| Browser | Minimum Version |
| :--- | :--- |
| Chrome / Edge | 105+ |
| Firefox | 110+ |
| Safari | 16.4+ |
| Mobile Chrome | 105+ |
| Mobile Safari | 16.4+ |

For older browsers, the widget degrades gracefully: colors fall back to `#6C63FF` and the layout remains functional.

---

<div align="center">
  <sub>Part of the <a href="../../README.md">PerkChat</a> ecosystem · © 2026 PerkChat Engineering</sub>
</div>
