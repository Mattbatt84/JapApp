package com.japapp.data

import android.content.Context
import com.japapp.model.Language
import com.japapp.net.MistralVoices

enum class TranslationMode { FAST, NATURAL }

enum class JapaneseStyle { POLITE, CASUAL }

enum class ThemeMode { DARK, LIGHT }

data class AppSettings(
    // Speech recognition
    val micSensitivity: Float = 0.6f,
    // Default to raw VOICE_RECOGNITION audio: heavy OEM echo/noise processing was mangling
    // far-field speech. Users can still opt in from Settings.
    val noiseSuppression: Boolean = false,
    val echoCancellation: Boolean = false,
    val silenceDurationMs: Int = 400,
    val autoLanguageDetection: Boolean = true,

    // Translation
    val primaryLanguage: Language = Language.ENGLISH,
    val companionLanguage: Language = Language.JAPANESE,
    // Speed default: Fast (Mistral Small); Natural (Mistral Large + reasoning) remains selectable.
    val translationMode: TranslationMode = TranslationMode.FAST,
    val japaneseStyle: JapaneseStyle = JapaneseStyle.POLITE,
    val autoSpeakTranslations: Boolean = true,
    val showOriginalTranscription: Boolean = true,
    val showTranslatedText: Boolean = true,
    val testingBackTranslation: Boolean = false,

    // Audio
    val englishVoiceId: String = MistralVoices.DEFAULT_ENGLISH_VOICE_ID,
    val dutchVoiceId: String = MistralVoices.DEFAULT_DUTCH_VOICE_ID,
    val dutchCustomVoiceId: String = "",
    val japaneseVoiceId: String = MistralVoices.DEFAULT_JAPANESE_VOICE_ID,
    val aussieVoiceId: String = MistralVoices.DEFAULT_AUSSIE_VOICE_ID,
    val englishSpeed: Float = 1.0f,
    val dutchSpeed: Float = 1.0f,
    val japaneseSpeed: Float = 1.0f,
    val aussieSpeed: Float = 1.0f,
    val playbackVolume: Float = 1.0f,

    // Display
    val textScale: Float = 1.0f,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val screenBrightness: Float = 0.85f,
    val keepScreenAwake: Boolean = true,
    val swapLanguages: Boolean = false,
    val showHistory: Boolean = true,
) {
    fun speedFor(language: Language): Float = when (language) {
        Language.ENGLISH -> englishSpeed
        Language.DUTCH -> dutchSpeed
        Language.JAPANESE -> japaneseSpeed
        Language.AUSSIE -> aussieSpeed
    }

    fun voiceIdFor(language: Language): String = when (language) {
        Language.ENGLISH -> englishVoiceId
        Language.DUTCH -> dutchCustomVoiceId.trim().takeIf { it.isNotBlank() } ?: dutchVoiceId
        Language.JAPANESE -> japaneseVoiceId
        Language.AUSSIE -> aussieVoiceId
    }
}

class SettingsRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = kotlinx.coroutines.flow.MutableStateFlow(load())
    val settings: kotlinx.coroutines.flow.StateFlow<AppSettings> = _settings

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        if (updated == _settings.value) return
        _settings.value = updated
        save(updated)
    }

    private fun load(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            micSensitivity = prefs.getFloat(KEY_MIC_SENSITIVITY, defaults.micSensitivity),
            noiseSuppression = prefs.getBoolean(KEY_NOISE_SUPPRESSION, defaults.noiseSuppression),
            echoCancellation = prefs.getBoolean(KEY_ECHO_CANCELLATION, defaults.echoCancellation),
            silenceDurationMs = prefs.getInt(KEY_SILENCE_DURATION, defaults.silenceDurationMs),
            autoLanguageDetection = prefs.getBoolean(KEY_AUTO_LANGUAGE, defaults.autoLanguageDetection),
            primaryLanguage = if (prefs.getString(KEY_PRIMARY_LANGUAGE, null) == Language.DUTCH.name) {
                Language.DUTCH
            } else {
                Language.ENGLISH
            },
            companionLanguage = if (prefs.getString(KEY_COMPANION_LANGUAGE, null) == Language.AUSSIE.name) {
                Language.AUSSIE
            } else {
                Language.JAPANESE
            },
            translationMode = enumOrDefault(prefs.getString(KEY_TRANSLATION_MODE, null), defaults.translationMode),
            japaneseStyle = enumOrDefault(prefs.getString(KEY_JAPANESE_STYLE, null), defaults.japaneseStyle),
            autoSpeakTranslations = prefs.getBoolean(KEY_AUTO_SPEAK, defaults.autoSpeakTranslations),
            showOriginalTranscription = prefs.getBoolean(KEY_SHOW_ORIGINAL, defaults.showOriginalTranscription),
            showTranslatedText = prefs.getBoolean(KEY_SHOW_TRANSLATED, defaults.showTranslatedText),
            testingBackTranslation = prefs.getBoolean(KEY_TESTING_BACK_TRANSLATION, defaults.testingBackTranslation),
            englishVoiceId = prefs.getString(KEY_ENGLISH_VOICE, defaults.englishVoiceId) ?: defaults.englishVoiceId,
            dutchVoiceId = (prefs.getString(KEY_DUTCH_VOICE, defaults.dutchVoiceId) ?: defaults.dutchVoiceId).let {
                if (MistralVoices.dutchVoices.any { option -> option.id == it }) it else defaults.dutchVoiceId
            },
            // Ignore the retired/broken male presets if they were ever left in the custom field.
            dutchCustomVoiceId = (prefs.getString(KEY_DUTCH_CUSTOM_VOICE, defaults.dutchCustomVoiceId) ?: defaults.dutchCustomVoiceId).let {
                if (it == "voice_3160" || it == "voice_3157") "" else it
            },
            japaneseVoiceId = prefs.getString(KEY_JAPANESE_VOICE, defaults.japaneseVoiceId) ?: defaults.japaneseVoiceId,
            aussieVoiceId = prefs.getString(KEY_AUSSIE_VOICE, defaults.aussieVoiceId) ?: defaults.aussieVoiceId,
            englishSpeed = prefs.getFloat(KEY_ENGLISH_SPEED, defaults.englishSpeed),
            dutchSpeed = prefs.getFloat(KEY_DUTCH_SPEED, defaults.dutchSpeed),
            japaneseSpeed = prefs.getFloat(KEY_JAPANESE_SPEED, defaults.japaneseSpeed),
            aussieSpeed = prefs.getFloat(KEY_AUSSIE_SPEED, defaults.aussieSpeed),
            playbackVolume = prefs.getFloat(KEY_VOLUME, defaults.playbackVolume),
            textScale = prefs.getFloat(KEY_TEXT_SCALE, defaults.textScale),
            themeMode = enumOrDefault(prefs.getString(KEY_THEME_MODE, null), defaults.themeMode),
            screenBrightness = prefs.getFloat(KEY_BRIGHTNESS, defaults.screenBrightness),
            keepScreenAwake = prefs.getBoolean(KEY_KEEP_AWAKE, defaults.keepScreenAwake),
            swapLanguages = prefs.getBoolean(KEY_SWAP_LANGUAGES, defaults.swapLanguages),
            showHistory = prefs.getBoolean(KEY_SHOW_HISTORY, defaults.showHistory),
        )
    }

    private fun save(settings: AppSettings) {
        prefs.edit()
            .putFloat(KEY_MIC_SENSITIVITY, settings.micSensitivity)
            .putBoolean(KEY_NOISE_SUPPRESSION, settings.noiseSuppression)
            .putBoolean(KEY_ECHO_CANCELLATION, settings.echoCancellation)
            .putInt(KEY_SILENCE_DURATION, settings.silenceDurationMs)
            .putBoolean(KEY_AUTO_LANGUAGE, settings.autoLanguageDetection)
            .putString(KEY_PRIMARY_LANGUAGE, settings.primaryLanguage.name)
            .putString(KEY_COMPANION_LANGUAGE, settings.companionLanguage.name)
            .putString(KEY_TRANSLATION_MODE, settings.translationMode.name)
            .putString(KEY_JAPANESE_STYLE, settings.japaneseStyle.name)
            .putBoolean(KEY_AUTO_SPEAK, settings.autoSpeakTranslations)
            .putBoolean(KEY_SHOW_ORIGINAL, settings.showOriginalTranscription)
            .putBoolean(KEY_SHOW_TRANSLATED, settings.showTranslatedText)
            .putBoolean(KEY_TESTING_BACK_TRANSLATION, settings.testingBackTranslation)
            .putString(KEY_ENGLISH_VOICE, settings.englishVoiceId)
            .putString(KEY_DUTCH_VOICE, settings.dutchVoiceId)
            .putString(KEY_DUTCH_CUSTOM_VOICE, settings.dutchCustomVoiceId)
            .putString(KEY_JAPANESE_VOICE, settings.japaneseVoiceId)
            .putString(KEY_AUSSIE_VOICE, settings.aussieVoiceId)
            .putFloat(KEY_ENGLISH_SPEED, settings.englishSpeed)
            .putFloat(KEY_DUTCH_SPEED, settings.dutchSpeed)
            .putFloat(KEY_JAPANESE_SPEED, settings.japaneseSpeed)
            .putFloat(KEY_AUSSIE_SPEED, settings.aussieSpeed)
            .putFloat(KEY_VOLUME, settings.playbackVolume)
            .putFloat(KEY_TEXT_SCALE, settings.textScale)
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putFloat(KEY_BRIGHTNESS, settings.screenBrightness)
            .putBoolean(KEY_KEEP_AWAKE, settings.keepScreenAwake)
            .putBoolean(KEY_SWAP_LANGUAGES, settings.swapLanguages)
            .putBoolean(KEY_SHOW_HISTORY, settings.showHistory)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name == null) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }

    companion object {
        private const val PREFS_NAME = "japapp_settings"
        private const val KEY_MIC_SENSITIVITY = "mic_sensitivity"
        // v2 keys deliberately start from the accuracy-first defaults (raw mic, Natural translation).
        private const val KEY_NOISE_SUPPRESSION = "noise_suppression_v2"
        private const val KEY_ECHO_CANCELLATION = "echo_cancellation_v2"
        private const val KEY_SILENCE_DURATION = "silence_duration_ms_v2"
        private const val KEY_AUTO_LANGUAGE = "auto_language_detection"
        private const val KEY_PRIMARY_LANGUAGE = "primary_language"
        private const val KEY_COMPANION_LANGUAGE = "companion_language"
        private const val KEY_TRANSLATION_MODE = "translation_mode_v3"
        private const val KEY_JAPANESE_STYLE = "japanese_style"
        private const val KEY_AUTO_SPEAK = "auto_speak"
        private const val KEY_SHOW_ORIGINAL = "show_original"
        private const val KEY_SHOW_TRANSLATED = "show_translated"
        private const val KEY_TESTING_BACK_TRANSLATION = "testing_back_translation"
        private const val KEY_ENGLISH_VOICE = "english_voice"
        private const val KEY_DUTCH_VOICE = "dutch_voice"
        private const val KEY_DUTCH_CUSTOM_VOICE = "dutch_custom_voice_id"
        private const val KEY_JAPANESE_VOICE = "japanese_voice"
        private const val KEY_AUSSIE_VOICE = "aussie_voice"
        private const val KEY_ENGLISH_SPEED = "english_speed"
        private const val KEY_DUTCH_SPEED = "dutch_speed"
        private const val KEY_JAPANESE_SPEED = "japanese_speed"
        private const val KEY_AUSSIE_SPEED = "aussie_speed"

        private const val KEY_VOLUME = "playback_volume"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BRIGHTNESS = "screen_brightness"
        private const val KEY_KEEP_AWAKE = "keep_screen_awake"
        private const val KEY_SWAP_LANGUAGES = "swap_languages"
        private const val KEY_SHOW_HISTORY = "show_history"
    }
}
