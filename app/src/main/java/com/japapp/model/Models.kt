package com.japapp.model

enum class Language(
    val code: String,
    val englishName: String,
    val nativeName: String,
) {
    ENGLISH("en", "English", "English"),
    DUTCH("nl", "Dutch", "Nederlands"),
    JAPANESE("ja", "Japanese", "日本語"),
    AUSSIE("en", "Australian", "Aussie");
}

/** Translation direction for the selected primary <-> companion conversation pair. */
fun translationTarget(source: Language, primary: Language, companion: Language): Language {
    return when (source) {
        primary -> companion
        companion -> primary
        else -> if (primary == Language.ENGLISH) companion else primary
    }
}

/**
 * Tap-to-speak normally pins the next utterance to the tapped language. For auto-detected
 * Japanese pairs the recogniser reliably distinguishes Japanese from English/Dutch, so the tap
 * hint is ignored for STT; this stops Japanese speech being forced through Dutch/English
 * recognition (and vice versa) when the wrong bubble happened to be armed.
 */
fun tapForcedLanguage(autoDetectionEnabled: Boolean, companion: Language, armed: Language?): Language? {
    return if (autoDetectionEnabled && companion == Language.JAPANESE) null else armed
}

enum class ConversationStatus {
    READY,
    LISTENING,
    STANDBY,
    PROCESSING,
    TRANSLATING,
    PLAYING,
    PAUSED,
    RECONNECTING,
}

fun ConversationStatus.label(language: Language): String = when (this) {
    ConversationStatus.READY -> when (language) {
        Language.ENGLISH -> "Speak naturally"
        Language.DUTCH -> "Spreek gewoon"
        Language.JAPANESE -> "自然に話してください"
        Language.AUSSIE -> "G'day — have a yarn"
    }
    ConversationStatus.LISTENING -> when (language) {
        Language.ENGLISH -> "Listening..."
        Language.DUTCH -> "Luisteren…"
        Language.JAPANESE -> "聞き取り中…"
        Language.AUSSIE -> "Listenin' up, mate…"
    }
    ConversationStatus.STANDBY -> when (language) {
        Language.ENGLISH -> "Waiting for the other speaker…"
        Language.DUTCH -> "Wachten op de andere spreker…"
        Language.JAPANESE -> "相手の番です…"
        Language.AUSSIE -> "Hang tight — other legend's havin' a yarn…"
    }
    ConversationStatus.PROCESSING -> when (language) {
        Language.ENGLISH -> "Thinking..."
        Language.DUTCH -> "Denken…"
        Language.JAPANESE -> "処理中…"
        Language.AUSSIE -> "Havin' a squiz…"
    }
    ConversationStatus.TRANSLATING -> when (language) {
        Language.ENGLISH -> "Translating..."
        Language.DUTCH -> "Vertalen…"
        Language.JAPANESE -> "翻訳中…"
        Language.AUSSIE -> "Chuckin' it through the translator…"
    }
    ConversationStatus.PLAYING -> when (language) {
        Language.ENGLISH -> "Speaking..."
        Language.DUTCH -> "Spreken…"
        Language.JAPANESE -> "音声再生中…"
        Language.AUSSIE -> "Givin' it a yarn…"
    }
    ConversationStatus.PAUSED -> when (language) {
        Language.ENGLISH -> "Paused"
        Language.DUTCH -> "Gepauzeerd"
        Language.JAPANESE -> "一時停止中"
        Language.AUSSIE -> "Paused, ya legend"
    }
    ConversationStatus.RECONNECTING -> when (language) {
        Language.ENGLISH -> "Reconnecting..."
        Language.DUTCH -> "Opnieuw verbinden…"
        Language.JAPANESE -> "再接続中…"
        Language.AUSSIE -> "Reckon we lost the net — hang on…"
    }
}

/** Text for the non-tapped half while the other speaker has the floor. */
fun standbyLabel(language: Language, other: Language): String = when (language) {
    Language.ENGLISH -> "Waiting for ${other.nativeName}…"
    Language.DUTCH -> "Wachten op ${other.nativeName}…"
    Language.JAPANESE -> "${other.nativeName}の番です…"
    Language.AUSSIE -> "Hang tight — ${other.nativeName} is havin' a yarn…"
}

