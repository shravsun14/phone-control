import React, { useRef, useEffect, useCallback } from 'react';

/**
 * RemoteDisplay renders JPEG frames received over WebSocket onto a canvas.
 * Touch/mouse events are mapped to normalized (0–1) coordinates and
 * sent back as TAP / SWIPE commands.
 */
export default function RemoteDisplay({ wsService, deviceConnected }) {
  const canvasRef = useRef(null);
  const pointerStart = useRef(null);

  // ── Frame rendering ───────────────────────────────────────────────────────
  useEffect(() => {
    const handler = (frameData) => {
      const canvas = canvasRef.current;
      if (!canvas) return;
      const ctx = canvas.getContext('2d');
      const img = new Image();
      img.onload = () => {
        canvas.width = img.width;
        canvas.height = img.height;
        ctx.drawImage(img, 0, 0);
        URL.revokeObjectURL(img.src);
      };
      // frameData.data is a base64 JPEG string
      const blob = base64ToBlob(frameData.data, 'image/jpeg');
      img.src = URL.createObjectURL(blob);
    };

    wsService.on('frame', handler);
    return () => wsService.off('frame', handler);
  }, [wsService]);

  // ── Coordinate helpers ────────────────────────────────────────────────────
  const getNormCoords = useCallback((e) => {
    const canvas = canvasRef.current;
    if (!canvas) return { x: 0, y: 0 };
    const rect = canvas.getBoundingClientRect();
    const clientX = e.clientX ?? e.touches?.[0]?.clientX ?? 0;
    const clientY = e.clientY ?? e.touches?.[0]?.clientY ?? 0;
    return {
      x: Math.max(0, Math.min(1, (clientX - rect.left) / rect.width)),
      y: Math.max(0, Math.min(1, (clientY - rect.top) / rect.height)),
    };
  }, []);

  // ── Pointer handlers ──────────────────────────────────────────────────────
  const onPointerDown = useCallback((e) => {
    e.preventDefault();
    pointerStart.current = { ...getNormCoords(e), time: Date.now() };
  }, [getNormCoords]);

  const onPointerUp = useCallback((e) => {
    e.preventDefault();
    if (!pointerStart.current || !deviceConnected) return;

    const end = getNormCoords(e);
    const start = pointerStart.current;
    const dx = Math.abs(end.x - start.x);
    const dy = Math.abs(end.y - start.y);
    const duration = Date.now() - start.time;

    if (dx < 0.01 && dy < 0.01) {
      if (duration > 500) {
        wsService.sendCommand({ type: 'LONG_PRESS', x: start.x, y: start.y });
      } else {
        wsService.sendCommand({ type: 'TAP', x: start.x, y: start.y });
      }
    } else {
      wsService.sendCommand({
        type: 'SWIPE',
        startX: start.x, startY: start.y,
        endX: end.x, endY: end.y,
        duration: Math.max(100, duration),
      });
    }
    pointerStart.current = null;
  }, [getNormCoords, deviceConnected, wsService]);

  return (
    <div className="remote-display-wrapper">
      {!deviceConnected && (
        <div className="display-placeholder">
          <p>Waiting for device…</p>
        </div>
      )}
      <canvas
        ref={canvasRef}
        className="remote-canvas"
        onMouseDown={onPointerDown}
        onMouseUp={onPointerUp}
        onTouchStart={onPointerDown}
        onTouchEnd={onPointerUp}
        style={{
          display: deviceConnected ? 'block' : 'none',
          userSelect: 'none',
          WebkitUserSelect: 'none',
          touchAction: 'none',
        }}
      />
    </div>
  );
}

function base64ToBlob(b64, mimeType) {
  const byteChars = atob(b64);
  const byteNums = new Array(byteChars.length);
  for (let i = 0; i < byteChars.length; i++) {
    byteNums[i] = byteChars.charCodeAt(i);
  }
  return new Blob([new Uint8Array(byteNums)], { type: mimeType });
}
