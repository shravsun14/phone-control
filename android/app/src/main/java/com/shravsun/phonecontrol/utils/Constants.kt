package com.shravsun.phonecontrol.utils

object Constants {
    // WebSocket
    const val WS_RECONNECT_DELAY_MS = 2_000L
    const val WS_MAX_RECONNECT_DELAY_MS = 30_000L
    const val WS_RECONNECT_MULTIPLIER = 1.5
    const val WS_PING_INTERVAL_MS = 20_000L
    const val WS_CONNECT_TIMEOUT_MS = 10_000L

    // Screen capture
    const val SCREEN_JPEG_QUALITY = 50          // 0-100, lower = smaller frames
    const val SCREEN_MAX_FPS = 15
    const val SCREEN_SCALE_FACTOR = 0.5f        // Scale down before encoding

    // Notifications
    const val NOTIFICATION_CHANNEL_ID = "phone_control_service"
    const val NOTIFICATION_ID = 1001
    const val NOTIFICATION_CHANNEL_NAME = "Phone Control Service"

    // Intent extras
    const val EXTRA_WS_URL = "extra_ws_url"
    const val EXTRA_PASSWORD = "extra_password"
    const val EXTRA_MEDIA_PROJECTION_RESULT_CODE = "extra_mp_result_code"
    const val EXTRA_MEDIA_PROJECTION_RESULT_DATA = "extra_mp_result_data"

    // Request codes
    const val REQUEST_MEDIA_PROJECTION = 100
    const val REQUEST_OVERLAY_PERMISSION = 101
    const val REQUEST_DEVICE_ADMIN = 102

    // Commands
    const val CMD_SCREEN_FRAME = "SCREEN_FRAME"
    const val CMD_TAP = "TAP"
    const val CMD_SWIPE = "SWIPE"
    const val CMD_LONG_PRESS = "LONG_PRESS"
    const val CMD_KEY_EVENT = "KEY_EVENT"
    const val CMD_LOCK = "LOCK"
    const val CMD_UNLOCK = "UNLOCK"
    const val CMD_GET_INFO = "GET_INFO"
    const val CMD_START_STREAM = "START_STREAM"
    const val CMD_STOP_STREAM = "STOP_STREAM"
    const val CMD_KEYLOG_EVENT = "KEYLOG_EVENT"

    // Message types
    const val MSG_TYPE_COMMAND = "command"
    const val MSG_TYPE_RESPONSE = "response"
    const val MSG_TYPE_FRAME = "frame"
    const val MSG_TYPE_AUTH = "auth"
    const val MSG_TYPE_HANDSHAKE = "handshake"
    const val MSG_TYPE_ERROR = "error"

    // Roles
    const val ROLE_DEVICE = "device"
    const val ROLE_CLIENT = "client"

    // Shared prefs
    const val PREFS_NAME = "phone_control_prefs"
    const val PREF_WS_URL = "pref_ws_url"
    const val PREF_AUTO_START = "pref_auto_start"

    // Wake lock tag
    const val WAKE_LOCK_TAG = "PhoneControl::RemoteControlWakeLock"
    const val WAKE_LOCK_TIMEOUT_MS = 12 * 60 * 60 * 1000L  // 12 hours

    // Injection mode flags
    // Set USE_DEVICE_OWNER = true to attempt Device Owner injection first (requires
    //   adb shell dpm set-device-owner com.shravsun.phonecontrol/.DeviceAdminReceiver)
    // Falls back to AccessibilityService automatically if device owner is not active.
    const val USE_DEVICE_OWNER = true
    const val LOG_INJECTION_MODE = true
}
