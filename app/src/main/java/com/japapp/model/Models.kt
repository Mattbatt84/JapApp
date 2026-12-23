package com.japapp.model

enum class Language(
    val code: String,
    val englishName: String,
    val nativeName: String,
) {
    ENGLISH("en", "English", "English"),
    JAPANESE("ja", "Japanese", "日本語");

    val other: Language
        get() = if (this == ENGLISH) JAPANESE else ENGLISH
}

enum class ConversationStatus {
    READY,
    LISTENING,
    PROCESSING,
    TRANSLATING,
    PLAYING,
    PAUSED,
    RECONNECTING,
}

fun ConversationStatus.label(language: Language): String = when (this) {
    ConversationStatus.READY -> if (language == Language.ENGLISH) "Speak naturally" else "自然に話してください"
    ConversationStatus.LISTENING -> if (language == Language.ENGLISH) "Listening..." else "聞き取り中…"
    ConversationStatus.PROCESSING -> if (language == Language.ENGLISH) "Thinking..." else "処理中…"
    ConversationStatus.TRANSLATING -> if (language == Language.ENGLISH) "Translating..." else "翻訳中…"
    ConversationStatus.PLAYING -> if (language == Language.ENGLISH) "Speaking..." else "音声再生中…"
    ConversationStatus.PAUSED -> if (language == Language.ENGLISH) "Paused" else "一時停止中"
    ConversationStatus.RECONNECTING -> if (language == Language.ENGLISH) "Reconnecting..." else "再接続中…"
}

data class ConversationTurn(
    val id: Long,
    val speaker: Language,
    val original: String,
    val translated: String,
    val timestampMs: Long,
    val sttMs: Long = 0L,
    val translationMs: Long = 0L,
    val ttsMs: Long = 0L,
    val totalMs: Long = 0L,
    val translationModel: String = "",
    val audioDurationMs: Long = 0L,
) {
    val targetLanguage: Language get() = speaker.other
}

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
    val armedSpeaker: Language? = null,
    val conversationCostUsd: Double = 0.0,
    val historyVisible: Boolean = false,
) {
    fun statusFor(language: Language): ConversationStatus {
        return when (language) {
            Language.ENGLISH -> statusEnglish
            Language.JAPANESE -> statusJapanese
        }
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
