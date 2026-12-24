package com.japapp.net

import android.util.Base64
import com.japapp.data.ApiKeyStore
import com.japapp.data.AppSettings
import com.japapp.data.JapaneseStyle
import com.japapp.data.TranslationMode
import com.japapp.model.ConversationTurn
import com.japapp.model.Language
import com.japapp.model.ServiceStatus
import com.japapp.model.SpeechSynthesisResult
import com.japapp.model.TranscriptionResult
import com.japapp.model.TranslationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class MistralException(
    message: String,
    val statusCode: Int? = null,
    val retryable: Boolean = false,
) : Exception(message)

class MissingApiKeyException : Exception("Mistral API key is not configured")

data class ServiceCheckResult(
    val status: ServiceStatus,
    val roundTripMs: Long,
    val detail: String,
)

class MistralClient(private val keyStore: ApiKeyStore) {
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(75, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(100, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private fun apiKey(): String? = keyStore.getKey()?.trim()?.takeIf { it.isNotBlank() }

    fun hasApiKey(): Boolean = apiKey() != null

    private fun ensureConfigured(): String {
        return apiKey() ?: throw MissingApiKeyException()
    }

    private fun baseRequest(path: String, key: String): Request.Builder {
        return Request.Builder()
            .url(MistralConfig.BASE_URL + path)
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
    }

    suspend fun checkService(): ServiceCheckResult {
        val key = apiKey()
            ?: return ServiceCheckResult(ServiceStatus.NOT_CONFIGURED, 0L, "Mistral API key not configured")
        return checkServiceWithKey(key)
    }

    suspend fun validateKey(candidate: String): ServiceCheckResult {
        val key = candidate.trim()
        if (key.isBlank()) {
            return ServiceCheckResult(ServiceStatus.NOT_CONFIGURED, 0L, "API key is empty")
        }
        return checkServiceWithKey(key)
    }

    private suspend fun checkServiceWithKey(key: String): ServiceCheckResult = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        try {
            val request = baseRequest("/models", key).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                val elapsed = (System.nanoTime() - started) / 1_000_000L
                when {
                    response.isSuccessful -> ServiceCheckResult(ServiceStatus.CONNECTED, elapsed, "Translation service online")
                    response.code == 401 || response.code == 403 -> ServiceCheckResult(
                        ServiceStatus.INVALID_KEY,
                        elapsed,
                        "Mistral API key rejected (HTTP ${response.code})",
                    )
                    else -> ServiceCheckResult(
                        ServiceStatus.UNAVAILABLE,
                        elapsed,
                        "Translation service error (HTTP ${response.code})",
                    )
                }
            }
        } catch (e: IOException) {
            val elapsed = (System.nanoTime() - started) / 1_000_000L
            ServiceCheckResult(ServiceStatus.OFFLINE, elapsed, e.message ?: "No connection to Mistral")
        } catch (e: Exception) {
            val elapsed = (System.nanoTime() - started) / 1_000_000L
            ServiceCheckResult(ServiceStatus.UNAVAILABLE, elapsed, e.message ?: "Translation service unavailable")
        }
    }

    suspend fun transcribeWav(wavBytes: ByteArray, languageHint: String? = null): TranscriptionResult =
        withContext(Dispatchers.IO) {
            val key = ensureConfigured()
            var lastError: Exception? = null
            for (model in listOf(MistralConfig.TRANSCRIPTION_MODEL, MistralConfig.TRANSCRIPTION_MODEL_ALT)) {
                try {
                    val result = requestTranscription(model, wavBytes, languageHint, key)
                    return@withContext result
                } catch (e: MistralException) {
                    lastError = e
                    val modelProblem = e.statusCode == 404 || e.statusCode == 422
                    if (!modelProblem) throw e
                }
            }
            throw lastError ?: MistralException("Transcription failed", retryable = true)
        }

