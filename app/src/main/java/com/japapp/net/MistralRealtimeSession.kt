package com.japapp.net

import android.util.Base64
import com.japapp.model.TranscriptionResult
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Persistent streaming transcription session using Mistral's realtime WebSocket API.
 * Audio is 16-bit signed little-endian mono PCM at 16 kHz, sent in 100 ms chunks.
 */
class MistralRealtimeSession(
    private val client: OkHttpClient,
    private val apiKey: String,
    private val pinnedLanguage: String?,
    private val languageShortlist: List<String>,
    private val listener: Listener,
) {
    interface Listener {
        fun onReady()
        fun onDelta(text: String)
        fun onDone(result: TranscriptionResult)
        fun onError(error: Throwable)
    }

    private val lock = Any()
    private val queuedChunks = ArrayDeque<ByteArray>()
    private val pendingPcm = ByteArrayOutputStream()
    private var webSocket: WebSocket? = null
    private var ready = false
    private var finishRequested = false
    private var closed = false
    private var updatedSent = false
    private val terminalNotified = AtomicBoolean(false)
    private var audioStartNanos: Long? = null

    fun connect() {
        val url = "${MistralConfig.REALTIME_URL}?model=${MistralConfig.REALTIME_MODEL}"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .build()
        webSocket = client.newWebSocket(request, socketListener)
    }

    fun appendPcm(pcm: ByteArray) {
        if (pcm.isEmpty()) return
        synchronized(lock) {
            if (closed || finishRequested) return
            if (audioStartNanos == null) audioStartNanos = System.nanoTime()
            pendingPcm.write(pcm)
            while (pendingPcm.size() >= CHUNK_BYTES) {
                val all = pendingPcm.toByteArray()
                val chunk = all.copyOfRange(0, CHUNK_BYTES)
                pendingPcm.reset()
                if (all.size > CHUNK_BYTES) pendingPcm.write(all, CHUNK_BYTES, all.size - CHUNK_BYTES)
                enqueueOrSendLocked(chunk)
            }
        }
    }

    fun finish() {
        val shouldSendEnd: Boolean
        var finalChunk: ByteArray? = null
        synchronized(lock) {
            if (closed || finishRequested) return
            finishRequested = true
            if (pendingPcm.size() > 0) {
                finalChunk = pendingPcm.toByteArray()
                pendingPcm.reset()
            }
            shouldSendEnd = ready
            if (finalChunk != null) enqueueOrSendLocked(finalChunk!!)
            if (shouldSendEnd) {
                flushQueueLocked()
                webSocket?.send(JSONObject().put("type", "input_audio.end").toString())
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            if (closed) return
            closed = true
            queuedChunks.clear()
            pendingPcm.reset()
            webSocket?.close(1000, "cancelled")
        }
        terminalNotified.set(true)
    }

    fun isReady(): Boolean = synchronized(lock) { ready && !closed && !finishRequested }

    private fun enqueueOrSendLocked(chunk: ByteArray) {
        if (ready) {
            sendChunkLocked(chunk)
        } else {
            while (queuedChunks.size >= MAX_QUEUED_CHUNKS) queuedChunks.removeFirst()
            queuedChunks.addLast(chunk)
        }
    }

    private fun flushQueueLocked() {
        while (queuedChunks.isNotEmpty()) {
            sendChunkLocked(queuedChunks.removeFirst())
        }
    }

    private fun sendChunkLocked(chunk: ByteArray) {
        val json = JSONObject()
            .put("type", "input_audio.append")
            .put("audio", Base64.encodeToString(chunk, Base64.NO_WRAP))
        webSocket?.send(json.toString())
    }

    private fun sendSessionUpdateLocked() {
        if (updatedSent) return
        updatedSent = true
        val session = JSONObject()
            .put(
                "audio_format",
                JSONObject()
                    .put("encoding", "pcm_s16le")
                    .put("sample_rate", MistralConfig.AUDIO_SAMPLE_RATE)
            )
            .put("target_streaming_delay_ms", MistralConfig.REALTIME_STREAMING_DELAY_MS)
        if (!pinnedLanguage.isNullOrBlank()) {
            session.put("language", pinnedLanguage)
        } else {
            session.put("languages", JSONArray(languageShortlist))
        }
        val message = JSONObject()
            .put("type", "session.update")
            .put("session", session)
        webSocket?.send(message.toString())
    }

    private fun notifyErrorOnce(error: Throwable) {
        if (terminalNotified.compareAndSet(false, true)) {
            listener.onError(error)
        }
    }

    private fun notifyDoneOnce(result: TranscriptionResult) {
        if (terminalNotified.compareAndSet(false, true)) {
            listener.onDone(result)
        }
    }

    private val socketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            // Wait for session.created before sending session.update.
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val event = runCatching { JSONObject(text) }.getOrNull() ?: return
            when (event.optString("type")) {
                "session.created" -> synchronized(lock) { sendSessionUpdateLocked() }
                "session.updated" -> {
                    val shouldSendEnd: Boolean
                    synchronized(lock) {
                        ready = true
                        flushQueueLocked()
                        shouldSendEnd = finishRequested
                        if (shouldSendEnd) {
                            webSocket.send(JSONObject().put("type", "input_audio.end").toString())
                        }
                    }
                    listener.onReady()
                }
                "transcription.text.delta" -> {
                    val delta = event.optString("text")
                    if (delta.isNotEmpty()) listener.onDelta(delta)
                }
                "transcription.done" -> {
                    val transcript = event.optString("text").trim()
                    val languageCode = event.optString("language").takeIf { it.isNotBlank() && it != "null" }
                    val usage = event.optJSONObject("usage")
                    val audioSeconds = usage?.optDouble("prompt_audio_seconds", 0.0) ?: 0.0
                    synchronized(lock) {
                        closed = true
                        if (audioStartNanos == null) audioStartNanos = System.nanoTime()
                    }
                    val elapsed = audioStartNanos?.let { (System.nanoTime() - it) / 1_000_000L } ?: 0L
                    val result = if (transcript.isBlank()) {
                        null
                    } else {
                        TranscriptionResult(
                            text = transcript,
                            language = LanguageDetector.resolve(languageCode, transcript),
                            audioSeconds = audioSeconds,
                            durationMs = elapsed,
                        )
                    }
                    if (result != null) {
                        notifyDoneOnce(result)
                    } else {
                        notifyErrorOnce(MistralException("Empty transcription received", retryable = true))
                    }
                    webSocket.close(1000, "done")
                }
                "error" -> {
                    val errorObj = event.optJSONObject("error")
                    val message = errorObj?.optString("message")?.ifBlank { null } ?: "Realtime transcription error"
                    val code = errorObj?.optString("code")
                    val error = MistralException("Mistral realtime error: $message" + if (code.isNullOrBlank()) "" else " ($code)")
                    notifyErrorOnce(error)
                    synchronized(lock) { closed = true }
                    webSocket.close(1000, "error")
                }
                "transcription.flush_done" -> Unit
                else -> Unit
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val detail = response?.let { "HTTP ${it.code}" }
            val message = t.message?.takeIf { it.isNotBlank() } ?: "Realtime connection failed"
            synchronized(lock) { closed = true }
            notifyErrorOnce(MistralException(if (detail != null) "$message ($detail)" else message, retryable = true))
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            val wasDone = terminalNotified.get()
            synchronized(lock) { closed = true }
            if (!wasDone) {
                notifyErrorOnce(MistralException("Realtime connection closed ($code $reason)", retryable = true))
            }
        }
    }

    companion object {
        private const val CHUNK_BYTES = 3200 // 100 ms of 16 kHz, 16-bit mono PCM
        private const val MAX_QUEUED_CHUNKS = 60
    }
}
