package com.shravsun.phonecontrol

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * BootReceiver restores the service state after a device reboot or app update.
 *
 * When the app is set as device owner, this receiver programmatically whitelists
 * RemoteAccessibilityService so it can be re-enabled without user interaction.
 */
class BootReceiver : BroadcastReceiver() {

    private val tag = "BootReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Log.i(tag, "Boot/update received; checking device owner status")
                tryPermitAccessibilityServiceAsDeviceOwner(context)
            }
        }
    }

    /**
     * As device owner, whitelist RemoteAccessibilityService so Android will allow
     * it to be re-enabled after reboots without additional ADB commands.
     */
    private fun tryPermitAccessibilityServiceAsDeviceOwner(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) {
            Log.d(tag, "Not device owner; skipping programmatic accessibility service setup")
            return
        }
        try {
            val adminComponent = ComponentName(context, DeviceAdminReceiver::class.java)
            val serviceComponent = ComponentName(context, RemoteAccessibilityService::class.java)
            dpm.setPermittedAccessibilityServices(
                adminComponent,
                listOf(serviceComponent.flattenToString())
            )
            Log.i(tag, "Permitted RemoteAccessibilityService as device owner")
        } catch (e: Exception) {
            Log.w(tag, "Failed to set permitted accessibility services", e)
        }
    }
}
