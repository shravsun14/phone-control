# phone-control

Remote phone control system — view and interact with an Android device in real time from a web browser.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Browser (Web UI)                         │
│  ┌────────────┐  ┌──────────────┐  ┌───────────────────────┐   │
│  │RemoteDisplay│  │ CommandPanel │  │  KeyloggerMonitor     │   │
│  │ (canvas)   │  │ (controls)   │  │  (audit trail)        │   │
│  └─────┬──────┘  └──────┬───────┘  └───────────────────────┘   │
│        │  WebSocket (TLS + NaCl)   │                            │
└────────┼───────────────────────────┼────────────────────────────┘
         │                           │
         ▼                           ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Node.js Backend (Express + ws)               │
│  ┌────────────┐  ┌────────────┐  ┌────────────┐                │
│  │ WebSocket  │  │   Auth     │  │  Keylogger │                │
│  │  Manager  │  │(Authentik) │  │   Audit    │                │
│  └─────┬──────┘  └────────────┘  └────────────┘                │
└────────┼────────────────────────────────────────────────────────┘
         │  WebSocket (TLS + NaCl)
         ▼
┌─────────────────────────────────────────────────────────────────┐
│                   Android App (Kotlin)                          │
│  ┌──────────────────┐  ┌──────────────┐  ┌──────────────────┐  │
│  │ ScreenCapture    │  │ InputManager │  │EncryptionManager │  │
│  │ Manager          │  │(Accessibility│  │ (NaCl X25519)    │  │
│  │ (MediaProjection)│  │ /Shizuku)    │  │                  │  │
│  └──────────────────┘  └──────────────┘  └──────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
```

---

## Features

- 📱 **Real-time screen streaming** — JPEG frames via WebSocket at up to 15 FPS
- 👆 **Remote input** — tap, swipe, long-press, key events via AccessibilityService
- 🔒 **End-to-end encryption** — X25519 key exchange + XSalsa20-Poly1305 (NaCl box)
- 🔑 **Authentik OIDC** — enterprise-grade SSO with JWT sessions
- 🔐 **Device lock/unlock** — via DevicePolicyManager (device admin)
- 📋 **Keylogger audit** — captures non-password keystrokes for session auditing
- 🐳 **Docker Compose** — one-command production deployment with Traefik + Let's Encrypt

---

## Quick Start (Development)

### Prerequisites

- Android device running Android 8.0+ (API 26)
- Node.js 18+
- Android Studio / ADB
- Docker & Docker Compose (for production)

### 1 — Backend

```bash
cd backend
cp .env.example .env          # Edit JWT_SECRET, DEVICE_SECRET
npm install
npm run dev                   # Starts on http://localhost:3000
```

### 2 — Web UI

```bash
cd web
cp .env.example .env          # Edit VITE_BACKEND_URL, VITE_WS_URL
npm install
npm run dev                   # Starts on http://localhost:5173
```

### 3 — Android App

```bash
cd android
# Open in Android Studio, or:
./gradlew :app:assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Set up the AccessibilityService and (optionally) Device Admin — see [SETUP.md](SETUP.md).

---

## Production Deployment

```bash
cp .env.example .env
# Edit all values in .env — especially secrets and domain names
docker compose up -d --build
```

Traefik will automatically obtain Let's Encrypt certificates for your domains.

---

## Configuration

| Variable | Description |
|---|---|
| `JWT_SECRET` | Secret for signing JWT tokens |
| `DEVICE_SECRET` | Shared secret between Android app and backend |
| `AUTHENTIK_URL` | Base URL of your Authentik instance |
| `AUTHENTIK_CLIENT_ID` | OAuth2 client ID in Authentik |
| `APP_DOMAIN` | Domain for the web UI |
| `API_DOMAIN` | Domain for the backend API |
| `AUTH_DOMAIN` | Domain for Authentik |

See `.env.example` for the full list.

---

## Security Notes

- All WebSocket traffic is TLS-encrypted by Traefik
- Messages are additionally encrypted with NaCl box (E2E)
- JWT tokens expire after 8 hours by default
- Password field keystrokes are **never** captured by the keylogger
- ProGuard/R8 is enabled for release APK builds

---

## Project Structure

```
phone-control/
├── android/          Kotlin Android app
├── backend/          Node.js WebSocket + REST server
├── web/              React + Vite web frontend
├── docker-compose.yml
├── traefik.yml
└── SETUP.md          Detailed setup guide
```

---

## License

MIT
