package com.japapp.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.japapp.data.AppSettings
import com.japapp.model.Language
import com.japapp.net.MistralClient
import com.japapp.net.MistralException
import com.japapp.net.MistralVoices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class PlaybackOutcome(
    val provider: String,
    val synthMs: Long,
    val played: Boolean,
    val error: String? = null,
)

/**
 * Speech generation: Mistral Voxtral TTS first, automatic fallback to Android's device TTS.
 * Playback is serialized and exposes hooks so the recognizer can be suppressed while speaking.
 */
class TtsService(
    private val context: Context,
    private val client: MistralClient,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val playMutex = Mutex()

    private var tts: TextToSpeech? = null
    private var ttsInitialized = false
    private var ttsInitFailed = false

    private var activeMediaPlayer: MediaPlayer? = null
    @Volatile
    private var activePlaybackFinish: ((Boolean) -> Unit)? = null

    private var activeTtsDeferred: CompletableDeferred<Boolean>? = null
    private var activeTtsUtteranceId: String? = null
    private var activeTtsStartCallback: (() -> Unit)? = null

    suspend fun speak(
        text: String,
        language: Language,
        settings: AppSettings,
        onBeforePlayback: suspend () -> Unit = {},
        onPlaybackStart: () -> Unit = {},
        onAfterPlayback: suspend () -> Unit = {},
    ): PlaybackOutcome = playMutex.withLock {
        if (text.isBlank()) return@withLock PlaybackOutcome("None", 0L, false, "Nothing to speak")
        val voiceId = settings.voiceIdFor(language)
        val speed = settings.speedFor(language)
        val volume = settings.playbackVolume.coerceIn(0f, 1f)
        var mistralError: String? = null

        if (client.hasApiKey() && voiceId != MistralVoices.SYSTEM_VOICE_ID) {
            val candidateVoices = buildList {
                add(voiceId)
                addAll(MistralVoices.fallbackVoiceIds(language, voiceId).take(2))
            }
            for (candidateVoiceId in candidateVoices) {
                var beforeCalled = false
                try {
                    val synth = client.synthesizeSpeech(text, language, candidateVoiceId)
                    onBeforePlayback()
                    beforeCalled = true
                    val played = playAudioBytes(synth.bytes, speed, volume, onPlaybackStart)
                    return@withLock PlaybackOutcome(
                        provider = synth.provider,
                        synthMs = synth.requestMs,
                        played = played,
                        error = if (played) null else "Audio playback failed",
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    mistralError = e.message ?: "Mistral TTS unavailable"
                    val status = (e as? MistralException)?.statusCode
                    if (status == 401 || status == 403) break
                    // Try the next Mistral voice preset for this language before device TTS fallback.
                } finally {
                    if (beforeCalled) runCatching { onAfterPlayback() }
                }
            }
        }

        var beforeCalled = false
        try {
            val outcome = playWithAndroidTts(
                text = text,
                language = language,
                speed = speed,
                volume = volume,
                onBeforePlayback = {
                    onBeforePlayback()
                    beforeCalled = true
                },
                onPlaybackStart = onPlaybackStart,
            )
            return@withLock PlaybackOutcome(
                provider = "Device TTS (fallback)",
                synthMs = outcome.synthMs,
                played = outcome.played,
                error = if (outcome.played) mistralError else (mistralError ?: outcome.error),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return@withLock PlaybackOutcome(
                provider = "Device TTS (fallback)",
                synthMs = 0L,
                played = false,
                error = mistralError ?: e.message ?: "Device TTS failed",
            )
        } finally {
            if (beforeCalled) runCatching { onAfterPlayback() }
        }
    }

    private suspend fun playAudioBytes(
        bytes: ByteArray,
        speed: Float,
        volume: Float,
        onStart: () -> Unit,
    ): Boolean {
        val isWav = bytes.size > 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
        val file = File(context.cacheDir, "japapp_tts_${System.nanoTime()}.${if (isWav) "wav" else "mp3"}")
        return try {
            file.writeBytes(bytes)
            withContext(Dispatchers.Main.immediate) {
                var player: MediaPlayer? = null
                try {
                    val mp = MediaPlayer()
                    player = mp
                    activeMediaPlayer = mp
                    mp.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    mp.setDataSource(file.absolutePath)
                    mp.prepare()
                    mp.setVolume(volume, volume)
                    runCatching {
                        val params = mp.playbackParams
                        params.speed = speed.coerceIn(0.5f, 2.0f)
                        mp.playbackParams = params
                    }
                    val result = suspendCancellableCoroutine<Boolean> { cont ->
                        val finished = AtomicBoolean(false)
                        fun finish(ok: Boolean) {
                            if (finished.compareAndSet(false, true)) {
                                activePlaybackFinish = null
                                if (cont.isActive) cont.resume(ok)
                            }
                        }
                        activePlaybackFinish = { ok -> finish(ok) }
                        cont.invokeOnCancellation { finish(false) }
                        mp.setOnCompletionListener { finish(true) }
                        mp.setOnErrorListener { _, _, _ ->
                            finish(false)
                            true
                        }
                        onStart()
                        mp.start()
                    }
                    result
                } catch (e: Exception) {
                    false
                } finally {
                    activePlaybackFinish = null
                    activeMediaPlayer = null
                    runCatching { player?.release() }
                    runCatching { file.delete() }
                }
            }
        } catch (ce: CancellationException) {
            runCatching { file.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { file.delete() }
            false
        }
    }

    private data class AndroidTtsOutcome(
        val played: Boolean,
        val synthMs: Long,
        val error: String? = null,
    )

    private suspend fun playWithAndroidTts(
        text: String,
        language: Language,
        speed: Float,
        volume: Float,
        onBeforePlayback: suspend () -> Unit,
        onPlaybackStart: () -> Unit,
    ): AndroidTtsOutcome = withContext(Dispatchers.Main.immediate) {
        val engine = ensureTts() ?: return@withContext AndroidTtsOutcome(false, 0L, "Device TTS unavailable")
        val primaryLocale = when (language) {
            Language.JAPANESE -> Locale.JAPAN
            Language.DUTCH -> Locale("nl", "NL")
            Language.AUSSIE -> Locale("en", "AU")
            Language.ENGLISH -> Locale.UK
        }
        var langResult = engine.setLanguage(primaryLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallbackLocale = when (language) {
                Language.JAPANESE -> Locale.JAPANESE
                Language.DUTCH -> Locale("nl")
                else -> Locale.ENGLISH
            }
            langResult = engine.setLanguage(fallbackLocale)
        }
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            return@withContext AndroidTtsOutcome(false, 0L, "No device voice for ${language.englishName}")
        }
        engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))

        val utteranceId = "japapp_${System.nanoTime()}"
        val deferred = CompletableDeferred<Boolean>()
        activeTtsDeferred = deferred
        activeTtsUtteranceId = utteranceId
        activeTtsStartCallback = onPlaybackStart
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        val startedAt = System.nanoTime()
        onBeforePlayback()
        val speakResult = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (speakResult != TextToSpeech.SUCCESS) {
            activeTtsDeferred = null
            activeTtsUtteranceId = null
            activeTtsStartCallback = null
            return@withContext AndroidTtsOutcome(false, 0L, "Device TTS could not start")
        }
        val played = try {
            deferred.await()
        } catch (ce: CancellationException) {
            runCatching { engine.stop() }
            throw ce
        } finally {
            activeTtsDeferred = null
            activeTtsUtteranceId = null
            activeTtsStartCallback = null
        }
        AndroidTtsOutcome(
            played = played,
            synthMs = (System.nanoTime() - startedAt) / 1_000_000L,
            error = if (played) null else "Device TTS error",
        )
    }

    private suspend fun ensureTts(): TextToSpeech? = withContext(Dispatchers.Main.immediate) {
        if (ttsInitialized) return@withContext tts
        if (ttsInitFailed) return@withContext null
        val initDeferred = CompletableDeferred<Boolean>()
        val engine = TextToSpeech(context) { status ->
            initDeferred.complete(status == TextToSpeech.SUCCESS)
        }
        tts = engine
        val initialized = withTimeoutOrNull(6000L) { initDeferred.await() } ?: false
        if (!initialized) {
            ttsInitFailed = true
            runCatching { engine.shutdown() }
            tts = null
            return@withContext null
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId != null && utteranceId == activeTtsUtteranceId) {
                    activeTtsStartCallback?.invoke()
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null && utteranceId == activeTtsUtteranceId) {
                    activeTtsDeferred?.complete(true)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId != null && utteranceId == activeTtsUtteranceId) {
                    activeTtsDeferred?.complete(false)
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId != null && utteranceId == activeTtsUtteranceId) {
                    activeTtsDeferred?.complete(false)
                }
            }
        })
        ttsInitialized = true
        return@withContext engine
    }

    fun stop() {
        mainHandler.post {
            activePlaybackFinish?.invoke(false)
            runCatching { activeMediaPlayer?.stop() }
            runCatching { activeMediaPlayer?.release() }
            activeMediaPlayer = null
            runCatching { tts?.stop() }
            activeTtsDeferred?.complete(false)
        }
    }

    fun release() {
        stop()
        mainHandler.post {
            runCatching { tts?.shutdown() }
            tts = null
            ttsInitialized = false
        }
    }
}
