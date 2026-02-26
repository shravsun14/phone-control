import React, { useState, useEffect, useCallback } from 'react';
import { authService } from '../services/auth.js';

/**
 * KeyloggerMonitor fetches the server-side keylog audit trail and
 * displays it in a scrollable table.  Requires admin privileges.
 */
export default function KeyloggerMonitor() {
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const fetchLogs = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/keylog', {
        headers: { Authorization: `Bearer ${authService.getToken()}` },
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const json = await res.json();
      setLogs(json.logs ?? []);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  const clearLogs = useCallback(async () => {
    if (!window.confirm('Clear all keylog entries?')) return;
    await fetch('/api/keylog', {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${authService.getToken()}` },
    });
    setLogs([]);
  }, []);

  useEffect(() => {
    fetchLogs();
  }, [fetchLogs]);

  return (
    <div className="keylogger-monitor">
      <div className="km-header">
        <h4>Keylog Audit</h4>
        <div className="km-actions">
          <button className="btn btn-ghost btn-sm" onClick={fetchLogs} disabled={loading}>
            {loading ? '…' : '↺ Refresh'}
          </button>
          <button className="btn btn-warning btn-sm" onClick={clearLogs}>
            🗑 Clear
          </button>
        </div>
      </div>

      {error && <p className="km-error">{error}</p>}

      {logs.length === 0 ? (
        <p className="km-empty">No keylog entries.</p>
      ) : (
        <div className="km-table-wrapper">
          <table className="km-table">
            <thead>
              <tr>
                <th>Time</th>
                <th>Key</th>
                <th>Session</th>
                <th>URL</th>
              </tr>
            </thead>
            <tbody>
              {logs.map((l, i) => (
                <tr key={i}>
                  <td>{l.timestamp}</td>
                  <td><code>{l.key}</code></td>
                  <td>{l.sessionId?.slice(0, 8)}</td>
                  <td>{l.url ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
