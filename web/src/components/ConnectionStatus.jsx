import React from 'react';

/**
 * Displays the current WebSocket connection state and whether the
 * Android device is connected.
 */
export default function ConnectionStatus({ wsState, deviceConnected }) {
  const wsLabel = {
    connected: '● WS',
    connecting: '◌ WS',
    disconnected: '○ WS',
  }[wsState] ?? '○ WS';

  const wsClass = {
    connected: 'status-ok',
    connecting: 'status-warn',
    disconnected: 'status-err',
  }[wsState] ?? 'status-err';

  return (
    <div className="connection-status">
      <span className={`status-pill ${wsClass}`}>{wsLabel}</span>
      <span className={`status-pill ${deviceConnected ? 'status-ok' : 'status-err'}`}>
        {deviceConnected ? '● Device' : '○ Device'}
      </span>
    </div>
  );
}
