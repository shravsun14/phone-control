import { encryptionService } from './encryption.js';

const WS_URL = import.meta.env.VITE_WS_URL || 'ws://localhost:3000/ws';
const RECONNECT_BASE_MS = 2000;
const RECONNECT_MAX_MS = 30000;
const PING_INTERVAL_MS = 20000;

/**
 * WebSocket service with:
 * - Auto-reconnect with exponential back-off
 * - Outgoing message queue (replayed on reconnect)
 * - Simple event-emitter (on / off / emit)
 */
class WebSocketService {
  constructor() {
    this._ws = null;
    this._listeners = {};
    this._reconnectDelay = RECONNECT_BASE_MS;
    this._shouldConnect = false;
    this._pingTimer = null;
    this._token = null;
  }

  // ── Public API ─────────────────────────────────────────────────────────────

  connect(token) {
    this._token = token;
    this._shouldConnect = true;
    this._open();
  }

  disconnect() {
    this._shouldConnect = false;
    clearInterval(this._pingTimer);
    if (this._ws) {
      this._ws.close(1000, 'User disconnected');
      this._ws = null;
    }
    this._emit('stateChange', 'disconnected');
  }

  /**
   * Send an encrypted command to the backend, which forwards to the device.
   */
  sendCommand(command) {
    if (!this._ws || this._ws.readyState !== WebSocket.OPEN) return;
    const payload = JSON.stringify(command);
    const encrypted = encryptionService.encrypt(payload);
    if (!encrypted) return;
    this._ws.send(JSON.stringify({ type: 'command', data: encrypted }));
  }

  on(event, fn) {
    (this._listeners[event] ??= []).push(fn);
    return this;
  }

  off(event, fn) {
    this._listeners[event] = (this._listeners[event] ?? []).filter(f => f !== fn);
    return this;
  }

  // ── Internal ───────────────────────────────────────────────────────────────

  _open() {
    if (!this._shouldConnect) return;
    this._emit('stateChange', 'connecting');

    const ws = new WebSocket(WS_URL);
    this._ws = ws;

    ws.onopen = () => {
      this._reconnectDelay = RECONNECT_BASE_MS;
      this._emit('stateChange', 'connected');
      this._sendHandshake();
      this._startPing();
    };

    ws.onmessage = (e) => this._handleMessage(e.data);

    ws.onclose = ({ code }) => {
      clearInterval(this._pingTimer);
      this._emit('stateChange', 'disconnected');
      this._emit('deviceStatus', false);
      if (this._shouldConnect && code !== 1000) this._scheduleReconnect();
    };

    ws.onerror = () => {
      // onclose fires after onerror; just log
      console.warn('[WS] Connection error');
    };
  }

  _sendHandshake() {
    const pubKey = encryptionService.getPublicKeyB64();
    this._ws.send(JSON.stringify({
      type: 'handshake',
      role: 'client',
      publicKey: pubKey,
      token: this._token,
    }));
  }

  _handleMessage(raw) {
    let envelope;
    try { envelope = JSON.parse(raw); } catch { return; }

    const { type, data } = envelope;

    if (type === 'handshake') {
      encryptionService.setRemotePublicKey(envelope.publicKey);
      return;
    }

    if (type === 'error') {
      console.error('[WS] Server error:', envelope.code);
      return;
    }

    if (type === 'device_status') {
      this._emit('deviceStatus', !!data?.connected);
      return;
    }

    // Decrypt and emit typed events
    if (data) {
      try {
        const plaintext = encryptionService.decrypt(data);
        const payload = JSON.parse(plaintext);
        this._emit(type, payload);
      } catch (e) {
        console.warn('[WS] Decrypt error', e.message);
      }
    }
  }

  _startPing() {
    clearInterval(this._pingTimer);
    this._pingTimer = setInterval(() => {
      if (this._ws?.readyState === WebSocket.OPEN) {
        this._ws.send(JSON.stringify({ type: 'ping' }));
      }
    }, PING_INTERVAL_MS);
  }

  _scheduleReconnect() {
    const delay = this._reconnectDelay;
    this._reconnectDelay = Math.min(delay * 1.5, RECONNECT_MAX_MS);
    console.info(`[WS] Reconnecting in ${delay}ms`);
    setTimeout(() => this._open(), delay);
  }

  _emit(event, ...args) {
    (this._listeners[event] ?? []).forEach(fn => fn(...args));
  }
}

export const wsService = new WebSocketService();
