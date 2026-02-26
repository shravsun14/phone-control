package com.shravsun.phonecontrol

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * RemoteAccessibilityService provides gesture/touch injection via the Accessibility API.
 *
 * This service is the fallback injection method when Device Owner mode is not active.
 * It is also used by the Device Owner path because dispatchGesture() is the standard
 * high-level API for gesture injection.
 *
 * Enable via ADB (recommended):
 *   adb shell settings put secure enabled_accessibility_services \
 *     com.shravsun.phonecontrol/.RemoteAccessibilityService
 *   adb shell settings put secure accessibility_enabled 1
 *
 * Or via device Settings → Accessibility → Phone Control.
 */
class RemoteAccessibilityService : AccessibilityService() {

    private val tag = "RemoteAccessibilityService"

    override fun onServiceConnected() {
        Log.i(tag, "Accessibility service connected")
        InputManager.accessibilityServiceInstance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        Log.w(tag, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        Log.i(tag, "Accessibility service destroyed")
        InputManager.accessibilityServiceInstance = null
        super.onDestroy()
    }
}
