'use strict';

/**
 * Supported command types (must match Android Constants.kt).
 */
const COMMAND_TYPES = new Set([
  'TAP',
  'SWIPE',
  'LONG_PRESS',
  'KEY_EVENT',
  'LOCK',
  'UNLOCK',
  'GET_INFO',
  'START_STREAM',
  'STOP_STREAM',
  'SCREEN_FRAME',
]);

/**
 * Validate a command object.
 * Returns { valid: true } or { valid: false, reason: string }.
 */
function validateCommand(cmd) {
  if (!cmd || typeof cmd !== 'object') return { valid: false, reason: 'Command must be an object' };
  if (!cmd.type) return { valid: false, reason: 'Missing command type' };
  if (!COMMAND_TYPES.has(cmd.type)) return { valid: false, reason: `Unknown command type: ${cmd.type}` };

  switch (cmd.type) {
    case 'TAP':
    case 'LONG_PRESS':
      if (typeof cmd.x !== 'number' || typeof cmd.y !== 'number')
        return { valid: false, reason: 'TAP/LONG_PRESS requires numeric x, y (0.0–1.0)' };
      break;
    case 'SWIPE':
      if (['startX', 'startY', 'endX', 'endY'].some(k => typeof cmd[k] !== 'number'))
        return { valid: false, reason: 'SWIPE requires startX, startY, endX, endY' };
      break;
    case 'KEY_EVENT':
      if (typeof cmd.keyCode !== 'number')
        return { valid: false, reason: 'KEY_EVENT requires numeric keyCode' };
      break;
  }

  return { valid: true };
}

/**
 * Handle a command from the REST API (non-WebSocket path).
 * For WebSocket commands, routing is handled in websocket.js.
 *
 * @param {object} cmdPayload
 * @returns {Promise<object>} result
 */
async function handleCommand(cmdPayload) {
  const check = validateCommand(cmdPayload);
  if (!check.valid) {
    const err = new Error(check.reason);
    err.code = 'INVALID_COMMAND';
    throw err;
  }

  // In a production system this would forward to the device via the WS layer.
  // Here we return an acknowledgement; the actual dispatch is in websocket.js.
  return {
    type: cmdPayload.type,
    status: 'queued',
    timestamp: new Date().toISOString(),
  };
}

module.exports = { handleCommand, validateCommand, COMMAND_TYPES };
