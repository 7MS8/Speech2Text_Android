package com.speech2text.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * Richtet die drei Berechtigungen ein, die der Overlay-Button braucht
 * (Mikrofon, "Über anderen Apps anzeigen", Benachrichtigungen), und
 * startet/stoppt danach den OverlayService.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var actionButton: Button
    private lateinit var stopButton: Button

    private val requestAudioPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshUi() }
    private val requestNotifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshUi() }
    private val overlaySettingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refreshUi() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        actionButton = findViewById(R.id.actionButton)
        stopButton = findViewById(R.id.stopButton)

        actionButton.setOnClickListener { requestNextMissingPermission() }
        stopButton.setOnClickListener {
            OverlayService.stop(this)
            refreshUi()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val audioGranted = hasAudioPermission()
        val overlayGranted = Settings.canDrawOverlays(this)
        val notifGranted = hasNotificationPermission()
        val allGranted = audioGranted && overlayGranted && notifGranted

        stopButton.isEnabled = allGranted

        if (allGranted) {
            statusText.text = getString(R.string.status_running)
            actionButton.text = getString(R.string.action_restart)
            OverlayService.start(this)
        } else {
            actionButton.text = getString(R.string.action_grant)
            statusText.text = buildString {
                append(getString(R.string.status_missing))
                if (!audioGranted) append("\n• ").append(getString(R.string.perm_audio))
                if (!overlayGranted) append("\n• ").append(getString(R.string.perm_overlay))
                if (!notifGranted) append("\n• ").append(getString(R.string.perm_notif))
            }
        }
    }

    private fun requestNextMissingPermission() {
        when {
            !hasNotificationPermission() ->
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            !hasAudioPermission() ->
                requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
            !Settings.canDrawOverlays(this) -> {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                overlaySettingsLauncher.launch(intent)
            }
            else -> refreshUi()
        }
    }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
}
