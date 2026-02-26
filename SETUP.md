# Setup Guide

Detailed instructions for getting Phone Control running end-to-end.

---

## Table of Contents

1. [Android App Setup](#1-android-app-setup)
2. [AccessibilityService Setup](#2-accessibilityservice-setup)
3. [Device Admin / Device Owner Setup](#3-device-admin--device-owner-setup)
4. [Device Owner Touch Injection Setup](#4-device-owner-touch-injection-setup)
5. [Backend Configuration](#5-backend-configuration)
6. [Authentik OIDC Setup](#6-authentik-oidc-setup)
7. [Traefik & SSL Setup](#7-traefik--ssl-setup)
8. [Troubleshooting](#8-troubleshooting)

---

## 1. Android App Setup

### Build & Install

```bash
cd android
# Debug build
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Release build (requires signing config)
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

### Grant SYSTEM_ALERT_WINDOW (overlay) permission

```bash
adb shell appops set com.shravsun.phonecontrol SYSTEM_ALERT_WINDOW allow
```

### Grant Internet & network permissions (already in manifest — should auto-grant)

```bash
adb shell pm grant com.shravsun.phonecontrol android.permission.INTERNET
```

---

## 2. AccessibilityService Setup

The `InputManager` injects touch gestures via `AccessibilityService`. You must enable it manually or via ADB.

### Via ADB (recommended for automated setups)

```bash
adb shell settings put secure enabled_accessibility_services \
  com.shravsun.phonecontrol/.PhoneControlAccessibilityService

adb shell settings put secure accessibility_enabled 1
```

### Via device settings

1. Open **Settings → Accessibility → Installed Apps**
2. Tap **Phone Control**
3. Enable the service

---

## 3. Device Admin / Device Owner Setup

Required for `LOCK` command support.

### Enable Device Admin (standard — prompts user)

The app requests device admin when the Lock button is first used.
Alternatively, send this intent:

```bash
adb shell dpm set-active-admin com.shravsun.phonecontrol/.DeviceAdminReceiver
```

### Set as Device Owner (elevated — no user prompt required)

⚠️ **This factory-resets the device** if done after accounts are added.
Do this on a freshly factory-reset device before adding any Google account:

```bash
adb shell dpm set-device-owner com.shravsun.phonecontrol/.DeviceAdminReceiver
```

As device owner, the app can lock without user confirmation.

---

## 4. Device Owner Touch Injection Setup

Device Owner mode enables **direct input injection** (touch, swipe, key events) that:
- Works on the **locked screen** without additional setup
- **Survives reboots** automatically
- Requires **no manual restart** after reboot

### One-time ADB setup

⚠️ Do this on a freshly factory-reset device **before** adding any Google account:

```bash
adb shell dpm set-device-owner com.shravsun.phonecontrol/.DeviceAdminReceiver
```

After setting device owner, the app will automatically use Device Owner injection as the
primary method. If the device is not set as device owner, it falls back to
AccessibilityService (see section 2).

### Verify device owner status

```bash
adb shell dpm list-owners
```

### Removing device owner (if needed)

```bash
adb shell dpm remove-active-admin com.shravsun.phonecontrol/.DeviceAdminReceiver
```

---

## 5. Backend Configuration

Copy and edit the environment file:

```bash
cd backend
cp .env.example .env
```

| Key | How to generate |
|---|---|
| `JWT_SECRET` | `node -e "console.log(require('crypto').randomBytes(64).toString('hex'))"` |
| `DEVICE_SECRET` | `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"` |
| `ENCRYPTION_KEY` | `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"` |

Start the backend:

```bash
npm run dev       # development (nodemon)
npm start         # production
```

### WebSocket endpoint

The backend exposes a WebSocket at `ws://host:3000/ws`.
The Android app connects to this URL — enter it in the app's **WebSocket URL** field.

---

## 6. Authentik OIDC Setup

### Deploy Authentik (included in docker-compose.yml)

After `docker compose up -d`, visit `https://auth.yourdomain.com/if/flow/initial-setup/` to set the admin password.

### Create an OAuth2/OIDC Provider

1. Log into the Authentik admin UI
2. **Applications → Providers → Create** → select **OAuth2/OpenID Provider**
3. Set:
   - **Name**: Phone Control
   - **Client Type**: Confidential
   - **Redirect URIs**: `https://api.yourdomain.com/api/auth/callback`
   - **Scopes**: `openid profile email`
4. Copy the **Client ID** and **Client Secret** into `.env`

### Create an Application

1. **Applications → Applications → Create**
2. Link to the provider you just created

---

## 7. Traefik & SSL Setup

Traefik is configured in `traefik.yml`. It uses **Let's Encrypt TLS challenges**.

### DNS requirements

Point the following A records at your server IP:

| Record | Target |
|---|---|
| `app.yourdomain.com` | Server IP |
| `api.yourdomain.com` | Server IP |
| `auth.yourdomain.com` | Server IP |

### Start everything

```bash
cp .env.example .env      # Fill in all values
docker compose up -d --build
```

Traefik will automatically obtain and renew TLS certificates.

### Traefik Dashboard

The dashboard is available at port 8080 internally (not exposed by default).
To enable it securely, add a router in `traefik.yml` with authentication middleware.

---

## 8. Troubleshooting

### Android app cannot connect to backend

- Check that the backend is reachable from the device's network
- Verify the WebSocket URL uses `wss://` for production (TLS required)
- Check Android logcat: `adb logcat -s WebSocketManager RemoteControlService`

### Screen capture shows a black screen

- Ensure `MediaProjection` permission was granted when prompted
- Check that the service is running: `adb shell dumpsys activity services com.shravsun.phonecontrol`
- Try reducing `SCREEN_SCALE_FACTOR` in `Constants.kt`

### Touch events not working

- Verify AccessibilityService is enabled: `adb shell settings get secure enabled_accessibility_services`
- For Device Owner mode, verify: `adb shell dpm list-owners`
- On Android 11+, Device Owner mode is recommended for locked-screen injection

### Backend WebSocket handshake fails

- Ensure `DEVICE_SECRET` in the Android app matches the backend `.env`
- Check backend logs: `docker compose logs -f backend`

### Let's Encrypt certificate not issued

- Verify DNS propagation: `dig app.yourdomain.com`
- Check Traefik logs: `docker compose logs -f traefik`
- Ensure ports 80 and 443 are open in your firewall

### Authentik login loop

- Verify `AUTHENTIK_CALLBACK_URL` matches the redirect URI configured in Authentik
- Check that `AUTH_DOMAIN` resolves correctly
- Inspect backend logs for OIDC discovery errors
