import React, { useState, useCallback } from 'react';

// Android KeyEvent codes
const KEY_BACK = 4;
const KEY_HOME = 3;
const KEY_RECENTS = 187;
const KEY_VOLUME_UP = 24;
const KEY_VOLUME_DOWN = 25;
const KEY_POWER = 26;

export default function CommandPanel({ wsService, deviceConnected }) {
  const [customCmd, setCustomCmd] = useState('');
  const [status, setStatus] = useState('');

  const send = useCallback((command) => {
    if (!deviceConnected) {
      setStatus('Device not connected');
      return;
    }
    wsService.sendCommand(command);
    setStatus(`Sent: ${command.type}`);
    setTimeout(() => setStatus(''), 2000);
  }, [wsService, deviceConnected]);

  const sendKey = useCallback((keyCode) => {
    send({ type: 'KEY_EVENT', keyCode });
  }, [send]);

  const handleCustomCmd = useCallback((e) => {
    e.preventDefault();
    if (!customCmd.trim()) return;
    try {
      const parsed = JSON.parse(customCmd.trim());
      send(parsed);
      setCustomCmd('');
    } catch {
      setStatus('Invalid JSON command');
    }
  }, [customCmd, send]);

  const handleStartStream = () => send({ type: 'START_STREAM' });
  const handleStopStream = () => send({ type: 'STOP_STREAM' });
  const handleLock = () => send({ type: 'LOCK' });
  const handleUnlock = () => send({ type: 'UNLOCK' });
  const handleGetInfo = () => send({ type: 'GET_INFO' });

  return (
    <div className="command-panel">
      <h3 className="panel-title">Controls</h3>

      {/* Stream controls */}
      <section className="panel-section">
        <label className="section-label">Screen Stream</label>
        <div className="btn-group">
          <button className="btn btn-primary" onClick={handleStartStream}>▶ Start</button>
          <button className="btn btn-secondary" onClick={handleStopStream}>■ Stop</button>
        </div>
      </section>

      {/* Navigation */}
      <section className="panel-section">
        <label className="section-label">Navigation</label>
        <div className="btn-group">
          <button className="btn btn-nav" onClick={() => sendKey(KEY_BACK)} title="Back">◀ Back</button>
          <button className="btn btn-nav" onClick={() => sendKey(KEY_HOME)} title="Home">⌂ Home</button>
          <button className="btn btn-nav" onClick={() => sendKey(KEY_RECENTS)} title="Recents">⊞ Recents</button>
        </div>
      </section>

      {/* Volume */}
      <section className="panel-section">
        <label className="section-label">Volume</label>
        <div className="btn-group">
          <button className="btn btn-nav" onClick={() => sendKey(KEY_VOLUME_UP)}>🔊 Up</button>
          <button className="btn btn-nav" onClick={() => sendKey(KEY_VOLUME_DOWN)}>🔉 Down</button>
        </div>
      </section>

      {/* Lock */}
      <section className="panel-section">
        <label className="section-label">Device</label>
        <div className="btn-group">
          <button className="btn btn-warning" onClick={handleLock}>🔒 Lock</button>
          <button className="btn btn-secondary" onClick={handleUnlock}>🔓 Unlock</button>
          <button className="btn btn-ghost" onClick={handleGetInfo}>ℹ Info</button>
        </div>
      </section>

      {/* Custom command — all inputs have autocomplete off */}
      <section className="panel-section">
        <label className="section-label">Custom Command (JSON)</label>
        <form onSubmit={handleCustomCmd} autoComplete="off">
          <input
            type="text"
            className="cmd-input"
            value={customCmd}
            onChange={e => setCustomCmd(e.target.value)}
            placeholder='{"type":"TAP","x":0.5,"y":0.5}'
            autoComplete="off"
            spellCheck={false}
            data-no-log
          />
          <button type="submit" className="btn btn-primary">Send</button>
        </form>
      </section>

      {status && <p className="cmd-status">{status}</p>}
    </div>
  );
}
