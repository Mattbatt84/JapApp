package com.japapp.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import com.japapp.data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Captures raw 16 kHz mono PCM from the microphone with voice processing, an energy-based
 * VAD with pre-roll, adaptive silence detection, and waveform levels for the UI.
 */
class AudioCaptureManager(private val context: Context) {
    interface Listener {
        fun onLevel(level: Float)
        fun onSpeechStart(preRoll: ByteArray)
        fun onSpeechFrame(pcm: ByteArray)
        fun onSpeechEnd(utterancePcm: ByteArray, durationMs: Long)
        fun onError(message: String)
    }

    @Volatile
    private var running = false
    @Volatile
    private var activeRecord: AudioRecord? = null
    private var job: Job? = null

    fun isRunning(): Boolean = running

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        settingsProvider: () -> AppSettings,
        ignoreInitialMs: Long = 200L,
        listener: Listener,
    ) {
        stop()
        running = true
        job = scope.launch(Dispatchers.IO) {
            runLoop(settingsProvider, ignoreInitialMs, listener)
        }
    }

    fun stop() {
        running = false
        val record = activeRecord
        activeRecord = null
        if (record != null) {
            runCatching { record.stop() }
        }
        job?.cancel()
        job = null
    }

    @SuppressLint("MissingPermission")
    private suspend fun CoroutineScope.runLoop(
        settingsProvider: () -> AppSettings,
        ignoreInitialMs: Long,
        listener: Listener,
    ) {
        val sampleRate = 16000
        val frameSamples = 320 // 20 ms
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).let { if (it > 0) it else frameSamples * 4 }
        val bufferSizeBytes = max(minBuffer * 2, frameSamples * 2 * 4)

        val initialSettings = settingsProvider()
        val useVoiceProcessing = initialSettings.echoCancellation || initialSettings.noiseSuppression
        // VOICE_RECOGNITION avoids OEM voice-call processing that was mangling far-field speech.
        val source = if (useVoiceProcessing) {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        } else {
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        }

        var record: AudioRecord? = null
        var aec: AcousticEchoCanceler? = null
        var ns: NoiseSuppressor? = null
        var agc: AutomaticGainControl? = null

        try {
            record = AudioRecord(
                source,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSizeBytes,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                record = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes,
                )
            }
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                listener.onError("Microphone unavailable")
                return
            }
            activeRecord = record
            val sessionId = record.audioSessionId
            runCatching {
                if (initialSettings.echoCancellation && AcousticEchoCanceler.isAvailable()) {
                    aec = AcousticEchoCanceler.create(sessionId)?.also { it.enabled = true }
                }
            }
            runCatching {
                if (initialSettings.noiseSuppression && NoiseSuppressor.isAvailable()) {
                    ns = NoiseSuppressor.create(sessionId)?.also { it.enabled = true }
                }
            }
            runCatching {
                if (initialSettings.echoCancellation && AutomaticGainControl.isAvailable()) {
                    agc = AutomaticGainControl.create(sessionId)?.also { it.enabled = true }
                }
            }

            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                listener.onError("Could not start microphone recording")
                return
            }

            val startedAt = System.nanoTime()
            val ignoreUntilNanos = startedAt + ignoreInitialMs * 1_000_000L
            val readBuffer = ShortArray(frameSamples)

            val preRoll = ArrayDeque<ByteArray>()
            val preRollMaxFrames = 25 // 500 ms
            var inSpeech = false
            var onsetFrames = 0
            var silenceMs = 0
            var noiseFloor = 0.005f
            var displayLevel = 0f
            var lastLevelEmitAt = 0L
            var utterance = ByteArrayOutputStream()
            var utteranceMs = 0L

            fun resetUtterance() {
                utterance = ByteArrayOutputStream()
                utteranceMs = 0L
            }

            while (isActive && running) {
                val read = record.read(readBuffer, 0, frameSamples)
                if (read <= 0) {
                    if (read < 0 && running) {
                        listener.onError("Microphone read error ($read)")
                        break
                    }
                    continue
                }
                val now = System.nanoTime()
                val settings = settingsProvider()
                val rms = PcmUtils.rms(readBuffer, read)
                val sensitivity = settings.micSensitivity.coerceIn(0f, 1f)

                val rawLevel = (sqrt(rms) * (1.3f + sensitivity * 2.4f)).coerceIn(0f, 1f)
                displayLevel = displayLevel * 0.55f + rawLevel * 0.45f

                if (now >= ignoreUntilNanos) {
                    if (now - lastLevelEmitAt >= 33_000_000L) {
                        lastLevelEmitAt = now
                        listener.onLevel(displayLevel)
                    }

                    val baseThreshold = (0.026f - 0.020f * sensitivity).coerceAtLeast(0.006f)
                    val effectiveThreshold = max(baseThreshold, noiseFloor * 2.2f)
                    val frameBytes = PcmUtils.shortsToLittleEndianBytes(readBuffer, read)
                    val frameMs = 20L

                    if (!inSpeech) {
                        noiseFloor = noiseFloor * 0.98f + rms * 0.02f
                        preRoll.addLast(frameBytes)
                        while (preRoll.size > preRollMaxFrames) preRoll.removeFirst()
                        if (rms > effectiveThreshold) {
                            onsetFrames++
                        } else {
                            onsetFrames = 0
                        }
                        if (onsetFrames >= 2) {
                            inSpeech = true
                            silenceMs = 0
                            resetUtterance()
                            preRoll.forEach { utterance.write(it) }
                            utteranceMs += preRoll.size * frameMs
                            listener.onSpeechStart(utterance.toByteArray())
                        }
                    } else {
                        utterance.write(frameBytes)
                        utteranceMs += frameMs
                        listener.onSpeechFrame(frameBytes)

                        if (rms > effectiveThreshold) {
                            silenceMs = 0
                        } else {
                            silenceMs += frameMs.toInt()
                        }
                        val shouldEnd = silenceMs >= settings.silenceDurationMs || utteranceMs >= MAX_UTTERANCE_MS
                        if (shouldEnd) {
                            val data = utterance.toByteArray()
                            val duration = utteranceMs
                            inSpeech = false
                            onsetFrames = 0
                            silenceMs = 0
                            preRoll.clear()
                            resetUtterance()
                            if (duration >= MIN_UTTERANCE_MS && data.isNotEmpty()) {
                                listener.onSpeechEnd(data, duration)
                            }
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            if (running) listener.onError("Microphone permission denied")
        } catch (e: Throwable) {
            if (running) listener.onError(e.message ?: "Audio capture error")
        } finally {
            activeRecord = null
            running = false
            runCatching { aec?.release() }
            runCatching { ns?.release() }
            runCatching { agc?.release() }
            runCatching { record?.stop() }
            runCatching { record?.release() }
        }
    }

    companion object {
        private const val MIN_UTTERANCE_MS = 300L
        private const val MAX_UTTERANCE_MS = 15000L
    }
}
