package com.speech2text.app.voice

/** Fuegt aufgezeichnete PCM-Chunks zu einem einzigen ShortArray zusammen. */
fun mergeShortArrays(chunks: List<ShortArray>): ShortArray {
    val total = chunks.sumOf { it.size }
    val out = ShortArray(total)
    var pos = 0
    for (chunk in chunks) {
        System.arraycopy(chunk, 0, out, pos, chunk.size)
        pos += chunk.size
    }
    return out
}

/** PCM 16-bit little-endian Byte-Encoding, wie von Vosk erwartet. */
fun shortArrayToPcmBytes(samples: ShortArray): ByteArray {
    val bytes = ByteArray(samples.size * 2)
    for (i in samples.indices) {
        val v = samples[i].toInt()
        bytes[i * 2] = (v and 0xFF).toByte()
        bytes[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
    }
    return bytes
}
