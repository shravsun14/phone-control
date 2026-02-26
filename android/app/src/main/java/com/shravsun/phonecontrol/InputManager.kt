package com.shravsun.phonecontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.graphics.Path
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent

/**
 * InputManager handles touch injection and key event delivery using two modes:
 *
 * 1. **Device Owner mode** (primary): Injects raw input events via the hidden
 *    android.hardware.input.InputManager API. Works on locked screen and requires
 *    the app to be set as device owner:
 *      adb shell dpm set-device-owner com.shravsun.phonecontrol/.DeviceAdminReceiver
 *
 * 2. **Accessibility Service mode** (fallback): Dispatches gestures via
 *    AccessibilityService.dispatchGesture(). Requires the service to be enabled in
 *    device Accessibility settings or via ADB:
 *      adb shell settings put secure enabled_accessibility_services \
 *        com.shravsun.phonecontrol/.RemoteAccessibilityService
 */
class InputManager(private val context: Context) {

    private val tag = "InputManager"
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    /** Reference to the active AccessibilityService instance (set by RemoteAccessibilityService). */
    companion object {
        @Volatile
        var accessibilityServiceInstance: AccessibilityService? = null

        /** android.hardware.input.InputManager.INJECT_INPUT_EVENT_MODE_ASYNC */
        private const val INJECT_INPUT_EVENT_MODE_ASYNC = 0
    }

    private val isDeviceOwner: Boolean
        get() = dpm.isDeviceOwnerApp(context.packageName)

    /** Inject a tap at normalized coordinates (0.0–1.0). */
    fun tap(normX: Float, normY: Float) {
        val (x, y) = denormalize(normX, normY)
        Log.d(tag, "Tap at ($x, $y) [mode: ${injectionMode()}]")
        if (isDeviceOwner && injectTapDeviceOwner(x, y, holdMs = 50)) return
        dispatchGestureViaAccessibility(buildTapPath(x, y), durationMs = 50)
    }

    /** Inject a long press at normalized coordinates. */
    fun longPress(normX: Float, normY: Float) {
        val (x, y) = denormalize(normX, normY)
        Log.d(tag, "LongPress at ($x, $y) [mode: ${injectionMode()}]")
        if (isDeviceOwner && injectTapDeviceOwner(x, y, holdMs = 800)) return
        dispatchGestureViaAccessibility(buildTapPath(x, y), durationMs = 800)
    }

    /** Inject a swipe from start to end normalized coordinates. */
    fun swipe(
        startNormX: Float, startNormY: Float,
        endNormX: Float, endNormY: Float,
        durationMs: Long = 300
    ) {
        val (sx, sy) = denormalize(startNormX, startNormY)
        val (ex, ey) = denormalize(endNormX, endNormY)
        Log.d(tag, "Swipe ($sx,$sy) -> ($ex,$ey) [mode: ${injectionMode()}]")
        if (isDeviceOwner && injectSwipeDeviceOwner(sx, sy, ex, ey, durationMs)) return
        val path = Path().apply { moveTo(sx, sy); lineTo(ex, ey) }
        dispatchGestureViaAccessibility(path, durationMs)
    }

    /** Send a key event (e.g. KEYCODE_HOME, KEYCODE_BACK). */
    fun sendKeyEvent(keyCode: Int) {
        Log.d(tag, "KeyEvent: $keyCode [mode: ${injectionMode()}]")
        if (isDeviceOwner && injectKeyEventDeviceOwner(keyCode)) return
        sendKeyViaAccessibility(keyCode)
    }

    // ── Device Owner injection (via hidden android.hardware.input.InputManager API) ──

    private fun injectTapDeviceOwner(x: Float, y: Float, holdMs: Long): Boolean {
        val now = SystemClock.uptimeMillis()
        // DOWN and UP eventTime encode the touch duration; no thread sleep needed.
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
            .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
        val up = MotionEvent.obtain(now, now + holdMs, MotionEvent.ACTION_UP, x, y, 0)
            .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
        return try {
            injectInputEvent(down)
            injectInputEvent(up)
            true
        } catch (e: Exception) {
            Log.w(tag, "Device owner tap injection failed, falling back to AccessibilityService: ${e.message}")
            false
        } finally {
            down.recycle()
            up.recycle()
        }
    }

    private fun injectSwipeDeviceOwner(
        sx: Float, sy: Float,
        ex: Float, ey: Float,
        durationMs: Long
    ): Boolean {
        val now = SystemClock.uptimeMillis()
        val steps = maxOf(2, (durationMs / 16).toInt())
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, sx, sy, 0)
            .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
        return try {
            injectInputEvent(down)
            for (i in 1 until steps) {
                val t = now + durationMs * i / steps
                val mx = sx + (ex - sx) * i / steps
                val my = sy + (ey - sy) * i / steps
                val move = MotionEvent.obtain(now, t, MotionEvent.ACTION_MOVE, mx, my, 0)
                    .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
                injectInputEvent(move)
                move.recycle()
            }
            val up = MotionEvent.obtain(now, now + durationMs, MotionEvent.ACTION_UP, ex, ey, 0)
                .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
            injectInputEvent(up)
            up.recycle()
            true
        } catch (e: Exception) {
            Log.w(tag, "Device owner swipe injection failed, falling back to AccessibilityService: ${e.message}")
            false
        } finally {
            down.recycle()
        }
    }

    private fun injectKeyEventDeviceOwner(keyCode: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        return try {
            injectInputEvent(down)
            injectInputEvent(up)
            true
        } catch (e: Exception) {
            Log.w(tag, "Device owner key injection failed, falling back to AccessibilityService: ${e.message}")
            false
        }
    }

    /** Calls the hidden android.hardware.input.InputManager.injectInputEvent() via reflection. */
    @Throws(Exception::class)
    private fun injectInputEvent(event: InputEvent) {
        val imClass = Class.forName("android.hardware.input.InputManager")
        val getInstance = imClass.getMethod("getInstance")
        val im = getInstance.invoke(null)
        val inject = imClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.java)
        inject.invoke(im, event, INJECT_INPUT_EVENT_MODE_ASYNC)
    }

    // ── Accessibility Service injection ──────────────────────────────────────

    private fun dispatchGestureViaAccessibility(path: Path, durationMs: Long) {
        val service = accessibilityServiceInstance ?: run {
            Log.w(tag, "No injection method available (DeviceOwner=$isDeviceOwner, AccessibilityService not attached); gesture dropped")
            return
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        service.dispatchGesture(gesture, null, null)
    }

    private fun sendKeyViaAccessibility(keyCode: Int) {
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

    private fun injectionMode() = if (isDeviceOwner) "DeviceOwner" else "AccessibilityService"

    private fun buildTapPath(x: Float, y: Float) = Path().apply { moveTo(x, y) }

    private fun denormalize(normX: Float, normY: Float): Pair<Float, Float> {
        val dm = context.resources.displayMetrics
        return Pair(normX * dm.widthPixels, normY * dm.heightPixels)
    }
}
