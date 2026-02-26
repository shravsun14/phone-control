package com.shravsun.phonecontrol

import android.util.Log
import android.view.KeyEvent
import com.google.gson.JsonObject
import com.shravsun.phonecontrol.utils.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * CommandExecutor receives commands from the WebSocket layer,
 * validates them, and dispatches to the appropriate manager.
 */
class CommandExecutor(
    private val screenCaptureManager: ScreenCaptureManager,
    private val inputManager: InputManager
) {
    private val tag = "CommandExecutor"
    private val scope = CoroutineScope(Dispatchers.Default)
    private val commandQueue = Channel<JsonObject>(capacity = Channel.BUFFERED)

    init {
        scope.launch {
            for (command in commandQueue) {
                processCommand(command)
            }
        }
    }

    /** Enqueue a command for processing. Non-blocking. */
    fun execute(command: JsonObject) {
        commandQueue.trySend(command)
    }

    private fun processCommand(command: JsonObject) {
        val type = command.get("type")?.asString ?: run {
            Log.w(tag, "Command missing 'type' field")
            return
        }
        Log.d(tag, "Processing command: $type")

        try {
            when (type) {
                Constants.CMD_TAP -> {
                    val x = command.get("x")?.asFloat ?: return
                    val y = command.get("y")?.asFloat ?: return
                    inputManager.tap(x, y)
                }
                Constants.CMD_LONG_PRESS -> {
                    val x = command.get("x")?.asFloat ?: return
                    val y = command.get("y")?.asFloat ?: return
                    inputManager.longPress(x, y)
                }
                Constants.CMD_SWIPE -> {
                    val startX = command.get("startX")?.asFloat ?: return
                    val startY = command.get("startY")?.asFloat ?: return
                    val endX = command.get("endX")?.asFloat ?: return
                    val endY = command.get("endY")?.asFloat ?: return
                    val duration = command.get("duration")?.asLong ?: 300L
                    inputManager.swipe(startX, startY, endX, endY, duration)
                }
                Constants.CMD_KEY_EVENT -> {
                    val keyCode = command.get("keyCode")?.asInt ?: return
                    inputManager.sendKeyEvent(keyCode)
                }
                Constants.CMD_START_STREAM -> {
                    screenCaptureManager.startCapture()
                    Log.i(tag, "Screen stream started")
                }
                Constants.CMD_STOP_STREAM -> {
                    Log.i(tag, "Screen stream stopped")
                }
                Constants.CMD_GET_INFO -> {
                    // Device info is sent back via WebSocket by the caller
                    Log.i(tag, "GET_INFO command received")
                }
                Constants.CMD_LOCK -> {
                    // Requires device admin — handled by LockScreenManager
                    Log.i(tag, "LOCK command received")
                }
                Constants.CMD_UNLOCK -> {
                    Log.i(tag, "UNLOCK command received")
                }
                else -> Log.w(tag, "Unknown command type: $type")
            }
        } catch (e: Exception) {
            Log.e(tag, "Error processing command '$type'", e)
        }
    }
}
