package com.shravsun.phonecontrol

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.shravsun.phonecontrol.databinding.ActivityMainBinding
import com.shravsun.phonecontrol.utils.Constants

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SharedPreferences
    private lateinit var projectionManager: MediaProjectionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        restoreSavedValues()
        setupListeners()
        updateStatusUI(RemoteControlService.isRunning)
    }

    override fun onResume() {
        super.onResume()
        updateStatusUI(RemoteControlService.isRunning)
    }

    private fun restoreSavedValues() {
        val savedUrl = prefs.getString(Constants.PREF_WS_URL, "")
        if (!savedUrl.isNullOrEmpty()) {
            binding.etWsUrl.setText(savedUrl)
        }
    }

    private fun setupListeners() {
        binding.btnConnect.setOnClickListener {
            val url = binding.etWsUrl.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (url.isEmpty()) {
                binding.etWsUrl.error = getString(R.string.error_url_required)
                return@setOnClickListener
            }
            if (password.isEmpty()) {
                binding.etPassword.error = getString(R.string.error_password_required)
                return@setOnClickListener
            }

            prefs.edit().putString(Constants.PREF_WS_URL, url).apply()
            requestMediaProjection(url, password)
        }

        binding.btnDisconnect.setOnClickListener {
            stopRemoteService()
        }
    }

    private fun requestMediaProjection(wsUrl: String, password: String) {
        val intent = projectionManager.createScreenCaptureIntent()
        // Store for use in onActivityResult
        pendingWsUrl = wsUrl
        pendingPassword = password
        @Suppress("DEPRECATION")
        startActivityForResult(intent, Constants.REQUEST_MEDIA_PROJECTION)
    }

    @Deprecated("Using deprecated API for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == Constants.REQUEST_MEDIA_PROJECTION) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                startRemoteService(resultCode, data)
            } else {
                Toast.makeText(this, R.string.error_projection_denied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startRemoteService(resultCode: Int, projectionData: Intent) {
        val intent = Intent(this, RemoteControlService::class.java).apply {
            putExtra(Constants.EXTRA_WS_URL, pendingWsUrl)
            putExtra(Constants.EXTRA_PASSWORD, pendingPassword)
            putExtra(Constants.EXTRA_MEDIA_PROJECTION_RESULT_CODE, resultCode)
            putExtra(Constants.EXTRA_MEDIA_PROJECTION_RESULT_DATA, projectionData)
        }
        startForegroundService(intent)
        updateStatusUI(true)
        pendingWsUrl = null
        pendingPassword = null
    }

    private fun stopRemoteService() {
        stopService(Intent(this, RemoteControlService::class.java))
        updateStatusUI(false)
    }

    private fun updateStatusUI(running: Boolean) {
        if (running) {
            binding.tvStatus.text = getString(R.string.status_connected)
            binding.tvStatus.setTextColor(getColor(android.R.color.holo_green_dark))
            binding.btnConnect.visibility = View.GONE
            binding.btnDisconnect.visibility = View.VISIBLE
        } else {
            binding.tvStatus.text = getString(R.string.status_disconnected)
            binding.tvStatus.setTextColor(getColor(android.R.color.holo_red_dark))
            binding.btnConnect.visibility = View.VISIBLE
            binding.btnDisconnect.visibility = View.GONE
        }
    }

    companion object {
        private var pendingWsUrl: String? = null
        private var pendingPassword: String? = null
    }
}
