package com.speech2text.app.voice

/**
 * Zweites LanguagePack: Englisch (vosk-model-small-en-us-0.15).
 * Modell-Asset liegt unter app/src/main/assets/vosk/en/vosk-model-small-en-us-0.15/.
 */
class EnglishLanguagePack : VoiceLanguagePack {
    override val voskModelAssetPath: String = "vosk/en/vosk-model-small-en-us-0.15"
    override val installedModelDir: String = "vosk-models/en/vosk-model-small-en-us-0.15"
    override val localeCode: String = "en"
    override val displayName: String = "English"
}
