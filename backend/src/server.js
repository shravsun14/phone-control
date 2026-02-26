'use strict';
const express = require('express');
const http = require('http');
const cors = require('cors');
const helmet = require('helmet');
const compression = require('compression');
const rateLimit = require('express-rate-limit');
const { createLogger, transports, format } = require('winston');
const config = require('./config');
const { createWebSocketServer } = require('./websocket');
const { authMiddleware, loginHandler, callbackHandler } = require('./authentication');
const { handleCommand } = require('./commands');
const keylogger = require('./keylogger');

// ── Logger ────────────────────────────────────────────────────────────────────
const logger = createLogger({
  level: config.logLevel,
  format: format.combine(format.timestamp(), format.json()),
  transports: [new transports.Console()],
});

// ── Express app ───────────────────────────────────────────────────────────────
const app = express();

app.use(helmet());
app.use(compression());
app.use(cors({ origin: config.corsOrigins, credentials: true }));
app.use(express.json({ limit: '10mb' }));

// ── Rate limiting ─────────────────────────────────────────────────────────────
const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,  // 15 minutes
  max: 20,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: 'Too many requests, please try again later.' },
});

const apiLimiter = rateLimit({
  windowMs: 60 * 1000,        // 1 minute
  max: 120,
  standardHeaders: true,
  legacyHeaders: false,
});

// ── Health / status ───────────────────────────────────────────────────────────
app.get('/api/status', (_req, res) => {
  res.json({ status: 'ok', timestamp: new Date().toISOString() });
});

// ── Auth routes ───────────────────────────────────────────────────────────────
app.get('/api/auth/login', authLimiter, loginHandler);
app.get('/api/auth/callback', authLimiter, callbackHandler);

// ── Protected command route ───────────────────────────────────────────────────
app.post('/api/command', apiLimiter, authMiddleware, async (req, res) => {
  try {
    const result = await handleCommand(req.body);
    res.json({ ok: true, result });
  } catch (err) {
    logger.error('Command error', { err: err.message });
    res.status(500).json({ ok: false, error: err.message });
  }
});

// ── Keylogger audit routes (admin-only) ───────────────────────────────────────
app.post('/api/keylog', apiLimiter, authMiddleware, (req, res) => {
  const entry = req.body;
  keylogger.addLog(entry);
  res.json({ ok: true });
});

app.get('/api/keylog', apiLimiter, authMiddleware, (req, res) => {
  res.json({ logs: keylogger.getLogs() });
});

app.delete('/api/keylog', apiLimiter, authMiddleware, (_req, res) => {
  keylogger.clearLogs();
  res.json({ ok: true });
});

// ── HTTP server ───────────────────────────────────────────────────────────────
const server = http.createServer(app);
createWebSocketServer(server, logger);

// ── Start ─────────────────────────────────────────────────────────────────────
server.listen(config.port, () => {
  logger.info(`Phone Control backend listening on port ${config.port}`);
});

// ── Graceful shutdown ─────────────────────────────────────────────────────────
const shutdown = (signal) => {
  logger.info(`${signal} received — shutting down`);
  server.close(() => {
    logger.info('Server closed');
    process.exit(0);
  });
  setTimeout(() => process.exit(1), 5000);
};

process.on('SIGTERM', () => shutdown('SIGTERM'));
process.on('SIGINT', () => shutdown('SIGINT'));

module.exports = { app, server };
