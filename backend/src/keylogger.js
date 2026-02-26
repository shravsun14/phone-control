'use strict';
/**
 * Keylogger audit system.
 *
 * Receives keylog events forwarded from web clients.
 * Password field events are EXCLUDED by the client before sending.
 * Logs are stored in memory (replace with a DB for production).
 *
 * Entries: { sessionId, key, timestamp, url }
 */

const MAX_LOGS = 10_000;
const logs = [];

/**
 * Add a single keylog entry.
 * @param {{ sessionId: string, key: string, timestamp: string, url?: string }} entry
 */
function addLog(entry) {
  if (!entry || !entry.key) return;
  // Reject if key looks like a password-field keystroke somehow slipped through
  if (entry.isPassword) return;

  logs.push({
    sessionId: entry.sessionId || 'unknown',
    key: entry.key,
    url: entry.url || null,
    timestamp: entry.timestamp || new Date().toISOString(),
  });

  // Keep ring-buffer size bounded — remove a batch at once to avoid frequent O(n) shifts
  if (logs.length > MAX_LOGS) logs.splice(0, logs.length - MAX_LOGS + Math.floor(MAX_LOGS * 0.1));
}

/**
 * Return a copy of stored logs.
 * Optionally filter by sessionId.
 * @param {string} [sessionId]
 * @returns {Array}
 */
function getLogs(sessionId) {
  if (sessionId) return logs.filter(l => l.sessionId === sessionId);
  return [...logs];
}

/** Clear all logs. */
function clearLogs() {
  logs.splice(0, logs.length);
}

module.exports = { addLog, getLogs, clearLogs };
