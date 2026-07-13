package com.speech2text.app.voice

/**
 * Audio-Format-Konstanten, gemeinsam fuer Recorder (OverlayService) und
 * Vosk-Transcriber. Vosk-Modelle erwarten Mono PCM 16-bit @ 16 kHz; das
 * hier zentral zu halten verhindert Drift zwischen Producer und Consumer.
 */
object AcousticBufferFormat {
    /** Vosk-Standard fuer alle small-* Modelle. */
    const val SAMPLE_RATE_HZ: Int = 16000

    /** PCM 16-bit signed little-endian, Mono. */
    const val ENCODING_BITS: Int = 16

    /** Recording-Tick in Samples (40 ms @ 16 kHz). */
    const val RECORDING_FRAME_SAMPLES: Int = 640
}
