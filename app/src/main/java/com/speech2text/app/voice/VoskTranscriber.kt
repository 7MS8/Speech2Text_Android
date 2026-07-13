package com.speech2text.app.voice

import android.content.Context
import android.util.Log
import org.json.JSONObject
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer

/**
 * Vosk-ASR-Wrapper: laedt (lazy, cached) das Modell ueber VoskModelInstaller
 * und transkribiert PCM-16-bit-Mono-16kHz-Audio in Text mit optionalen
 * Word-Timestamps.
 *
 * Thread-Safety: das geladene Vosk-Model ist wiederverwendbar; der
 * Recognizer selbst ist es nicht — pro Transkription wird ein frischer
 * Recognizer erzeugt.
 */
class VoskTranscriber(
    private val context: Context,
    initialPack: VoiceLanguagePack = LanguagePackRegistry.default()
) {
    private val installer = VoskModelInstaller(context)
    private var pack: VoiceLanguagePack = initialPack
    private var model: Model? = null

    init {
        org.vosk.LibVosk.setLogLevel(LogLevel.WARNINGS)
    }

    fun currentPack(): VoiceLanguagePack = pack

    /** Wechselt das LanguagePack. Schliesst das alte Modell; das neue laedt lazy beim naechsten transcribe(). */
    fun setLanguagePack(newPack: VoiceLanguagePack) {
        if (newPack.localeCode == pack.localeCode) return
        Log.i(TAG, "Wechsle LanguagePack: ${pack.localeCode} -> ${newPack.localeCode}")
        model?.close()
        model = null
        pack = newPack
    }

    /**
     * Transkribiert ein einzelnes Audio-Sample (PCM 16-bit mono 16 kHz,
     * little-endian — siehe AcousticBufferFormat).
     *
     * @return TranscriptResult mit Text + Wort-Timestamps, oder null bei
     *         Modell-Lade-Fehler.
     */
    fun transcribe(pcmData: ByteArray): TranscriptResult? {
        val m = ensureModelLoaded() ?: return null

        return try {
            Recognizer(m, AcousticBufferFormat.SAMPLE_RATE_HZ.toFloat()).use { rec ->
                rec.setWords(true)
                rec.acceptWaveForm(pcmData, pcmData.size)
                parseResult(rec.finalResult)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Vosk-Transkription fehlgeschlagen", t)
            null
        }
    }

    private fun ensureModelLoaded(): Model? {
        model?.let { return it }
        return try {
            val installedDir = installer.ensureInstalled(pack)
            val m = Model(installedDir.absolutePath)
            model = m
            Log.i(TAG, "Vosk-Modell geladen: ${installedDir.absolutePath}")
            m
        } catch (t: Throwable) {
            Log.e(TAG, "Vosk-Modell-Load fehlgeschlagen fuer ${pack.localeCode}", t)
            null
        }
    }

    private fun parseResult(json: String): TranscriptResult {
        return try {
            val obj = JSONObject(json)
            val text = obj.optString("text", "")
            val words = obj.optJSONArray("result")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val w = arr.getJSONObject(i)
                    WordTiming(
                        word = w.optString("word"),
                        startSec = w.optDouble("start", 0.0),
                        endSec = w.optDouble("end", 0.0),
                        confidence = w.optDouble("conf", 1.0)
                    )
                }
            } ?: emptyList()
            TranscriptResult(text = text, words = words)
        } catch (t: Throwable) {
            Log.w(TAG, "Vosk-Result-Parse fehlgeschlagen", t)
            TranscriptResult(text = "", words = emptyList())
        }
    }

    fun close() {
        model?.close()
        model = null
    }

    companion object {
        private const val TAG = "VoskTranscriber"
    }
}

/** Vosk-Transkriptions-Ergebnis. */
data class TranscriptResult(
    val text: String,
    val words: List<WordTiming>
)

/** Wort-level Timestamp, wie von Vosk geliefert. */
data class WordTiming(
    val word: String,
    val startSec: Double,
    val endSec: Double,
    val confidence: Double
)
