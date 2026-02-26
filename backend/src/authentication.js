'use strict';
const jwt = require('jsonwebtoken');
const { Issuer } = require('openid-client');
const config = require('./config');

let oidcClient = null;

/**
 * Lazily initialise the Authentik OIDC client.
 * Returns null if AUTHENTIK_URL is not configured (dev mode).
 */
async function getOidcClient() {
  if (oidcClient) return oidcClient;
  if (!config.authentikUrl) return null;

  try {
    const issuer = await Issuer.discover(`${config.authentikUrl}/application/o/${config.authentikClientId}/`);
    oidcClient = new issuer.Client({
      client_id: config.authentikClientId,
      client_secret: config.authentikClientSecret,
      redirect_uris: [config.authentikCallbackUrl],
      response_types: ['code'],
    });
    return oidcClient;
  } catch (err) {
    console.error('OIDC discovery failed:', err.message);
    return null;
  }
}

// ── Login redirect ─────────────────────────────────────────────────────────────
async function loginHandler(req, res) {
  const client = await getOidcClient();
  if (!client) {
    return res.status(503).json({ error: 'OIDC not configured' });
  }
  const url = client.authorizationUrl({
    scope: 'openid profile email',
    state: generateState(),
  });
  res.redirect(url);
}

// ── OAuth2 callback ────────────────────────────────────────────────────────────
async function callbackHandler(req, res) {
  const client = await getOidcClient();
  if (!client) return res.status(503).json({ error: 'OIDC not configured' });

  try {
    const params = client.callbackParams(req);
    const tokenSet = await client.callback(config.authentikCallbackUrl, params);
    const userinfo = await client.userinfo(tokenSet.access_token);

    const appToken = issueToken({ sub: userinfo.sub, email: userinfo.email });
    // NOTE: Passing the token as a URL fragment avoids server-side exposure but
    // remains in browser history and is accessible to same-origin scripts.
    // For higher-security deployments, replace with an HttpOnly Set-Cookie response
    // and a dedicated /auth/callback page that reads from the cookie.
    res.redirect(`${config.corsOrigins[0]}/auth/callback#token=${appToken}`);
  } catch (err) {
    res.status(401).json({ error: 'Authentication failed', detail: err.message });
  }
}

// ── JWT helpers ───────────────────────────────────────────────────────────────
function issueToken(payload) {
  return jwt.sign(payload, config.jwtSecret, { expiresIn: config.jwtExpiresIn });
}

function verifyToken(token) {
  return jwt.verify(token, config.jwtSecret);
}

// ── Express middleware ────────────────────────────────────────────────────────
function authMiddleware(req, res, next) {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Missing Authorization header' });
  }
  const token = authHeader.slice(7);
  try {
    req.user = verifyToken(token);
    next();
  } catch {
    res.status(401).json({ error: 'Invalid or expired token' });
  }
}

function generateState() {
  return require('crypto').randomBytes(16).toString('hex');
}

module.exports = { loginHandler, callbackHandler, authMiddleware, verifyToken, issueToken };
