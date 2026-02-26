package com.shravsun.phonecontrol

import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.shravsun.phonecontrol.utils.Constants
import kotlinx.coroutines.*
import okhttp3.*
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class WebSocketManager(
    private val wsUrl: String,
    private val password: String,
    private val encryptionManager: EncryptionManager,
    private val onCommandReceived: (JsonObject) -> Unit,
    private val onFrameRequested: () -> ByteArray?
) {
    private val tag = "WebSocketManager"
    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttp.client
    private var webSocket: WebSocket? = null
    private var reconnectDelayMs = Constants.WS_RECONNECT_DELAY_MS
    private val isConnected = AtomicBoolean(false)
    private val shouldReconnect = AtomicBoolean(true)

    private var frameStreamJob: Job? = null

    fun connect() {
        shouldReconnect.set(true)
        attemptConnect()
    }

    fun disconnect() {
        shouldReconnect.set(false)
        frameStreamJob?.cancel()
        webSocket?.close(1000, "Client disconnected")
        webSocket = null
        scope.cancel()
        Log.i(tag, "Disconnected")
    }

    private fun attemptConnect() {
        scope.launch {
            Log.i(tag, "Connecting to $wsUrl")
            val request = Request.Builder().url(wsUrl).build()
            webSocket = client.newWebSocket(request, createListener())
        }
    }

    private fun createListener() = object : WebSocketListener() {
        override fun onOpen(ws: WebSocket, response: Response) {
            isConnected.set(true)
            reconnectDelayMs = Constants.WS_RECONNECT_DELAY_MS
            Log.i(tag, "WebSocket connected")
            sendHandshake(ws)
        }

        override fun onMessage(ws: WebSocket, text: String) {
            try {
                val envelope = gson.fromJson(text, JsonObject::class.java)
                val msgType = envelope.get("type")?.asString ?: return

                val payload = when (msgType) {
                    Constants.MSG_TYPE_HANDSHAKE -> {
                        handleHandshake(envelope)
                        return
                    }
                    else -> {
                        val encryptedData = envelope.get("data")?.asString ?: return
                        val decrypted = encryptionManager.decrypt(encryptedData) ?: run {
                            Log.w(tag, "Failed to decrypt message")
                            return
                        }
                        gson.fromJson(decrypted, JsonObject::class.java)
                    }
                }

                when (msgType) {
                    Constants.MSG_TYPE_COMMAND -> onCommandReceived(payload)
                    Constants.CMD_START_STREAM -> startFrameStream(ws)
                    Constants.CMD_STOP_STREAM -> frameStreamJob?.cancel()
                    else -> Log.w(tag, "Unknown message type: $msgType")
                }
            } catch (e: Exception) {
                Log.e(tag, "Error processing message", e)
            }
        }

        override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
            isConnected.set(false)
            Log.e(tag, "WebSocket failure: ${t.message}")
            scheduleReconnect()
        }

        override fun onClosed(ws: WebSocket, code: Int, reason: String) {
            isConnected.set(false)
            Log.i(tag, "WebSocket closed: $code $reason")
            if (code != 1000) scheduleReconnect()
        }
    }

    private fun sendHandshake(ws: WebSocket) {
        val pubKeyB64 = Base64.encodeToString(encryptionManager.publicKey, Base64.NO_WRAP)
        val msg = gson.toJson(mapOf(
            "type" to Constants.MSG_TYPE_HANDSHAKE,
            "role" to Constants.ROLE_DEVICE,
            "publicKey" to pubKeyB64,
            "deviceSecret" to password   // password field doubles as the shared device secret
        ))
        ws.send(msg)
    }

    private fun handleHandshake(envelope: JsonObject) {
        val peerPubKeyB64 = envelope.get("publicKey")?.asString ?: return
        val peerPubKey = Base64.decode(peerPubKeyB64, Base64.NO_WRAP)
        encryptionManager.setRemotePublicKey(peerPubKey)
        Log.i(tag, "Handshake complete, shared secret established")
    }

    fun sendFrame(frameBytes: ByteArray) {
        if (!isConnected.get()) return
        val b64 = Base64.encodeToString(frameBytes, Base64.NO_WRAP)
        val payload = gson.toJson(mapOf("data" to b64))
        val encrypted = encryptionManager.encrypt(payload) ?: return
        val msg = gson.toJson(mapOf(
            "type" to Constants.MSG_TYPE_FRAME,
            "data" to encrypted
        ))
        webSocket?.send(msg)
    }

    fun sendResponse(commandId: String, result: Map<String, Any?>) {
        if (!isConnected.get()) return
        val payload = gson.toJson(result + mapOf("commandId" to commandId))
        val encrypted = encryptionManager.encrypt(payload) ?: return
        val msg = gson.toJson(mapOf(
            "type" to Constants.MSG_TYPE_RESPONSE,
            "data" to encrypted
        ))
        webSocket?.send(msg)
    }

    private fun startFrameStream(ws: WebSocket) {
        frameStreamJob?.cancel()
        val intervalMs = (1000L / Constants.SCREEN_MAX_FPS)
        frameStreamJob = scope.launch {
            while (isActive && isConnected.get()) {
                val frame = onFrameRequested()
                if (frame != null) sendFrame(frame)
                delay(intervalMs)
            }
        }
    }

    private fun scheduleReconnect() {
        if (!shouldReconnect.get()) return
        scope.launch {
            Log.i(tag, "Reconnecting in ${reconnectDelayMs}ms")
            delay(reconnectDelayMs)
            reconnectDelayMs = minOf(
                (reconnectDelayMs * Constants.WS_RECONNECT_MULTIPLIER).toLong(),
                Constants.WS_MAX_RECONNECT_DELAY_MS
            )
            attemptConnect()
        }
    }
}

/** Singleton OkHttpClient with sensible timeouts. */
private object OkHttp {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(Constants.WS_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)   // no read timeout for WS
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(Constants.WS_PING_INTERVAL_MS, TimeUnit.MILLISECONDS)
        .build()
}
