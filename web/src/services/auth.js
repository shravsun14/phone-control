const AUTHENTIK_URL = import.meta.env.VITE_AUTHENTIK_URL || '';
const CLIENT_ID = import.meta.env.VITE_CLIENT_ID || '';
const BACKEND_URL = import.meta.env.VITE_BACKEND_URL || '';
const TOKEN_KEY = 'pc_token';

/**
 * Authentication service wrapping Authentik OIDC.
 * The actual OIDC flow is handled server-side; this service manages
 * the resulting JWT stored in sessionStorage.
 */
class AuthService {
  getToken() {
    return sessionStorage.getItem(TOKEN_KEY);
  }

  setToken(token) {
    sessionStorage.setItem(TOKEN_KEY, token);
  }

  clearToken() {
    sessionStorage.removeItem(TOKEN_KEY);
  }

  /**
   * Decode the JWT payload (no signature verification — server does that).
   * Returns null if no token or token is expired.
   */
  async getUser() {
    const token = this.getToken();
    if (!token) return null;
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      if (payload.exp && payload.exp < Date.now() / 1000) {
        this.clearToken();
        return null;
      }
      return { sub: payload.sub, email: payload.email };
    } catch {
      this.clearToken();
      return null;
    }
  }

  /** Redirect to backend login (which redirects to Authentik). */
  login() {
    window.location.href = `${BACKEND_URL}/api/auth/login`;
  }

  logout() {
    this.clearToken();
    if (AUTHENTIK_URL && CLIENT_ID) {
      window.location.href =
        `${AUTHENTIK_URL}/application/o/${CLIENT_ID}/end-session/`;
    } else {
      window.location.reload();
    }
  }
}

export const authService = new AuthService();
