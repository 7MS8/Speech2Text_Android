package com.speech2text.app.voice

import kotlin.math.sqrt

/**
 * Streaming-Stille-Erkennung: bekommt PCM-Chunks waehrend der Aufnahme
 * gefuettert und meldet, sobald nach begonnener Sprache eine ausreichend
 * lange Pause eingetreten ist — der Trigger, um die Aufnahme automatisch
 * zu beenden (ohne zweiten Tap auf den Button).
 *
 * Die ersten [calibrationFrames] Chunks werden genutzt, um den Noise-Floor
 * der Umgebung zu schaetzen (Mittelwert der Frame-Energie); Sprache muss
 * danach klar darueber liegen (energy > noiseFloor * noiseFactor).
 */
class SilenceDetector(
    private val silenceHangoverMs: Long = 1200L,
    private val minSpeechMs: Long = 300L,
    private val calibrationFrames: Int = 10,
    private val noiseFactor: Double = 3.0,
    private val minVoicedEnergy: Double = 250.0
) {
    private var noiseFloor = 300.0
    private var framesSeen = 0
    private var speechStarted = false
    private var speechMs = 0L
    private var silenceMs = 0L

    /**
     * Naechsten Audio-Chunk einspeisen.
     * @return true, sobald genug Sprache gefolgt von genug Stille erkannt wurde.
     */
    fun accept(chunk: ShortArray, durationMs: Long): Boolean {
        val energy = rms(chunk)

        if (framesSeen < calibrationFrames) {
            noiseFloor = (noiseFloor * framesSeen + energy) / (framesSeen + 1)
            framesSeen++
            return false
        }

        val threshold = maxOf(noiseFloor * noiseFactor, minVoicedEnergy)
        if (energy > threshold) {
            speechStarted = true
            speechMs += durationMs
            silenceMs = 0
        } else if (speechStarted) {
            silenceMs += durationMs
        }

        return speechStarted && speechMs >= minSpeechMs && silenceMs >= silenceHangoverMs
    }

    private fun rms(chunk: ShortArray): Double {
        if (chunk.isEmpty()) return 0.0
        var sumSq = 0.0
        for (s in chunk) sumSq += s.toDouble() * s.toDouble()
        return sqrt(sumSq / chunk.size)
    }
}
