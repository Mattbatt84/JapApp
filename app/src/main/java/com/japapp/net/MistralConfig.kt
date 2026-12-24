package com.japapp.net

/**
 * Mistral endpoint, model and voice configuration. The API key is no longer embedded in the app;
 * it is entered in-app and stored encrypted by ApiKeyStore.
 */
object MistralConfig {
    const val HOST = "https://api.mistral.ai"
    const val BASE_URL = "$HOST/v1"
    const val REALTIME_URL = "wss://api.mistral.ai/v1/audio/transcriptions/realtime"

    const val TRANSCRIPTION_MODEL = "voxtral-mini-transcribe-3"
    const val TRANSCRIPTION_MODEL_ALT = "voxtral-mini-transcribe-3-0"
    const val REALTIME_MODEL = "voxtral-mini-transcribe-realtime-3"
    const val TTS_MODEL = "voxtral-mini-tts-3-0"
    const val FAST_TRANSLATION_MODEL = "mistral-small-latest"
    const val NATURAL_TRANSLATION_MODEL = "mistral-large-latest"

    const val REALTIME_STREAMING_DELAY_MS = 480
    const val AUDIO_SAMPLE_RATE = 16000
}

object MistralVoices {
    data class VoiceOption(
        val id: String,
        val label: String,
        val language: com.japapp.model.Language,
        val archived: Boolean = false,
    )

    const val SYSTEM_VOICE_ID = "system"

    const val DEFAULT_ENGLISH_VOICE_ID = "voice_1788"
    const val DEFAULT_DUTCH_VOICE_ID = "voice_3145"
    const val DEFAULT_JAPANESE_VOICE_ID = "voice_3133"
    const val DEFAULT_AUSSIE_VOICE_ID = "voice_3149"

    val englishVoices = listOf(
        VoiceOption("voice_1788", "David · UK male", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_590", "Harriet · UK female", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_1787", "Mary · UK female", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_1786", "Sky · UK female", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_3149", "Hugo · UK male", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_3147", "Howard · UK male", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_591", "Fred · UK male", com.japapp.model.Language.ENGLISH),
        VoiceOption("gb_jane_neutral", "Jane · UK female", com.japapp.model.Language.ENGLISH),
        VoiceOption("gb_oliver_neutral", "Oliver · UK male", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_478", "Sheila · US female", com.japapp.model.Language.ENGLISH),
        VoiceOption("voice_485", "Rob · US male", com.japapp.model.Language.ENGLISH),
        VoiceOption(SYSTEM_VOICE_ID, "Device voice", com.japapp.model.Language.ENGLISH),
    )

    // Mistral's Willem (voice_3160) and Wouter Flemish (voice_3157) presets are listed in old docs
    // but fail TTS requests, so only the working Lotte preset is offered. Users can paste a cloned
    // Dutch voice ID in Settings for a male voice.
    val dutchVoices = listOf(
        VoiceOption("voice_3145", "Lotte · Dutch female", com.japapp.model.Language.DUTCH),
        VoiceOption(SYSTEM_VOICE_ID, "Device voice (Nederlands)", com.japapp.model.Language.DUTCH),
    )

    val japaneseVoices = listOf(
        VoiceOption("voice_3133", "Haruto · Japanese male", com.japapp.model.Language.JAPANESE),
        VoiceOption(SYSTEM_VOICE_ID, "Device voice (日本語)", com.japapp.model.Language.JAPANESE),
    )

    fun optionsFor(language: com.japapp.model.Language): List<VoiceOption> {
        return when (language) {
            com.japapp.model.Language.ENGLISH,
            com.japapp.model.Language.AUSSIE -> englishVoices
            com.japapp.model.Language.DUTCH -> dutchVoices
            com.japapp.model.Language.JAPANESE -> japaneseVoices
        }
    }

    fun labelFor(voiceId: String, language: com.japapp.model.Language): String {
        return optionsFor(language).firstOrNull { it.id == voiceId }?.label ?: voiceId
    }

    /** Other Mistral preset voices for the language, used if the selected voice is rejected. */
    fun fallbackVoiceIds(language: com.japapp.model.Language, selectedVoiceId: String): List<String> {
        return optionsFor(language)
            .filter { it.id != SYSTEM_VOICE_ID && it.id != selectedVoiceId }
            .map { it.id }
    }
}
