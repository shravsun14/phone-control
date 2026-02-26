package com.shravsun.phonecontrol

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.util.Log

/**
 * LockScreenManager provides device lock/unlock capabilities.
 *
 * Lock uses DevicePolicyManager (requires device admin or device owner).
 * Unlock dismisses the keyguard via KeyguardManager for the app session.
 *
 * NOTE: This does NOT interact with the user's PIN/pattern/password.
 * It uses the device admin API to lock the screen and KeyguardManager
 * to dismiss the lock screen for trusted app contexts only.
 */
class LockScreenManager(private val context: Context) {

    private val tag = "LockScreenManager"

    private val keyguardManager =
        context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val devicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val adminComponent = ComponentName(context, DeviceAdminReceiver::class.java)

    /** Returns true if device admin is active for this app. */
    val isAdminActive: Boolean
        get() = devicePolicyManager.isAdminActive(adminComponent)

    /**
     * Lock the screen immediately using DevicePolicyManager.
     * Requires device admin to be active.
     */
    fun lockScreen(): Boolean {
        if (!isAdminActive) {
            Log.w(tag, "Device admin not active; cannot lock screen")
            return false
        }
        return try {
            devicePolicyManager.lockNow()
            Log.i(tag, "Screen locked")
            true
        } catch (e: SecurityException) {
            Log.e(tag, "Lock failed: ${e.message}")
            false
        }
    }

    /**
     * Dismiss the keyguard (non-secure) so the remote session can continue
     * after the screen turns off.  Does NOT bypass a secure lock screen (PIN/pattern).
     */
    fun dismissKeyguard(activity: android.app.Activity, onDismissed: () -> Unit) {
        keyguardManager.requestDismissKeyguard(activity, object :
            KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                Log.i(tag, "Keyguard dismissed")
                onDismissed()
            }
            override fun onDismissCancelled() {
                Log.w(tag, "Keyguard dismiss cancelled")
            }
            override fun onDismissError() {
                Log.e(tag, "Keyguard dismiss error")
            }
        })
    }

    /** Whether the keyguard is currently shown (device locked). */
    val isLocked: Boolean
        get() = keyguardManager.isKeyguardLocked
}
