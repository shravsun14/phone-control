'use strict';
const { WebSocketServer } = require('ws');
const { encryptMessage, decryptMessage, generateKeyPair } = require('./encryption');
const { verifyToken } = require('./authentication');
const { handleCommand } = require('./commands');
const keylogger = require('./keylogger');
const config = require('./config');

// ── Connection registry ───────────────────────────────────────────────────────
// One Android device connection; multiple web client connections.
let deviceSocket = null;
const clientSockets = new Map(); // sessionId -> { ws, keyPair }

/**
 * Attach a WebSocket server to an existing HTTP server.
 * Clients authenticate via a JWT in the first message.
 * The Android device authenticates with the shared device secret.
 */
function createWebSocketServer(httpServer, logger) {
  const wss = new WebSocketServer({ server: httpServer, path: '/ws' });

  wss.on('connection', (ws, req) => {
    const ip = req.socket.remoteAddress;
    logger.info('WebSocket connected', { ip });

    let role = null;          // 'device' | 'client'
    let sessionId = null;
    let peerPublicKey = null;
    const serverKeyPair = generateKeyPair();

    // ── Heartbeat ────────────────────────────────────────────────────────────
    ws.isAlive = true;
    ws.on('pong', () => { ws.isAlive = true; });

    ws.on('message', (raw) => {
      let envelope;
      try {
        envelope = JSON.parse(raw.toString());
      } catch {
        return sendError(ws, 'invalid_json');
      }

      const { type } = envelope;

      // ── Handshake ─────────────────────────────────────────────────────────
      if (type === 'handshake') {
        const { role: r, publicKey, token, deviceSecret } = envelope;

        if (r === 'device') {
          if (deviceSecret !== config.deviceSecret) {
            sendError(ws, 'auth_failed');
            ws.close(4001, 'Unauthorized');
            return;
          }
          role = 'device';
          deviceSocket = ws;
          peerPublicKey = Buffer.from(publicKey, 'base64');
          logger.info('Android device connected');
        } else if (r === 'client') {
          try {
            const decoded = verifyToken(token);
            role = 'client';
            sessionId = decoded.sub + ':' + Date.now();
            peerPublicKey = Buffer.from(publicKey, 'base64');
            clientSockets.set(sessionId, { ws, serverKeyPair, peerPublicKey });
            logger.info('Web client connected', { sub: decoded.sub });
          } catch {
            sendError(ws, 'auth_failed');
            ws.close(4001, 'Unauthorized');
            return;
          }
        } else {
          sendError(ws, 'unknown_role');
          ws.close(4000, 'Bad request');
          return;
        }

        // Send our public key back
        ws.send(JSON.stringify({
          type: 'handshake',
          publicKey: Buffer.from(serverKeyPair.publicKey).toString('base64'),
        }));
        return;
      }

      if (!role) {
        sendError(ws, 'not_authenticated');
        ws.close(4001, 'Unauthorized');
        return;
      }

      // ── Route by role ─────────────────────────────────────────────────────
      if (role === 'client') {
        handleClientMessage(ws, envelope, sessionId, serverKeyPair, peerPublicKey, logger);
      } else if (role === 'device') {
        handleDeviceMessage(ws, envelope, logger);
      }
    });

    ws.on('close', () => {
      logger.info('WebSocket disconnected', { role });
      if (role === 'device') deviceSocket = null;
      if (sessionId) clientSockets.delete(sessionId);
    });

    ws.on('error', (err) => {
      logger.error('WebSocket error', { role, err: err.message });
    });
  });

  // ── Ping/pong heartbeat ───────────────────────────────────────────────────
  const pingInterval = setInterval(() => {
    wss.clients.forEach((ws) => {
      if (!ws.isAlive) return ws.terminate();
      ws.isAlive = false;
      ws.ping();
    });
  }, 20000);

  wss.on('close', () => clearInterval(pingInterval));

  logger.info('WebSocket server ready at /ws');
  return wss;
}

// ── Client -> Device ──────────────────────────────────────────────────────────
function handleClientMessage(ws, envelope, sessionId, serverKeyPair, clientPubKey, logger) {
  if (envelope.type === 'keylog') {
    // Keylog events from web client: store but don't forward to device
    try {
      const data = decryptMessage(envelope.data, serverKeyPair.secretKey, clientPubKey);
      const parsed = JSON.parse(data);
      keylogger.addLog({ sessionId, ...parsed });
    } catch (e) {
      logger.warn('Keylog decrypt error', { err: e.message });
    }
    return;
  }

  if (!deviceSocket || deviceSocket.readyState !== 1) {
    sendError(ws, 'device_not_connected');
    return;
  }
  // Forward encrypted command to device
  deviceSocket.send(JSON.stringify(envelope));
}

// ── Device -> Clients ─────────────────────────────────────────────────────────
function handleDeviceMessage(_ws, envelope, _logger) {
  // Broadcast frames and responses to all connected clients
  const msg = JSON.stringify(envelope);
  clientSockets.forEach(({ ws }) => {
    if (ws.readyState === 1) ws.send(msg);
  });
}

function sendError(ws, code) {
  ws.send(JSON.stringify({ type: 'error', code }));
}

module.exports = { createWebSocketServer };
