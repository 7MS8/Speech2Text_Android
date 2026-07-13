package com.speech2text.app

import android.content.Context
import com.speech2text.app.voice.LanguagePackRegistry
import com.speech2text.app.voice.VoiceLanguagePack

/** Merkt sich die zuletzt per Notification-Toggle gewaehlte Sprache. */
object LanguagePrefs {
    private const val PREFS_NAME = "speech2text_prefs"
    private const val KEY_LOCALE = "language_locale"

    fun load(context: Context): VoiceLanguagePack {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOCALE, null)
        return saved?.let { LanguagePackRegistry.forLocale(it) } ?: LanguagePackRegistry.default()
    }

    fun save(context: Context, pack: VoiceLanguagePack) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LOCALE, pack.localeCode)
            .apply()
    }
}
