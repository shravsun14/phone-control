import React, { useState, useEffect, useCallback } from 'react';
import RemoteDisplay from './components/RemoteDisplay.jsx';
import CommandPanel from './components/CommandPanel.jsx';
import ConnectionStatus from './components/ConnectionStatus.jsx';
import KeyloggerMonitor from './components/KeyloggerMonitor.jsx';
import { authService } from './services/auth.js';
import { wsService } from './services/websocket.js';

export default function App() {
  const [user, setUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [wsState, setWsState] = useState('disconnected'); // 'disconnected'|'connecting'|'connected'
  const [deviceConnected, setDeviceConnected] = useState(false);
  const [showKeylogger, setShowKeylogger] = useState(false);

  // ── Auth on mount ────────────────────────────────────────────────────────
  useEffect(() => {
    const init = async () => {
      try {
        // Check for token in URL fragment (returned from Authentik callback)
        const hash = window.location.hash;
        if (hash.startsWith('#token=')) {
          const token = hash.slice(7);
          authService.setToken(token);
          window.history.replaceState(null, '', window.location.pathname);
        }
        const u = await authService.getUser();
        setUser(u);
      } catch {
        setUser(null);
      } finally {
        setAuthLoading(false);
      }
    };
    init();
  }, []);

  // ── WebSocket lifecycle ──────────────────────────────────────────────────
  useEffect(() => {
    if (!user) return;

    wsService.on('stateChange', setWsState);
    wsService.on('deviceStatus', (connected) => setDeviceConnected(connected));
    wsService.connect(authService.getToken());

    return () => {
      wsService.disconnect();
    };
  }, [user]);

  const handleLogin = useCallback(() => {
    authService.login();
  }, []);

  const handleLogout = useCallback(() => {
    authService.logout();
    wsService.disconnect();
    setUser(null);
  }, []);

  if (authLoading) {
    return (
      <div className="app-loading">
        <p>Loading…</p>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="login-screen">
        <div className="login-card">
          <h1>Phone Control</h1>
          <p>Sign in to start a remote session.</p>
          <button className="btn btn-primary" onClick={handleLogin}>
            Sign in with Authentik
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="app">
      <header className="app-header">
        <span className="app-title">Phone Control</span>
        <ConnectionStatus wsState={wsState} deviceConnected={deviceConnected} />
        <div className="header-actions">
          <button
            className="btn btn-ghost"
            onClick={() => setShowKeylogger(v => !v)}
            title="Toggle keylogger monitor"
          >
            Audit
          </button>
          <button className="btn btn-ghost" onClick={handleLogout}>
            Sign out
          </button>
        </div>
      </header>

      <main className="app-main">
        <div className="display-pane">
          <RemoteDisplay wsService={wsService} deviceConnected={deviceConnected} />
        </div>
        <div className="control-pane">
          <CommandPanel wsService={wsService} deviceConnected={deviceConnected} />
          {showKeylogger && <KeyloggerMonitor />}
        </div>
      </main>
    </div>
  );
}
