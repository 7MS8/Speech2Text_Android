package com.speech2text.app.voice

/**
 * Buendelt alles Sprach-spezifische an einem Vosk-Modell: wo das Asset im
 * APK liegt, wohin es extrahiert wird, und wie es angezeigt heisst.
 */
interface VoiceLanguagePack {
    /** Asset-Pfad relativ zu app/src/main/assets/. */
    val voskModelAssetPath: String

    /** Pfad innerhalb von filesDir/, wohin das Modell extrahiert wird. */
    val installedModelDir: String

    /** Locale-Code, z.B. "de". */
    val localeCode: String

    /** Lesbarer Anzeigename. */
    val displayName: String
}
