package com.shravsun.phonecontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * InputManager handles touch injection and key event delivery.
 *
 * Touch injection requires an AccessibilityService to be enabled.
 * Key events are dispatched via AccessibilityService as well.
 *
 * The service must be enabled in device Accessibility settings,
 * or granted automatically when the app is set as device owner / via ADB:
 *   adb shell settings put secure enabled_accessibility_services \
 *     com.shravsun.phonecontrol/.RemoteControlService
 */
class InputManager(private val context: Context) {

    private val tag = "InputManager"

    /** Reference to the active AccessibilityService instance (set by the service). */
    companion object {
        @Volatile
        var accessibilityServiceInstance: AccessibilityService? = null
    }

    /** Inject a tap at normalized coordinates (0.0–1.0). */
    fun tap(normX: Float, normY: Float) {
        val (x, y) = denormalize(normX, normY)
        Log.d(tag, "Tap at ($x, $y)")
        dispatchGesture(buildTapPath(x, y), durationMs = 50)
    }

    /** Inject a long press at normalized coordinates. */
    fun longPress(normX: Float, normY: Float) {
        val (x, y) = denormalize(normX, normY)
        Log.d(tag, "LongPress at ($x, $y)")
        dispatchGesture(buildTapPath(x, y), durationMs = 800)
    }

    /** Inject a swipe from start to end normalized coordinates. */
    fun swipe(
        startNormX: Float, startNormY: Float,
        endNormX: Float, endNormY: Float,
        durationMs: Long = 300
    ) {
        val (sx, sy) = denormalize(startNormX, startNormY)
        val (ex, ey) = denormalize(endNormX, endNormY)
        Log.d(tag, "Swipe ($sx,$sy) -> ($ex,$ey)")
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        dispatchGesture(path, durationMs)
    }

    /** Send a key event (e.g. KEYCODE_HOME, KEYCODE_BACK). */
    fun sendKeyEvent(keyCode: Int) {
        Log.d(tag, "KeyEvent: $keyCode")
        val service = accessibilityServiceInstance ?: run {
            Log.w(tag, "AccessibilityService not attached; key event dropped")
            return
        }
        service.performGlobalAction(
            when (keyCode) {
                KeyEvent.KEYCODE_HOME -> AccessibilityService.GLOBAL_ACTION_HOME
                KeyEvent.KEYCODE_BACK -> AccessibilityService.GLOBAL_ACTION_BACK
                KeyEvent.KEYCODE_APP_SWITCH -> AccessibilityService.GLOBAL_ACTION_RECENTS
                KeyEvent.KEYCODE_NOTIFICATION -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                else -> {
                    Log.w(tag, "Unhandled keyCode: $keyCode")
                    return
                }
            }
        )
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private fun dispatchGesture(path: Path, durationMs: Long) {
        val service = accessibilityServiceInstance ?: run {
            Log.w(tag, "AccessibilityService not attached; gesture dropped")
            return
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        service.dispatchGesture(gesture, null, null)
    }

    private fun buildTapPath(x: Float, y: Float) = Path().apply { moveTo(x, y) }

    private fun denormalize(normX: Float, normY: Float): Pair<Float, Float> {
        val dm = context.resources.displayMetrics
        return Pair(normX * dm.widthPixels, normY * dm.heightPixels)
    }
}

/**
 * Minimal AccessibilityService stub.
 * Register this (or RemoteControlService extending it) in the manifest.
 */
class PhoneControlAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        InputManager.accessibilityServiceInstance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        InputManager.accessibilityServiceInstance = null
        super.onDestroy()
    }
}
