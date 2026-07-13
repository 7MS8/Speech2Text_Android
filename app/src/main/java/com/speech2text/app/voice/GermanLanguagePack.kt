package com.speech2text.app.voice

/**
 * Default- (und einziges) LanguagePack: Deutsch (vosk-model-small-de-0.15).
 * Modell-Asset liegt unter app/src/main/assets/vosk/de/vosk-model-small-de-0.15/.
 */
class GermanLanguagePack : VoiceLanguagePack {
    override val voskModelAssetPath: String = "vosk/de/vosk-model-small-de-0.15"
    override val installedModelDir: String = "vosk-models/de/vosk-model-small-de-0.15"
    override val localeCode: String = "de"
    override val displayName: String = "Deutsch"
}