    private fun requestTranscription(
        model: String,
        wavBytes: ByteArray,
        languageHint: String?,
        key: String,
    ): TranscriptionResult {
        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", model)
            .addFormDataPart("file", "utterance.wav", wavBytes.toRequestBody("audio/wav".toMediaType()))
        if (!languageHint.isNullOrBlank()) {
            bodyBuilder.addFormDataPart("language", languageHint)
        }
        val request = baseRequest("/audio/transcriptions", key)
            .post(bodyBuilder.build())
            .build()
        val started = System.nanoTime()
        okHttpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val elapsed = (System.nanoTime() - started) / 1_000_000L
            if (!response.isSuccessful) throw parseHttpError(response.code, raw)
            val json = JSONObject(raw)
            val text = json.optString("text").trim()
            if (text.isBlank()) {
                throw MistralException("Empty transcription received", retryable = true)
            }
            val languageCode = json.optString("language").takeIf { it.isNotBlank() && it != "null" }
            val language = LanguageDetector.resolve(languageCode, text)
            val usage = json.optJSONObject("usage")
            val audioSeconds = usage?.optDouble("prompt_audio_seconds", 0.0)?.takeIf { it > 0.0 }
                ?: ((wavBytes.size - 44).coerceAtLeast(0) / 32000.0)
            return TranscriptionResult(
                text = text,
                language = language,
                audioSeconds = audioSeconds,
                durationMs = elapsed,
            )
        }
    }

    suspend fun translate(
        text: String,
        sourceLanguage: Language,
        settings: AppSettings,
        recentTurns: List<ConversationTurn>,
        manualTargetOverride: Language? = null,
    ): TranslationResult = withContext(Dispatchers.IO) {
        val key = ensureConfigured()
        val targetLanguage = manualTargetOverride
            ?: if (sourceLanguage == Language.ENGLISH) Language.JAPANESE else Language.ENGLISH
        val model = if (settings.translationMode == TranslationMode.NATURAL) {
            MistralConfig.NATURAL_TRANSLATION_MODEL
        } else {
            MistralConfig.FAST_TRANSLATION_MODEL
        }
        val systemPrompt = buildSystemPrompt(sourceLanguage, targetLanguage, settings, recentTurns)
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", text))
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.0)
            .put("max_tokens", if (settings.translationMode == TranslationMode.NATURAL) 2048 else 300)
            .put("stream", false)

        val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        var lastError: Exception? = null
        var attempt = 0
        while (attempt < 2) {
            attempt++
            val request = baseRequest("/chat/completions", key).post(body).build()
            val started = System.nanoTime()
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val error = parseHttpError(response.code, raw)
                        if (error.retryable && attempt < 2) {
                            lastError = error
                            return@use
                        }
                        throw error
                    }
                    val elapsed = (System.nanoTime() - started) / 1_000_000L
                    val json = JSONObject(raw)
                    val choices = json.optJSONArray("choices")
                    val message = choices?.optJSONObject(0)?.optJSONObject("message")
                    val content = TranslationContentParser.extract(message)
                    val cleaned = cleanTranslation(content)
                    if (cleaned.isBlank()) throw MistralException("Empty translation received", retryable = true)
                    val usage = json.optJSONObject("usage")
                    val promptTokens = usage?.optLong("prompt_tokens", 0L) ?: 0L
                    val completionTokens = usage?.optLong("completion_tokens", 0L) ?: 0L
                    val totalTokens = usage?.optLong("total_tokens", promptTokens + completionTokens) ?: (promptTokens + completionTokens)
                    return@withContext TranslationResult(
                        text = cleaned,
                        model = model,
                        promptTokens = promptTokens,
                        completionTokens = completionTokens,
                        totalTokens = totalTokens,
                    )
                }
                if (lastError != null && attempt < 2) {
                    delay(300)
                    continue
                }
            } catch (e: IOException) {
                lastError = MistralException("Translation network error: ${e.message}", retryable = true)
                if (attempt >= 2) throw lastError
                delay(350)
            } catch (e: MistralException) {
                lastError = e
                if (!e.retryable || attempt >= 2) throw e
                delay(350)
            }
        }
        throw lastError ?: MistralException("Translation failed", retryable = true)
    }

    private fun buildSystemPrompt(
        source: Language,
        target: Language,
        settings: AppSettings,
        recentTurns: List<ConversationTurn>,
    ): String {
        val sb = StringBuilder()
        val pair = setOf(source, target)
        when {
            pair == setOf(Language.ENGLISH, Language.JAPANESE) ->
                sb.append("You are a live interpreter between an English speaker and a Japanese speaker in a real conversation in Japan. ")
            pair == setOf(Language.DUTCH, Language.JAPANESE) ->
                sb.append("You are a live interpreter between a Dutch speaker and a Japanese speaker in a real conversation in Japan. ")
            pair.contains(Language.AUSSIE) -> {
                val other = if (source == Language.AUSSIE) target else source
                sb.append("You are a live interpreter between a ${other.englishName} speaker and an Australian English speaker having a laugh down the pub. ")
            }
            else -> sb.append("You are a live interpreter between a ${source.englishName} speaker and a ${target.englishName} speaker in a real conversation. ")
        }
        sb.append("Translate the user's utterance from ${source.englishName} into ${target.englishName}. ")
        when (target) {
            Language.JAPANESE -> {
                if (settings.japaneseStyle == JapaneseStyle.POLITE) {
                    sb.append("Use natural, polite Japanese (です・ます / appropriate 敬語) suitable for a traveller speaking to shop staff, waiters, hotel staff or strangers. ")
                } else {
                    sb.append("Use natural, casual, friendly spoken Japanese suitable between friends. ")
                }
            }
            Language.DUTCH -> {
                sb.append("Use natural, idiomatic, conversational Dutch (Nederlands) as a native speaker would say it in everyday conversation. ")
                sb.append("Keep it friendly, clear and direct; do not fall back to English words unless they are commonly used in Dutch. ")
            }
            Language.AUSSIE -> {
                sb.append("Translate into broad, casual Australian English ('Strayan') as spoken by a larrikin Aussie mate. ")
                sb.append("Use colourful Aussie slang and off-colour language where it fits naturally — for example: G'day, mate, cunt, bloody, no worries, servo, arvo, bottle-o, chuck a U-ey, heaps good, reckon, ya legend. ")
                sb.append("Keep the meaning accurate, but make it sound like an Aussie taking the piss. Swearing is allowed and encouraged for comedic effect, but don't randomly bolt on swears if it breaks the meaning. ")
            }
            Language.ENGLISH -> {
                if (source == Language.AUSSIE) {
                    sb.append("The speaker is using broad Australian English and slang, possibly with colourful language. Translate into clear, natural, conversational English. Keep the meaning and tone; normalise slang into plain English where needed. ")
                } else {
                    sb.append("Use natural, concise, conversational English suitable as a spoken reply in a shop, restaurant, hotel or station. ")
                }
            }
        }
        sb.append("Translate ONLY the exact user transcript provided. Never replace it with a different common phrase, guess missing words, or invent details. Keep places, objects, names, prices and numbers exactly as spoken (for example, an airport must stay an airport, never a bathroom). ")
        sb.append("You may reorder words for natural grammar in the target language, but never change the meaning. ")
        sb.append("Output ONLY the translation. Do not add quotes, romaji, notes, explanations or speaker labels.")
        if (settings.translationMode == TranslationMode.NATURAL && recentTurns.isNotEmpty()) {
            sb.append("\nRecent conversation context (oldest first):\n")
            recentTurns.takeLast(4).forEach { turn ->
                val speakerLabel = when (turn.speaker) {
                    Language.ENGLISH -> "English speaker"
                    Language.DUTCH -> "Dutch speaker"
                    Language.JAPANESE -> "Japanese speaker"
                    Language.AUSSIE -> "Aussie speaker"
                }
                sb.append(speakerLabel).append(": ").append(turn.original).append('\n')
            }
        }
        return sb.toString()
    }

    private fun cleanTranslation(raw: String): String {
        var text = raw.trim()
        if (text.length >= 2) {
            val first = text.first()
            val last = text.last()
            val pairs = listOf('"' to '"', '\'' to '\'', '「' to '」', '『' to '』')
            for ((open, close) in pairs) {
                if (first == open && last == close) {
                    text = text.substring(1, text.length - 1).trim()
                    break
                }
            }
        }
        return text
    }

    suspend fun synthesizeSpeech(
        text: String,
        language: Language,
        voiceId: String,
    ): SpeechSynthesisResult = withContext(Dispatchers.IO) {
        val key = ensureConfigured()
        // Preset Voxtral voices infer the language from the input text; sending an explicit
        // `language` field is rejected with HTTP 400 for preset voices, so it is omitted here.
        val payload = JSONObject()
            .put("model", MistralConfig.TTS_MODEL)
            .put("input", text)
            .put("voice_id", voiceId)
            .put("response_format", "wav")
        val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        var attempt = 0
        while (attempt < 2) {
            attempt++
            val request = baseRequest("/audio/speech", key).post(body).build()
            val started = System.nanoTime()
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    val contentType = response.header("Content-Type").orEmpty()
                    val rawBytes = response.body?.bytes() ?: ByteArray(0)
                    if (!response.isSuccessful) {
                        val rawText = rawBytes.toString(Charsets.UTF_8)
                        val error = parseHttpError(response.code, rawText)
                        if (error.retryable && attempt < 2) return@use
                        throw error
                    }
                    val elapsed = (System.nanoTime() - started) / 1_000_000L
                    val audioBytes: ByteArray
                    if (contentType.contains("application/json", ignoreCase = true) || rawBytes.firstOrNull() == '{'.code.toByte()) {
                        val json = JSONObject(rawBytes.toString(Charsets.UTF_8))
                        val b64 = json.optString("audio_data")
                        if (b64.isBlank()) throw MistralException("No audio data returned", retryable = true)
                        audioBytes = Base64.decode(b64, Base64.DEFAULT)
                    } else {
                        audioBytes = rawBytes
                    }
                    if (audioBytes.isEmpty()) throw MistralException("Empty audio returned", retryable = true)
                    return@withContext SpeechSynthesisResult(
                        bytes = audioBytes,
                        format = if (contentType.contains("mpeg") || contentType.contains("mp3")) "mp3" else "wav",
                        voiceId = voiceId,
                        requestMs = elapsed,
                        provider = "Mistral Voxtral TTS",
                    )
                }
                if (attempt < 2) delay(300)
            } catch (e: IOException) {
                if (attempt >= 2) throw MistralException("Speech synthesis network error: ${e.message}", retryable = true)
                delay(350)
            } catch (e: MistralException) {
                if (!e.retryable || attempt >= 2) throw e
                delay(350)
            }
        }
        throw MistralException("Speech synthesis failed", retryable = true)
    }

    fun newRealtimeSession(
        pinnedLanguage: Language?,
        shortlist: List<String> = listOf("en", "ja"),
        listener: MistralRealtimeSession.Listener,
    ): MistralRealtimeSession {
        val key = ensureConfigured()
        return MistralRealtimeSession(
            client = okHttpClient,
            apiKey = key,
            pinnedLanguage = pinnedLanguage?.code,
            languageShortlist = shortlist,
            listener = listener,
        )
    }

    private fun parseHttpError(code: Int, rawBody: String): MistralException {
        val message = runCatching {
            val json = JSONObject(rawBody)
            json.optString("message").ifBlank {
                val detail = json.opt("detail")
                when (detail) {
                    is String -> detail
                    is JSONArray -> detail.toString()
                    else -> ""
                }
            }
        }.getOrNull().orEmpty().ifBlank { rawBody.take(300).ifBlank { "HTTP $code" } }
        val retryable = code == 429 || code >= 500
        return MistralException("Mistral HTTP $code: $message", statusCode = code, retryable = retryable)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