data class ConversationTurn(
    val id: Long,
    val speaker: Language,
    val original: String,
    val translated: String,
    val timestampMs: Long,
    val targetLanguage: Language = if (speaker == Language.ENGLISH) Language.JAPANESE else Language.ENGLISH,
    val sttMs: Long = 0L,
    val translationMs: Long = 0L,
    val ttsMs: Long = 0L,
    val totalMs: Long = 0L,
    val translationModel: String = "",
    val audioDurationMs: Long = 0L,
    val testingBackTranslation: String = "",
)

data class ConversationUiState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val reconnecting: Boolean = false,
    val listening: Boolean = false,
    val recordingSpeech: Boolean = false,
    val activeSpeaker: Language? = null,
    val interimEnglish: String = "",
    val interimJapanese: String = "",
    val latestTurn: ConversationTurn? = null,
    val history: List<ConversationTurn> = emptyList(),
    val statusEnglish: ConversationStatus = ConversationStatus.READY,
    val statusJapanese: ConversationStatus = ConversationStatus.READY,
    val inputLevel: Float = 0f,
    val errorMessage: String? = null,
    val sessionStartMs: Long = 0L,
    val manualInputLanguage: Language = Language.ENGLISH,
    val primaryLanguage: Language = Language.ENGLISH,
    val companionLanguage: Language = Language.JAPANESE,
    val armedSpeaker: Language? = null,
    val conversationCostUsd: Double = 0.0,
    val historyVisible: Boolean = false,
) {
    // statusEnglish / interimEnglish are the primary side (English or Dutch);
    // statusJapanese / interimJapanese are the companion side (Japanese or Aussie).
    fun statusFor(language: Language): ConversationStatus {
        return if (language == primaryLanguage) statusEnglish else statusJapanese
    }
}

enum class ServiceStatus {
    CHECKING,
    CONNECTED,
    INVALID_KEY,
    NOT_CONFIGURED,
    OFFLINE,
    UNAVAILABLE,
}

data class ConnectionUiState(
    val networkAvailable: Boolean = true,
    val serviceStatus: ServiceStatus = ServiceStatus.CHECKING,
    val roundTripMs: Long? = null,
    val lastCheckedAt: Long = 0L,
    val detail: String = "Checking connection...",
)

data class DiagnosticsUiState(
    val apiRoundTripMs: Long? = null,
    val sttLatencyMs: Long? = null,
    val translationLatencyMs: Long? = null,
    val ttsLatencyMs: Long? = null,
    val totalLatencyMs: Long? = null,
    val sessionDurationMs: Long = 0L,
    val totalTokens: Long = 0L,
    val totalPromptTokens: Long = 0L,
    val totalCompletionTokens: Long = 0L,
    val totalAudioSeconds: Double = 0.0,
    val totalTtsCharacters: Long = 0L,
    val turnCount: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val lastSttProvider: String = "—",
    val lastTtsProvider: String = "—",
    val lastError: String? = null,
    val micTestActive: Boolean = false,
    val micTestPeak: Float = 0f,
    val micTestMessage: String? = null,
    val voiceTestMessage: String? = null,
)

data class TranscriptionResult(
    val text: String,
    val language: Language,
    val audioSeconds: Double = 0.0,
    val durationMs: Long = 0L,
)

data class TranslationResult(
    val text: String,
    val model: String,
    val promptTokens: Long = 0L,
    val completionTokens: Long = 0L,
    val totalTokens: Long = 0L,
)

data class SpeechSynthesisResult(
    val bytes: ByteArray,
    val format: String,
    val voiceId: String,
    val requestMs: Long,
    val provider: String,
)

data class ApiKeyInfo(
    val configured: Boolean = false,
    val maskedKey: String? = null,
)

data class KeyValidationState(
    val saving: Boolean = false,
    val success: Boolean = false,
    val message: String? = null,
)
