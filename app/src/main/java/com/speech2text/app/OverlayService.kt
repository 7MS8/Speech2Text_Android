package com.speech2text.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.speech2text.app.voice.AcousticBufferFormat
import com.speech2text.app.voice.LanguagePackRegistry
import com.speech2text.app.voice.SilenceDetector
import com.speech2text.app.voice.VoiceLanguagePack
import com.speech2text.app.voice.VoskTranscriber
import com.speech2text.app.voice.mergeShortArrays
import com.speech2text.app.voice.shortArrayToPcmBytes
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.hypot

/**
 * Haelt einen schwebenden Aufnahme-Button ueber allen anderen Apps am Leben
 * (als Foreground-Service, damit Android ihn nicht killt). Ein Tap startet
 * die Aufnahme (Button wird zum roten REC-Kreis); ein zweiter Tap oder eine
 * erkannte Sprechpause stoppt sie automatisch, transkribiert offline via
 * Vosk und legt den Text in die Zwischenablage.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var buttonView: ImageView
    private lateinit var params: WindowManager.LayoutParams
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val transcriber by lazy { VoskTranscriber(applicationContext, LanguagePrefs.load(applicationContext)) }

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile private var isRecording = false
    private var recordingStartMs = 0L
    private var collectedChunks: ArrayList<ShortArray>? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        addOverlayButton()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TOGGLE_LANGUAGE) {
            toggleLanguage()
        }
        return START_STICKY
    }

    // ── Foreground-Notification ─────────────────────────────────────────────

    private fun startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                NOTIF_CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val notification = buildNotification(transcriber.currentPack())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(activePack: VoiceLanguagePack): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val nextPack = LanguagePackRegistry.next(activePack)
        val toggleIntent = PendingIntent.getService(
            this, 0,
            Intent(this, OverlayService::class.java).setAction(ACTION_TOGGLE_LANGUAGE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, NOTIF_CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text, activePack.displayName))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.notif_action_switch_to, nextPack.displayName), toggleIntent)
            .setOngoing(true)
            .build()
    }

    private fun toggleLanguage() {
        if (isRecording) return
        val next = LanguagePackRegistry.next(transcriber.currentPack())
        transcriber.setLanguagePack(next)
        LanguagePrefs.save(this, next)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIF_ID, buildNotification(next))
    }

    // ── Floating Button ──────────────────────────────────────────────────────

    private fun addOverlayButton() {
        buttonView = ImageView(this).apply {
            setImageResource(R.drawable.ic_mic)
            setBackgroundResource(R.drawable.bg_circle_idle)
            val pad = dp(14)
            setPadding(pad, pad, pad, pad)
        }

        val size = dp(56)
        params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(300)
        }

        attachDragAndTapHandling()
        windowManager.addView(buttonView, params)
    }

    private fun attachDragAndTapHandling() {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var downTimeMs = 0L

        buttonView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    downTimeMs = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(v, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = hypot((event.rawX - initialTouchX).toDouble(), (event.rawY - initialTouchY).toDouble())
                    val duration = System.currentTimeMillis() - downTimeMs
                    if (moved < CLICK_DRAG_TOLERANCE_PX && duration < CLICK_MAX_DURATION_MS) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }
        buttonView.setOnClickListener { onButtonTapped() }
    }

    private fun onButtonTapped() {
        if (isRecording) stopRecordingAndTranscribe() else startRecording()
    }

    private fun setButtonState(recording: Boolean) {
        if (recording) {
            buttonView.setImageDrawable(null)
            buttonView.setBackgroundResource(R.drawable.bg_circle_recording)
        } else {
            buttonView.setImageResource(R.drawable.ic_mic)
            buttonView.setBackgroundResource(R.drawable.bg_circle_idle)
        }
    }

    // ── Aufnahme ─────────────────────────────────────────────────────────────

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, R.string.toast_mic_missing, Toast.LENGTH_SHORT).show()
            return
        }

        val sampleRate = AcousticBufferFormat.SAMPLE_RATE_HZ
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val bufSize = maxOf(minBuf, AcousticBufferFormat.RECORDING_FRAME_SAMPLES * 2 * 4)
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC, sampleRate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }

        setButtonState(recording = true)
        isRecording = true
        recordingStartMs = System.currentTimeMillis()
        audioRecord = record

        val chunks = ArrayList<ShortArray>()
        collectedChunks = chunks
        val silenceDetector = SilenceDetector()

        record.startRecording()
        recordingThread = Thread {
            val frame = ShortArray(AcousticBufferFormat.RECORDING_FRAME_SAMPLES)
            while (isRecording) {
                val read = record.read(frame, 0, frame.size)
                if (read <= 0) continue
                val chunk = frame.copyOf(read)
                synchronized(chunks) { chunks.add(chunk) }

                val durationMs = read * 1000L / sampleRate
                val silenceDone = silenceDetector.accept(chunk, durationMs)
                val tooLong = System.currentTimeMillis() - recordingStartMs > MAX_RECORDING_MS
                if (silenceDone || tooLong) {
                    mainHandler.post { stopRecordingAndTranscribe() }
                    break
                }
            }
        }.apply { name = "OverlayRecorder"; start() }
    }

    private fun stopRecordingAndTranscribe() {
        if (!isRecording) return
        isRecording = false

        val record = audioRecord
        audioRecord = null
        recordingThread?.join(300)
        recordingThread = null
        try { record?.stop() } catch (_: Throwable) {}
        record?.release()

        setButtonState(recording = false)

        val chunks = collectedChunks ?: ArrayList()
        collectedChunks = null
        val pcm = mergeShortArrays(chunks)

        executor.execute {
            val result = transcriber.transcribe(shortArrayToPcmBytes(pcm))
            val text = result?.text.orEmpty().trim()
            mainHandler.post {
                if (text.isBlank()) {
                    Toast.makeText(this, R.string.toast_no_speech, Toast.LENGTH_SHORT).show()
                } else {
                    copyToClipboard(text)
                    Toast.makeText(this, getString(R.string.toast_copied, text), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("speech2text", text))
    }

    override fun onDestroy() {
        super.onDestroy()
        isRecording = false
        recordingThread?.join(300)
        try { audioRecord?.stop() } catch (_: Throwable) {}
        audioRecord?.release()
        executor.shutdown()
        transcriber.close()
        if (::buttonView.isInitialized) {
            try { windowManager.removeView(buttonView) } catch (_: Throwable) {}
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val NOTIF_CHANNEL_ID = "speech2text_overlay"
        private const val NOTIF_ID = 1
        private const val ACTION_TOGGLE_LANGUAGE = "com.speech2text.app.action.TOGGLE_LANGUAGE"
        private const val CLICK_DRAG_TOLERANCE_PX = 16f
        private const val CLICK_MAX_DURATION_MS = 250L
        private const val MAX_RECORDING_MS = 60_000L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
