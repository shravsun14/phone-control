package com.shravsun.phonecontrol

import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * DeviceAdminReceiver handles device admin / device owner lifecycle callbacks.
 *
 * One-time ADB setup to set as device owner (do this before adding a Google account):
 *   adb shell dpm set-device-owner com.shravsun.phonecontrol/.DeviceAdminReceiver
 *
 * As device owner the app can inject input events without user interaction and
 * the AccessibilityService can be enabled programmatically.
 */
class DeviceAdminReceiver : android.app.admin.DeviceAdminReceiver() {

    private val tag = "DeviceAdminReceiver"

    override fun onEnabled(context: Context, intent: Intent) {
        Log.i(tag, "Device admin enabled")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Log.i(tag, "Device admin disabled")
    }

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        Log.i(tag, "Profile provisioning complete")
    }
}
