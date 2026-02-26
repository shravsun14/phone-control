'use strict';
require('dotenv').config();

module.exports = {
  port: parseInt(process.env.PORT || '3000', 10),
  wsPort: parseInt(process.env.WS_PORT || '3001', 10),

  // JWT
  jwtSecret: process.env.JWT_SECRET || (() => {
    if (process.env.NODE_ENV === 'production') {
      throw new Error('JWT_SECRET must be set in production');
    }
    return 'dev-secret-change-me';
  })(),
  jwtExpiresIn: process.env.JWT_EXPIRES_IN || '8h',

  // Authentik OIDC
  authentikUrl: process.env.AUTHENTIK_URL || '',
  authentikClientId: process.env.AUTHENTIK_CLIENT_ID || '',
  authentikClientSecret: process.env.AUTHENTIK_CLIENT_SECRET || '',
  authentikCallbackUrl: process.env.AUTHENTIK_CALLBACK_URL || 'http://localhost:3000/api/auth/callback',

  // Encryption
  encryptionKey: process.env.ENCRYPTION_KEY || null,

  // Logging
  logLevel: process.env.LOG_LEVEL || 'info',

  // CORS allowed origins
  corsOrigins: (process.env.CORS_ORIGINS || 'http://localhost:5173').split(',').map(s => s.trim()),

  // Session device secret (shared with Android app)
  deviceSecret: process.env.DEVICE_SECRET || 'change-this-device-secret',

  nodeEnv: process.env.NODE_ENV || 'development',
};
