package com.shravsun.phonecontrol

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.shravsun.phonecontrol.utils.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class RemoteControlService : Service() {

    private val tag = "RemoteControlService"
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var webSocketManager: WebSocketManager
    private lateinit var screenCaptureManager: ScreenCaptureManager
    private lateinit var inputManager: InputManager
    private lateinit var encryptionManager: EncryptionManager
    private lateinit var commandExecutor: CommandExecutor

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(Constants.NOTIFICATION_ID, buildNotification())

        val wsUrl = intent?.getStringExtra(Constants.EXTRA_WS_URL) ?: return START_NOT_STICKY
        val password = intent.getStringExtra(Constants.EXTRA_PASSWORD) ?: return START_NOT_STICKY
        val resultCode = intent.getIntExtra(Constants.EXTRA_MEDIA_PROJECTION_RESULT_CODE, -1)
        val projectionData = intent.getParcelableExtra<Intent>(Constants.EXTRA_MEDIA_PROJECTION_RESULT_DATA)
            ?: return START_NOT_STICKY

        serviceScope.launch {
            try {
                encryptionManager = EncryptionManager()
                inputManager = InputManager(applicationContext)
                screenCaptureManager = ScreenCaptureManager(applicationContext, resultCode, projectionData)
                commandExecutor = CommandExecutor(screenCaptureManager, inputManager)
                webSocketManager = WebSocketManager(
                    wsUrl = wsUrl,
                    password = password,
                    encryptionManager = encryptionManager,
                    onCommandReceived = { command -> commandExecutor.execute(command) },
                    onFrameRequested = { screenCaptureManager.captureFrame() }
                )
                webSocketManager.connect()
            } catch (e: Exception) {
                Log.e(tag, "Service initialization failed", e)
                stopSelf()
            }
        }

        return START_REDELIVER_INTENT
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        serviceScope.cancel()
        if (::webSocketManager.isInitialized) webSocketManager.disconnect()
        if (::screenCaptureManager.isInitialized) screenCaptureManager.release()
        if (::wakeLock.isInitialized && wakeLock.isHeld) wakeLock.release()
        Log.i(tag, "RemoteControlService destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            Constants.WAKE_LOCK_TAG
        ).apply { acquire(/* 12 hours */ 12 * 60 * 60 * 1000L) }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            Constants.NOTIFICATION_CHANNEL_ID,
            Constants.NOTIFICATION_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Phone Control remote session"
            setShowBadge(false)
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
