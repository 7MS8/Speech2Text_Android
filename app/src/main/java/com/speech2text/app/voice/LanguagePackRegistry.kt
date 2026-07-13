package com.speech2text.app.voice

/**
 * Registry der verfuegbaren LanguagePacks. Reihenfolge ist auch die
 * Umschalt-Reihenfolge fuer den Notification-Toggle (next()).
 */
object LanguagePackRegistry {
    private val packs: List<VoiceLanguagePack> = listOf(
        GermanLanguagePack(),
        EnglishLanguagePack()
    )

    fun default(): VoiceLanguagePack = packs.first()

    fun forLocale(localeCode: String): VoiceLanguagePack =
        packs.find { it.localeCode == localeCode } ?: default()

    /** Naechstes Pack in der Registry, zyklisch — Basis fuer den Umschalt-Button. */
    fun next(current: VoiceLanguagePack): VoiceLanguagePack {
        val idx = packs.indexOfFirst { it.localeCode == current.localeCode }
        return packs[(idx + 1) % packs.size]
    }
}
