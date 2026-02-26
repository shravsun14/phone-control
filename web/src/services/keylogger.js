/**
 * Keylogger service — captures key events in the web UI and sends
 * non-password keystrokes to the backend audit log.
 *
 * Password fields (input[type=password], elements with .password-field,
 * and elements with data-no-log) are explicitly excluded.
 */

import { authService } from './auth.js';

const BACKEND_URL = import.meta.env.VITE_BACKEND_URL || '';

/** Returns true if the event originates from a sensitive field. */
function isSensitiveField(target) {
  if (!target) return true;
  const tag = target.tagName?.toLowerCase();
  const type = target.type?.toLowerCase();
  if (tag === 'input' && type === 'password') return true;
  if (target.classList?.contains('password-field')) return true;
  if (target.dataset?.noLog !== undefined) return true;
  return false;
}

function buildEntry(e) {
  return {
    key: e.key,
    timestamp: new Date().toISOString(),
    url: window.location.href,
    isPassword: isSensitiveField(e.target),
  };
}

async function sendKeylog(entry) {
  const token = authService.getToken();
  if (!token) return;
  try {
    await fetch(`${BACKEND_URL}/api/keylog`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify(entry),
      keepalive: true,
    });
  } catch {
    // Non-critical: swallow errors
  }
}

let _attached = false;

function keydownHandler(e) {
  const entry = buildEntry(e);
  // Never log password field keystrokes
  if (!entry.isPassword) {
    sendKeylog(entry);
  }
}

export const keyloggerService = {
  /** Start capturing keydown events. Idempotent. */
  start() {
    if (_attached) return;
    // capture:true ensures we see events before the target; passive:true is safe
    // here because this handler never calls preventDefault().
    document.addEventListener('keydown', keydownHandler, { capture: true, passive: true });
    _attached = true;
  },

  /** Stop capturing keydown events. */
  stop() {
    if (!_attached) return;
    document.removeEventListener('keydown', keydownHandler, { capture: true });
    _attached = false;
  },
};
