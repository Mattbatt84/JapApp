package com.japapp

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.japapp.audio.AudioCaptureManager
import com.japapp.audio.PcmUtils
import com.japapp.data.ApiKeyStore
import com.japapp.data.AppSettings
import com.japapp.data.CostRepository
import com.japapp.data.SettingsRepository
import com.japapp.data.TranslationMode
import com.japapp.model.ApiKeyInfo
import com.japapp.model.ConnectionUiState
import com.japapp.model.KeyValidationState
import com.japapp.model.ConversationStatus
import com.japapp.model.ConversationTurn
import com.japapp.model.ConversationUiState
import com.japapp.model.DiagnosticsUiState
import com.japapp.model.Language
import com.japapp.model.ServiceStatus
import com.japapp.model.TranscriptionResult
import com.japapp.model.tapForcedLanguage
import com.japapp.model.translationTarget
import com.japapp.net.CostEstimator
import com.japapp.net.LanguageDetector
import com.japapp.net.MissingApiKeyException
import com.japapp.net.MistralClient
import com.japapp.net.MistralConfig
import com.japapp.net.MistralException
import com.japapp.net.MistralRealtimeSession
import com.japapp.speech.PlaybackOutcome
import com.japapp.speech.TtsService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.Channel
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

class JapAppViewModel(application: Application) : AndroidViewModel(application) {

    private data class UtteranceItem(
        val id: Long,
        val pcm: ByteArray,
        val durationMs: Long,
        val endedAtNanos: Long,
        val deferred: CompletableDeferred<TranscriptionResult?>?,
        val forcedLanguage: Language?,
    )

    private inner class RealtimeHandle(
        val id: Long,
        val forcedLanguage: Language? = null,
    ) {
        @Volatile
        var utteranceId: Long? = null
        @Volatile
        var deferred: CompletableDeferred<TranscriptionResult?>? = null
        val interim = StringBuilder()
        @Volatile
        var session: MistralRealtimeSession? = null
    }

    private val appContext: Context = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    val settings: StateFlow<AppSettings> = settingsRepository.settings

    private val apiKeyStore = ApiKeyStore(appContext)
    private val mistral = MistralClient(apiKeyStore)
    private val audioCapture = AudioCaptureManager(appContext)
    private val ttsService = TtsService(appContext, mistral)
    private val costRepository = CostRepository(appContext)

    val todayCostUsd: StateFlow<Double> = costRepository.todayCostUsd
    val lastConversationCostUsd: StateFlow<Double> = costRepository.lastConversationCostUsd

    private val _apiKeyInfo = MutableStateFlow(
        ApiKeyInfo(configured = apiKeyStore.hasKey(), maskedKey = apiKeyStore.maskedKey())
    )
    val apiKeyInfo: StateFlow<ApiKeyInfo> = _apiKeyInfo.asStateFlow()

    private val _keyValidation = MutableStateFlow(KeyValidationState())
    val keyValidation: StateFlow<KeyValidationState> = _keyValidation.asStateFlow()

    private val _conversation = MutableStateFlow(ConversationUiState())
    val conversation: StateFlow<ConversationUiState> = _conversation.asStateFlow()

    private val _diagnostics = MutableStateFlow(DiagnosticsUiState())
    val diagnostics: StateFlow<DiagnosticsUiState> = _diagnostics.asStateFlow()

    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val networkAvailableFlow = MutableStateFlow(isNetworkOnline())

    private val _connection = MutableStateFlow(
        ConnectionUiState(
            networkAvailable = networkAvailableFlow.value,
            serviceStatus = if (networkAvailableFlow.value) ServiceStatus.CHECKING else ServiceStatus.OFFLINE,
            detail = if (networkAvailableFlow.value) "Checking connection..." else "No internet connection",
        )
    )
    val connection: StateFlow<ConnectionUiState> = _connection.asStateFlow()

    private val serviceCheckRunning = AtomicBoolean(false)
    private var pipelineJob: Job? = null
    private var timerJob: Job? = null
    private var utteranceQueue = Channel<UtteranceItem>(Channel.UNLIMITED)

    @Volatile
    private var utteranceCounter = 0L

    @Volatile
    private var currentUtteranceId = 0L

    @Volatile
    private var activeHandle: RealtimeHandle? = null

    @Volatile
    private var prefetchedHandle: RealtimeHandle? = null

    private var nextHandleId = 1L
    private var captureSuspendedForPlayback = false
    private var playbackGeneration = 0L
    private var micTestCapture: AudioCaptureManager? = null
    private var armTimeoutJob: Job? = null

    @Volatile
    private var armedLanguage: Language? = null

    @Volatile
    private var currentUtteranceForcedLanguage: Language? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handleNetworkMaybeChanged()
        }

        override fun onLost(network: Network) {
            handleNetworkMaybeChanged()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            handleNetworkMaybeChanged()
        }
    }

    init {
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        costRepository.refresh()
        checkServiceConnection()
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                costRepository.refresh()
                checkServiceConnection()
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------------------------------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val previous = settingsRepository.settings.value
        settingsRepository.update(transform)
        val updated = settingsRepository.settings.value
        if (previous.companionLanguage != updated.companionLanguage || previous.primaryLanguage != updated.primaryLanguage) {
            _conversation.update {
                it.copy(
                    manualInputLanguage = updated.primaryLanguage,
                    primaryLanguage = updated.primaryLanguage,
                    companionLanguage = updated.companionLanguage,
                    armedSpeaker = null,
                )
            }
            clearArmedState()
            cancelPrefetchedHandle()
            if (_conversation.value.active && !_conversation.value.paused) {
                prewarmRealtime()
            }
        }
        if (previous.autoLanguageDetection != updated.autoLanguageDetection) {
            cancelPrefetchedHandle()
            if (_conversation.value.active && !_conversation.value.paused) {
                prewarmRealtime()
            }
        }
        if ((previous.noiseSuppression != updated.noiseSuppression || previous.echoCancellation != updated.echoCancellation) &&
            _conversation.value.active && _conversation.value.listening && !captureSuspendedForPlayback
        ) {
            audioCapture.stop()
            startAudioCapture()
        }
    }

    fun toggleSwapLanguages() {
        updateSettings { it.copy(swapLanguages = !it.swapLanguages) }
    }

    fun toggleManualInputLanguage() {
        val settings = settingsRepository.settings.value
        val primary = settings.primaryLanguage
        val companion = settings.companionLanguage
        _conversation.update { s ->
            s.copy(manualInputLanguage = if (s.manualInputLanguage == primary) companion else primary)
        }
        cancelPrefetchedHandle()
        if (_conversation.value.active && !_conversation.value.paused) {
            prewarmRealtime()
        }
    }

    fun dismissError() {
        _conversation.update { it.copy(errorMessage = null) }
    }

    fun hasApiKey(): Boolean = apiKeyStore.hasKey()

    /** Generates an offline QR bitmap of the saved key for sharing with another phone. Never log the key. */
    fun generateApiKeyQrBitmap(sizePx: Int = 640): android.graphics.Bitmap? {
        val key = apiKeyStore.getKey() ?: return null
        return runCatching { com.japapp.qr.ApiKeyQr.encode(key, sizePx) }.getOrNull()
    }

    fun validateAndSaveApiKey(candidate: String) {
        val key = candidate.replace(Regex("\\s+"), "")
        if (key.isBlank()) {
            _keyValidation.value = KeyValidationState(message = "Enter a Mistral API key.")
            return
        }
        if (_keyValidation.value.saving) return
        _keyValidation.value = KeyValidationState(saving = true, message = "Verifying key with Mistral...")
        viewModelScope.launch {
            val result = mistral.validateKey(key)
            if (result.status == ServiceStatus.CONNECTED) {
                if (apiKeyStore.saveKey(key)) {
                    _apiKeyInfo.value = ApiKeyInfo(configured = true, maskedKey = apiKeyStore.maskedKey())
                    _keyValidation.value = KeyValidationState(success = true, message = "API key verified and saved")
                    _connection.update {
                        it.copy(
                            networkAvailable = true,
                            serviceStatus = ServiceStatus.CONNECTED,
                            roundTripMs = result.roundTripMs.takeIf { v -> v > 0 },
                            lastCheckedAt = System.currentTimeMillis(),
                            detail = result.detail,
                        )
                    }
                    _diagnostics.update { d ->
                        d.copy(apiRoundTripMs = result.roundTripMs.takeIf { v -> v > 0 } ?: d.apiRoundTripMs)
                    }
                    if (_conversation.value.active && !_conversation.value.paused) {
                        prewarmRealtime()
                    }
                } else {
                    _keyValidation.value = KeyValidationState(
                        message = "Could not save the API key securely on this device."
                    )
                }
            } else {
                val message = when (result.status) {
                    ServiceStatus.INVALID_KEY -> "Mistral rejected this key. Check it for typos and try again."
                    ServiceStatus.OFFLINE -> "No internet connection. Connect and verify again."
                    ServiceStatus.UNAVAILABLE -> "Mistral is unavailable right now. Try again shortly."
                    else -> result.detail
                }
                _keyValidation.value = KeyValidationState(message = message)
            }
        }
    }

    fun removeApiKey() {
        apiKeyStore.clear()
        _apiKeyInfo.value = ApiKeyInfo(configured = false, maskedKey = null)
        _keyValidation.value = KeyValidationState(message = "API key removed.")
        cancelPrefetchedHandle()
        if (_conversation.value.active) {
            endConversation()
        }
        _connection.update {
            it.copy(
                serviceStatus = ServiceStatus.NOT_CONFIGURED,
                roundTripMs = null,
                lastCheckedAt = System.currentTimeMillis(),
                detail = "Mistral API key not configured",
            )
        }
    }

    fun resetKeyValidation() {
        _keyValidation.value = KeyValidationState()
    }

    fun setHistoryVisible(visible: Boolean) {
        _conversation.update { it.copy(historyVisible = visible) }
    }

    fun clearHistory() {
        _conversation.update { it.copy(history = emptyList(), latestTurn = null) }
    }

    /**
     * Explicit "tap to speak" for either participant. Pins the next utterance to the tapped
     * speaker's language, interrupts any playing translation and resumes listening immediately.
     */
    fun armSpeaker(language: Language) {
        val state = _conversation.value
        if (!state.active) return
        viewModelScope.launch {
            if (_conversation.value.paused) {
                resumeConversation()
            }
            if (!networkAvailableFlow.value) {
                _conversation.update { it.copy(errorMessage = "No internet connection. Waiting to reconnect...") }
                return@launch
            }
            playbackGeneration++
            ttsService.stop()
            captureSuspendedForPlayback = false
            armTimeoutJob?.cancel()
            armedLanguage = language
            _conversation.update {
                it.copy(
                    armedSpeaker = language,
                    errorMessage = null,
                    reconnecting = false,
                )
            }
            cancelPrefetchedHandle()
            prewarmRealtime()
            if (_conversation.value.active && !_conversation.value.paused && !_conversation.value.recordingSpeech) {
                startAudioCapture()
            }
            armTimeoutJob = viewModelScope.launch {
                delay(9000L)
                if (armedLanguage == language) {
                    armedLanguage = null
                    _conversation.update { if (it.armedSpeaker == language) it.copy(armedSpeaker = null) else it }
                    cancelPrefetchedHandle()
                    if (_conversation.value.active && !_conversation.value.paused) {
                        prewarmRealtime()
                    }
                }
            }
        }
    }

    private fun clearArmedState() {
        armTimeoutJob?.cancel()
        armTimeoutJob = null
        armedLanguage = null
    }

    // ---------------------------------------------------------------------------------------------
    // Connection management
    // ---------------------------------------------------------------------------------------------

    private fun isNetworkOnline(): Boolean {
        return try {
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            true
        }
    }

    private fun handleNetworkMaybeChanged() {
        val online = isNetworkOnline()
        if (online == networkAvailableFlow.value) return
        networkAvailableFlow.value = online
        viewModelScope.launch { handleNetworkStateChanged(online) }
    }

    private suspend fun handleNetworkStateChanged(online: Boolean) {
        if (!online) {
            _connection.update {
                it.copy(
                    networkAvailable = false,
                    serviceStatus = ServiceStatus.OFFLINE,
                    detail = "No internet connection",
                    lastCheckedAt = System.currentTimeMillis(),
                )
            }
            val state = _conversation.value
            if (state.active && !state.paused) {
                val wasRecording = state.recordingSpeech
                clearArmedState()
                audioCapture.stop()
                abortActiveRecordingHandle()
                cancelPrefetchedHandle()
                _conversation.update { s ->
                    if (!s.active) s else s.copy(
                        reconnecting = true,
                        listening = false,
                        recordingSpeech = false,
                        inputLevel = 0f,
                        armedSpeaker = null,
                        activeSpeaker = if (wasRecording) null else s.activeSpeaker,
                        interimEnglish = if (wasRecording) "" else s.interimEnglish,
                        interimJapanese = if (wasRecording) "" else s.interimJapanese,
                        statusEnglish = if (wasRecording) ConversationStatus.READY else s.statusEnglish,
                        statusJapanese = if (wasRecording) ConversationStatus.READY else s.statusJapanese,
                    )
                }
            }
        } else {
            _connection.update { it.copy(networkAvailable = true) }
            checkServiceConnection()
            val state = _conversation.value
            if (state.active && !state.paused) {
                _conversation.update { it.copy(reconnecting = false) }
                prewarmRealtime()
                if (!captureSuspendedForPlayback) {
                    startAudioCapture()
                }
            }
        }
    }

    fun checkServiceConnection() {
        viewModelScope.launch {
            if (!serviceCheckRunning.compareAndSet(false, true)) return@launch
            try {
                val online = isNetworkOnline()
                networkAvailableFlow.value = online
                if (_connection.value.serviceStatus != ServiceStatus.CONNECTED) {
                    _connection.update {
                        it.copy(
                            networkAvailable = online,
                            serviceStatus = if (online) ServiceStatus.CHECKING else ServiceStatus.OFFLINE,
                            detail = if (online) "Checking connection..." else "No internet connection",
                        )
                    }
                }
                val result = if (!online) {
                    com.japapp.net.ServiceCheckResult(ServiceStatus.OFFLINE, 0L, "No internet connection")
                } else {
                    mistral.checkService()
                }
                _connection.update {
                    it.copy(
                        networkAvailable = online,
                        serviceStatus = result.status,
                        roundTripMs = result.roundTripMs.takeIf { v -> v > 0 },
                        lastCheckedAt = System.currentTimeMillis(),
                        detail = result.detail,
                    )
                }
                if (result.roundTripMs > 0) {
                    _diagnostics.update { it.copy(apiRoundTripMs = result.roundTripMs) }
                }
            } finally {
                serviceCheckRunning.set(false)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Conversation lifecycle
    // ---------------------------------------------------------------------------------------------

    fun startConversation() {
        if (_conversation.value.active) return
        if (!apiKeyStore.hasKey()) {
            _connection.update {
                it.copy(
                    serviceStatus = ServiceStatus.NOT_CONFIGURED,
                    detail = "Mistral API key not configured",
                )
            }
            return
        }
        micTestCapture?.stop()
        micTestCapture = null
        captureSuspendedForPlayback = false
        playbackGeneration++
        clearArmedState()
        currentUtteranceId = 0L
        utteranceCounter = 0L
        utteranceQueue = Channel(Channel.UNLIMITED)
        _diagnostics.update { d ->
            d.copy(
                apiRoundTripMs = _connection.value.roundTripMs ?: d.apiRoundTripMs,
                sttLatencyMs = null,
                translationLatencyMs = null,
                ttsLatencyMs = null,
                totalLatencyMs = null,
                sessionDurationMs = 0L,
                totalTokens = 0L,
                totalPromptTokens = 0L,
                totalCompletionTokens = 0L,
                totalAudioSeconds = 0.0,
                totalTtsCharacters = 0L,
                turnCount = 0,
                estimatedCostUsd = 0.0,
                lastSttProvider = "—",
                lastTtsProvider = "—",
                lastError = null,
                micTestActive = false,
                micTestPeak = 0f,
                micTestMessage = null,
                voiceTestMessage = null,
            )
        }
        _conversation.value = ConversationUiState(
            active = true,
            listening = false,
            statusEnglish = ConversationStatus.READY,
            statusJapanese = ConversationStatus.READY,
            sessionStartMs = System.currentTimeMillis(),
            manualInputLanguage = settingsRepository.settings.value.primaryLanguage,
            primaryLanguage = settingsRepository.settings.value.primaryLanguage,
            companionLanguage = settingsRepository.settings.value.companionLanguage,
        )
        startPipeline()
        startTimer()
        checkServiceConnection()
        viewModelScope.launch {
            if (networkAvailableFlow.value) {
                prewarmRealtime()
                startAudioCapture()
            } else {
                _conversation.update { it.copy(reconnecting = true, listening = false) }
            }
        }
    }

    fun pauseConversation() {
        if (!_conversation.value.active || _conversation.value.paused) return
        playbackGeneration++
        captureSuspendedForPlayback = false
        clearArmedState()
        audioCapture.stop()
        abortActiveRecordingHandle()
        cancelPrefetchedHandle()
        ttsService.stop()
        _conversation.update {
            it.copy(
                paused = true,
                reconnecting = false,
                listening = false,
                recordingSpeech = false,
                inputLevel = 0f,
                armedSpeaker = null,
                activeSpeaker = null,
                interimEnglish = "",
                interimJapanese = "",
            )
        }
    }

    fun resumeConversation() {
        if (!_conversation.value.active || !_conversation.value.paused) return
        captureSuspendedForPlayback = false
        _conversation.update {
            it.copy(
                paused = false,
                reconnecting = false,
                listening = false,
                recordingSpeech = false,
                inputLevel = 0f,
                armedSpeaker = null,
                activeSpeaker = null,
                interimEnglish = "",
                interimJapanese = "",
                statusEnglish = ConversationStatus.READY,
                statusJapanese = ConversationStatus.READY,
                errorMessage = null,
            )
        }
        if (networkAvailableFlow.value) {
            prewarmRealtime()
            startAudioCapture()
        } else {
            _conversation.update { it.copy(reconnecting = true) }
        }
    }

    fun endConversation() {
        playbackGeneration++
        captureSuspendedForPlayback = false
        clearArmedState()
        costRepository.setLastConversationCost(_conversation.value.conversationCostUsd)
        audioCapture.stop()
        micTestCapture?.stop()
        micTestCapture = null
        ttsService.stop()
        pipelineJob?.cancel()
        pipelineJob = null
        timerJob?.cancel()
        timerJob = null
        utteranceQueue.close()
        utteranceQueue = Channel(Channel.UNLIMITED)
        clearAllRealtimeHandles()
        currentUtteranceId = 0L
        utteranceCounter = 0L
        _conversation.value = ConversationUiState()
    }

    fun onAppBackgrounded() {
        if (_conversation.value.active && !_conversation.value.paused) {
            pauseConversation()
        }
    }

    fun onAppForegrounded() {
        costRepository.refresh()
        checkServiceConnection()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && _conversation.value.active) {
                val startedAt = _conversation.value.sessionStartMs
                _diagnostics.update {
                    it.copy(sessionDurationMs = if (startedAt > 0L) System.currentTimeMillis() - startedAt else 0L)
                }
                delay(500L)
            }
        }
    }

    private fun startPipeline() {
        pipelineJob?.cancel()
        pipelineJob = viewModelScope.launch(Dispatchers.IO) {
            for (item in utteranceQueue) {
                if (!_conversation.value.active) continue
                try {
                    processUtterance(item)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        handlePipelineFailure(item, e)
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Audio capture & speech callbacks
    // ---------------------------------------------------------------------------------------------

    private val audioListener = object : AudioCaptureManager.Listener {
        override fun onLevel(level: Float) {
            if (!_conversation.value.active) return
            if (_conversation.value.listening) {
                _conversation.update { if (it.listening) it.copy(inputLevel = level) else it }
            }
        }

        override fun onSpeechStart(preRoll: ByteArray) {
            handleSpeechStart(preRoll)
        }

        override fun onSpeechFrame(pcm: ByteArray) {
            val handle = activeHandle
            if (handle != null && handle.utteranceId == currentUtteranceId) {
                handle.session?.appendPcm(pcm)
            }
        }

        override fun onSpeechEnd(utterancePcm: ByteArray, durationMs: Long) {
            handleSpeechEnd(utterancePcm, durationMs)
        }

        override fun onError(message: String) {
            viewModelScope.launch { handleAudioError(message) }
        }
    }

    private fun startAudioCapture() {
        val state = _conversation.value
        if (!state.active || state.paused) return
        if (!networkAvailableFlow.value) return
        if (audioCapture.isRunning()) return
        captureSuspendedForPlayback = false
        audioCapture.start(
            scope = viewModelScope,
            settingsProvider = { settingsRepository.settings.value },
            ignoreInitialMs = 60L,
            listener = audioListener,
        )
        _conversation.update { it.copy(listening = true) }
    }

    private fun suppressCaptureForPlayback() {
        val state = _conversation.value
        if (!state.active) return
        captureSuspendedForPlayback = true
        audioCapture.stop()
        if (state.recordingSpeech) {
            abortActiveRecordingHandle()
            _conversation.update {
                it.copy(
                    listening = false,
                    recordingSpeech = false,
                    inputLevel = 0f,
                    activeSpeaker = null,
                    interimEnglish = "",
                    interimJapanese = "",
                    statusEnglish = ConversationStatus.READY,
                    statusJapanese = ConversationStatus.READY,
                )
            }
        } else {
            _conversation.update { it.copy(listening = false, inputLevel = 0f) }
        }
    }

    private fun resumeCaptureAfterPlayback() {
        captureSuspendedForPlayback = false
        val state = _conversation.value
        if (state.active && !state.paused && networkAvailableFlow.value) {
            prewarmRealtime()
            startAudioCapture()
        }
    }

    private fun handleAudioError(message: String) {
        clearArmedState()
        abortActiveRecordingHandle()
        cancelPrefetchedHandle()
        _diagnostics.update { it.copy(lastError = message) }
        _conversation.update {
            it.copy(
                listening = false,
                recordingSpeech = false,
                reconnecting = false,
                inputLevel = 0f,
                statusEnglish = if (it.paused) it.statusEnglish else ConversationStatus.READY,
                statusJapanese = if (it.paused) it.statusJapanese else ConversationStatus.READY,
                errorMessage = message,
            )
        }
    }

    private fun handleSpeechStart(preRoll: ByteArray) {
        val state = _conversation.value
        if (!state.active || state.paused) return
        val id = ++utteranceCounter
        currentUtteranceId = id
        val armed = effectiveArmedLanguage()
        currentUtteranceForcedLanguage = armed
        // Remember which bubble the user tapped for the listening indicator, even when STT
        // auto-detects the language instead of being pinned to that language.
        val uiHint = armedLanguage
        val handle = obtainHandleForSpeech()
        if (handle != null) {
            handle.utteranceId = id
            handle.deferred = CompletableDeferred()
            synchronized(handle.interim) { handle.interim.setLength(0) }
            handle.session?.appendPcm(preRoll)
        }
        clearArmedState()
        _conversation.update { s ->
            if (!s.active || s.paused) s else {
                val primaryTapped = uiHint != null && uiHint == s.primaryLanguage
                val companionTapped = uiHint != null && uiHint != s.primaryLanguage
                s.copy(
                    recordingSpeech = true,
                    activeSpeaker = uiHint,
                    armedSpeaker = null,
                    interimEnglish = "",
                    interimJapanese = "",
                    statusEnglish = when {
                        uiHint == null -> ConversationStatus.LISTENING
                        primaryTapped -> ConversationStatus.LISTENING
                        else -> ConversationStatus.PROCESSING
                    },
                    statusJapanese = when {
                        uiHint == null -> ConversationStatus.LISTENING
                        companionTapped -> ConversationStatus.LISTENING
                        else -> ConversationStatus.PROCESSING
                    },
                    errorMessage = null,
                )
            }
        }
    }

    private fun handleSpeechEnd(utterancePcm: ByteArray, durationMs: Long) {
        val id = currentUtteranceId
        val handle = activeHandle
        activeHandle = null
        if (handle != null) {
            handle.session?.finish()
        }
        val endedAtNanos = System.nanoTime()
        val speaker = _conversation.value.activeSpeaker
        _conversation.update { s ->
            if (!s.active) s else {
                val (primaryStatus, companionStatus) = when (speaker) {
                    s.primaryLanguage -> ConversationStatus.READY to ConversationStatus.PROCESSING
                    null -> ConversationStatus.PROCESSING to ConversationStatus.PROCESSING
                    else -> ConversationStatus.PROCESSING to ConversationStatus.READY
                }
                s.copy(
                    recordingSpeech = false,
                    inputLevel = 0f,
                    statusEnglish = primaryStatus,
                    statusJapanese = companionStatus,
                )
            }
        }
        val deferred = handle?.deferred
        val item = UtteranceItem(
            id = id,
            pcm = utterancePcm,
            durationMs = durationMs,
            endedAtNanos = endedAtNanos,
            deferred = deferred,
            forcedLanguage = handle?.forcedLanguage ?: currentUtteranceForcedLanguage,
        )
        currentUtteranceForcedLanguage = null
        if (!utteranceQueue.trySend(item).isSuccess) {
            // No active pipeline (ended while audio was finishing); ignore.
        }
        viewModelScope.launch {
            prewarmRealtime()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Realtime transcription session management
    // ---------------------------------------------------------------------------------------------

    private fun currentPinnedLanguage(): Language? {
        val s = _conversation.value
        return if (settingsRepository.settings.value.autoLanguageDetection) null else s.manualInputLanguage
    }

    private fun createHandle(forcedLanguage: Language? = null): RealtimeHandle {
        val handle = RealtimeHandle(nextHandleId++, forcedLanguage)
        val listener = object : MistralRealtimeSession.Listener {
            override fun onReady() {
                // Session is configured and ready for audio.
            }

            override fun onDelta(text: String) {
                onRealtimeDelta(handle, text)
            }

            override fun onDone(result: TranscriptionResult) {
                onRealtimeDone(handle, result)
            }

            override fun onError(error: Throwable) {
                onRealtimeError(handle, error)
            }
        }
        val settings = settingsRepository.settings.value
        val primary = settings.primaryLanguage
        val companion = settings.companionLanguage
        val effectivePinned = forcedLanguage ?: when {
            !settings.autoLanguageDetection -> currentPinnedLanguage()
            primary.code == companion.code -> primary
            else -> null
        }
        val shortlist = if (primary.code == companion.code) {
            listOf(primary.code)
        } else {
            listOf(primary.code, companion.code).distinct()
        }
        val session = runCatching {
            mistral.newRealtimeSession(
                pinnedLanguage = effectivePinned,
                shortlist = shortlist,
                listener = listener,
            )
        }.getOrNull()
        handle.session = session
        if (session == null) {
            onRealtimeError(handle, MissingApiKeyException())
        } else {
            runCatching { session.connect() }
                .onFailure { onRealtimeError(handle, it) }
        }
        return handle
    }

    /**
     * Accuracy-first: every pair uses Mistral's file transcription endpoint (54 languages, including
     * Dutch and Japanese) rather than the faster but less accurate realtime stream.
     */
    private fun usesRealtimeStt(@Suppress("UNUSED_PARAMETER") settings: AppSettings): Boolean {
        return false
    }

    private fun effectiveArmedLanguage(): Language? {
        val settings = settingsRepository.settings.value
        return tapForcedLanguage(settings.autoLanguageDetection, settings.companionLanguage, armedLanguage)
    }

    @Synchronized
    private fun prewarmRealtime() {
        val state = _conversation.value
        if (!state.active || state.paused) return
        if (!usesRealtimeStt(settingsRepository.settings.value)) return
        if (!apiKeyStore.hasKey()) return
        if (!networkAvailableFlow.value) return
        if (_connection.value.serviceStatus == ServiceStatus.INVALID_KEY) return
        if (prefetchedHandle != null) return
        prefetchedHandle = createHandle(forcedLanguage = effectiveArmedLanguage())
    }

    @Synchronized
    private fun obtainHandleForSpeech(): RealtimeHandle? {
        if (!usesRealtimeStt(settingsRepository.settings.value)) {
            cancelPrefetchedHandle()
            return null
        }
        val prefetched = prefetchedHandle
        prefetchedHandle = null
        val desiredForced = effectiveArmedLanguage()
        val handle = if (prefetched != null && prefetched.forcedLanguage == desiredForced) {
            prefetched
        } else {
            runCatching { prefetched?.session?.cancel() }
            createHandle(forcedLanguage = desiredForced)
        }
        activeHandle = handle
        return handle
    }

    @Synchronized
    private fun cancelPrefetchedHandle() {
        val handle = prefetchedHandle
        prefetchedHandle = null
        runCatching { handle?.session?.cancel() }
    }

    @Synchronized
    private fun abortActiveRecordingHandle() {
        val handle = activeHandle
        activeHandle = null
        if (handle != null) {
            runCatching { handle.session?.cancel() }
            synchronized(handle) { handle.deferred?.complete(null) }
        }
    }

    @Synchronized
    private fun clearAllRealtimeHandles() {
        val active = activeHandle
        val prefetched = prefetchedHandle
        activeHandle = null
        prefetchedHandle = null
        runCatching { active?.session?.cancel() }
        runCatching { prefetched?.session?.cancel() }
        if (active != null) {
            synchronized(active) { active.deferred?.complete(null) }
        }
    }

    private fun onRealtimeDelta(handle: RealtimeHandle, text: String) {
        val utteranceId = handle.utteranceId ?: return
        if (utteranceId != currentUtteranceId) return
        val snapshot = synchronized(handle.interim) {
            handle.interim.append(text)
            handle.interim.toString()
        }
        if (snapshot.isBlank() || snapshot.none { it.isLetter() }) return
        val currentSettings = settingsRepository.settings.value
        val autoDetect = currentSettings.autoLanguageDetection
        val primary = currentSettings.primaryLanguage
        val companion = currentSettings.companionLanguage
        val detected = LanguageDetector.detect(snapshot)
        val language = handle.forcedLanguage ?: when {
            !autoDetect -> _conversation.value.manualInputLanguage
            detected == Language.JAPANESE -> Language.JAPANESE
            else -> primary
        }
        _conversation.update { s ->
            if (!s.active || s.paused) return@update s
            if (utteranceId != currentUtteranceId) return@update s
            val recording = s.recordingSpeech
            if (language == s.primaryLanguage) {
                s.copy(
                    activeSpeaker = language,
                    interimEnglish = snapshot,
                    interimJapanese = "",
                    statusEnglish = if (recording) ConversationStatus.LISTENING else ConversationStatus.READY,
                    statusJapanese = ConversationStatus.PROCESSING,
                )
            } else {
                s.copy(
                    activeSpeaker = language,
                    interimEnglish = "",
                    interimJapanese = snapshot,
                    statusEnglish = ConversationStatus.PROCESSING,
                    statusJapanese = if (recording) ConversationStatus.LISTENING else ConversationStatus.READY,
                )
            }
        }
    }

    private fun onRealtimeDone(handle: RealtimeHandle, result: TranscriptionResult) {
        synchronized(handle) {
            handle.deferred?.complete(result)
        }
        synchronized(this) {
            if (prefetchedHandle === handle) prefetchedHandle = null
        }
        if (_conversation.value.active && !_conversation.value.paused) {
            viewModelScope.launch { prewarmRealtime() }
        }
    }

    private fun onRealtimeError(handle: RealtimeHandle, error: Throwable) {
        val message = error.message ?: "Realtime connection error"
        val unauthorized = message.contains("HTTP 401") || message.contains("HTTP 403")
        if (unauthorized) {
            _connection.update {
                it.copy(serviceStatus = ServiceStatus.INVALID_KEY, detail = "Mistral API key rejected")
            }
            _conversation.update { it.copy(errorMessage = "Mistral API key was rejected.") }
        }
        val isIdlePrefetch = handle.utteranceId == null
        synchronized(handle) {
            handle.deferred?.complete(null)
        }
        synchronized(this) {
            if (prefetchedHandle === handle) prefetchedHandle = null
        }
        if (!isIdlePrefetch || unauthorized) {
            _diagnostics.update { it.copy(lastError = message) }
        }
        val active = _conversation.value.active && !_conversation.value.paused
        if (active && !unauthorized && _connection.value.serviceStatus != ServiceStatus.INVALID_KEY) {
            viewModelScope.launch {
                delay(700L)
                if (_conversation.value.active && !_conversation.value.paused) {
                    prewarmRealtime()
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Utterance processing pipeline
    // ---------------------------------------------------------------------------------------------

    private suspend fun processUtterance(item: UtteranceItem) {
        if (!_conversation.value.active) return
        val settingsNow = settingsRepository.settings.value
        val speechEndedAt = item.endedAtNanos

        var sttResult: TranscriptionResult? = null
        var sttProvider = "Mistral Voxtral Realtime"
        val deferred = item.deferred
        if (deferred != null) {
            sttResult = withTimeoutOrNull(6500L) { deferred.await() }
        }
        if (sttResult == null && _conversation.value.active) {
            if (!apiKeyStore.hasKey()) {
                handlePipelineFailure(item, MissingApiKeyException())
                return
            }
            try {
                val wav = PcmUtils.pcm16ToWav(item.pcm, MistralConfig.AUDIO_SAMPLE_RATE, 1)
                val langHint = item.forcedLanguage?.code ?: when {
                    !settingsNow.autoLanguageDetection -> currentPinnedLanguage()?.code
                    settingsNow.primaryLanguage.code == settingsNow.companionLanguage.code -> settingsNow.primaryLanguage.code
                    else -> null
                }
                sttResult = withReconnect("Speech recognition") {
                    mistral.transcribeWav(wav, langHint)
                }
                sttProvider = "Mistral Voxtral (file fallback)"
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                handlePipelineFailure(item, e)
                return
            }
        }
        val stt = sttResult ?: return
        val sttMs = ((System.nanoTime() - speechEndedAt) / 1_000_000L).coerceAtLeast(1L)
        val settings = settingsRepository.settings.value
        val manualLanguage = _conversation.value.manualInputLanguage
        val primary = settings.primaryLanguage
        val companion = settings.companionLanguage
        val language = item.forcedLanguage ?: if (settings.autoLanguageDetection) {
            normalizeDetectedLanguage(stt.language, primary, companion)
        } else {
            if (manualLanguage == primary || manualLanguage == companion) manualLanguage else primary
        }
        val sourceText = stt.text.trim()
        if (sourceText.isBlank()) {
            resetStatusesIfLatest(item, ConversationStatus.READY, ConversationStatus.READY)
            return
        }
        val audioSeconds = stt.audioSeconds.takeIf { it > 0.0 } ?: (item.durationMs / 1000.0)
        val realtimeStt = !sttProvider.contains("file fallback")
        recordCost(CostEstimator.sttCost(audioSeconds, realtimeStt), includeInConversation = true)
        _diagnostics.update { d ->
            d.copy(
                sttLatencyMs = sttMs,
                lastSttProvider = sttProvider,
                totalAudioSeconds = d.totalAudioSeconds + audioSeconds,
            )
        }

        _conversation.update { s ->
            if (item.id != currentUtteranceId) return@update s
            if (!s.active) return@update s
            if (language == primary) {
                s.copy(
                    activeSpeaker = language,
                    interimEnglish = sourceText,
                    interimJapanese = "",
                    statusEnglish = ConversationStatus.READY,
                    statusJapanese = ConversationStatus.TRANSLATING,
                    errorMessage = null,
                    reconnecting = false,
                )
            } else {
                s.copy(
                    activeSpeaker = language,
                    interimEnglish = "",
                    interimJapanese = sourceText,
                    statusEnglish = ConversationStatus.TRANSLATING,
                    statusJapanese = ConversationStatus.READY,
                    errorMessage = null,
                    reconnecting = false,
                )
            }
        }

        val target = translationTarget(language, primary, companion)
        val recentTurns = _conversation.value.history.takeLast(4)
        val translationStarted = System.nanoTime()
        val translation = try {
            withReconnect("Translation") {
                mistral.translate(
                    text = sourceText,
                    sourceLanguage = language,
                    settings = settings,
                    recentTurns = recentTurns,
                    manualTargetOverride = target,
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handlePipelineFailure(item, e)
            return
        }
        val translationMs = ((System.nanoTime() - translationStarted) / 1_000_000L).coerceAtLeast(1L)
        recordCost(
            CostEstimator.translationCost(translation.model, translation.promptTokens, translation.completionTokens),
            includeInConversation = true,
        )
        _diagnostics.update { d ->
            d.copy(
                translationLatencyMs = translationMs,
                totalTokens = d.totalTokens + translation.totalTokens,
                totalPromptTokens = d.totalPromptTokens + translation.promptTokens,
                totalCompletionTokens = d.totalCompletionTokens + translation.completionTokens,
                turnCount = d.turnCount + 1,
            )
        }

        val translationReadyMs = ((System.nanoTime() - speechEndedAt) / 1_000_000L).coerceAtLeast(1L)
        val testingBackTranslation = settings.testingBackTranslation && companion == Language.JAPANESE
        val initialBackTranslation = if (testingBackTranslation && language == Language.JAPANESE) translation.text else ""
        val turn = ConversationTurn(
            id = item.id,
            speaker = language,
            original = sourceText,
            translated = translation.text,
            timestampMs = System.currentTimeMillis(),
            targetLanguage = target,
            sttMs = sttMs,
            translationMs = translationMs,
            ttsMs = 0L,
            totalMs = translationReadyMs,
            translationModel = translation.model,
            audioDurationMs = item.durationMs,
            testingBackTranslation = initialBackTranslation,
        )

        val wantAutoPlay = settings.autoSpeakTranslations
        _conversation.update { s ->
            val latest = item.id == currentUtteranceId
            val updated = s.copy(
                latestTurn = turn,
                history = (s.history + turn).takeLast(200),
                reconnecting = false,
                errorMessage = null,
                interimEnglish = if (latest) "" else s.interimEnglish,
                interimJapanese = if (latest) "" else s.interimJapanese,
                activeSpeaker = if (latest) null else s.activeSpeaker,
            )
            if (!latest) return@update updated
            if (target == primary) {
                updated.copy(
                    statusEnglish = if (wantAutoPlay) ConversationStatus.TRANSLATING else ConversationStatus.READY,
                    statusJapanese = ConversationStatus.READY,
                )
            } else {
                updated.copy(
                    statusEnglish = ConversationStatus.READY,
                    statusJapanese = if (wantAutoPlay) ConversationStatus.TRANSLATING else ConversationStatus.READY,
                )
            }
        }

        if (testingBackTranslation && language != Language.JAPANESE) {
            // Testing aid: asynchronously back-translate the Japanese output into the primary
            // language so the Japanese half can show what that Japanese actually means.
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    mistral.translate(
                        text = translation.text,
                        sourceLanguage = Language.JAPANESE,
                        settings = settings.copy(translationMode = TranslationMode.FAST),
                        recentTurns = emptyList(),
                        manualTargetOverride = primary,
                    )
                }.onSuccess { back ->
                    recordCost(
                        CostEstimator.translationCost(back.model, back.promptTokens, back.completionTokens),
                        includeInConversation = false,
                    )
                    updateTurnBackTranslation(turn.id, back.text)
                }
            }
        }

        var shouldPlay = wantAutoPlay &&
            _conversation.value.active &&
            !_conversation.value.paused &&
            armedLanguage == null
        if (shouldPlay) {
            var waited = 0
            while (waited < 3000L &&
                _conversation.value.recordingSpeech &&
                _conversation.value.active &&
                !_conversation.value.paused &&
                armedLanguage == null
            ) {
                delay(100L)
                waited += 100
            }
            val s = _conversation.value
            if (!s.active || s.paused || s.recordingSpeech || armedLanguage != null) {
                shouldPlay = false
            }
        }

        if (shouldPlay) {
            val generationAtStart = playbackGeneration
            var finalTotalMs = translationReadyMs
            val outcome = ttsService.speak(
                text = translation.text,
                language = target,
                settings = settings,
                onBeforePlayback = { suppressCaptureForPlayback() },
                onPlaybackStart = {
                    val totalMs = ((System.nanoTime() - speechEndedAt) / 1_000_000L).coerceAtLeast(1L)
                    finalTotalMs = totalMs
                    updateTurnMetrics(turn.id, totalMs = totalMs)
                    _diagnostics.update { it.copy(totalLatencyMs = totalMs) }
                    if (_conversation.value.active && !_conversation.value.paused) {
                        _conversation.update { st ->
                            if (item.id != currentUtteranceId) return@update st
                            if (target == primary) st.copy(statusEnglish = ConversationStatus.PLAYING)
                            else st.copy(statusJapanese = ConversationStatus.PLAYING)
                        }
                    }
                },
                onAfterPlayback = { resumeCaptureAfterPlayback() },
            )
            val interrupted = playbackGeneration != generationAtStart
            if (outcome.provider.startsWith("Mistral")) {
                recordCost(CostEstimator.ttsCost(translation.text.length), includeInConversation = true)
            }
            _diagnostics.update { d ->
                d.copy(
                    ttsLatencyMs = if (outcome.synthMs > 0L) outcome.synthMs else d.ttsLatencyMs,
                    lastTtsProvider = outcome.provider,
                    totalTtsCharacters = d.totalTtsCharacters + translation.text.length,
                    lastError = if (!outcome.played && outcome.error != null && !interrupted) outcome.error else d.lastError,
                )
            }
            updateTurnMetrics(turn.id, ttsMs = outcome.synthMs, totalMs = finalTotalMs)
            if (!outcome.played && outcome.error != null && !interrupted && _conversation.value.active && !_conversation.value.paused) {
                _conversation.update { it.copy(errorMessage = "Audio playback unavailable: ${outcome.error}") }
            }
            _conversation.update { st ->
                if (!st.active || st.paused) st
                else if (item.id == currentUtteranceId) {
                    if (target == primary) st.copy(statusEnglish = ConversationStatus.READY)
                    else st.copy(statusJapanese = ConversationStatus.READY)
                } else st
            }
        } else {
            updateTurnMetrics(turn.id, totalMs = translationReadyMs)
            if (_conversation.value.active) {
                _diagnostics.update { it.copy(totalLatencyMs = translationReadyMs) }
                _conversation.update { st ->
                    if (item.id != currentUtteranceId) return@update st
                    st.copy(
                        statusEnglish = ConversationStatus.READY,
                        statusJapanese = ConversationStatus.READY,
                    )
                }
            }
        }

        if (_conversation.value.active && !_conversation.value.paused) {
            prewarmRealtime()
            if (!captureSuspendedForPlayback && !audioCapture.isRunning() && networkAvailableFlow.value) {
                startAudioCapture()
            }
        }
    }

    private fun normalizeDetectedLanguage(detected: Language, primary: Language, companion: Language): Language {
        return when (detected) {
            Language.JAPANESE -> if (primary == Language.JAPANESE) primary else companion
            Language.DUTCH -> if (primary == Language.DUTCH) primary else companion
            Language.AUSSIE -> if (companion == Language.AUSSIE) companion else primary
            // Plain Latin speech (including Mistral's script fallback for Dutch) belongs to the primary side.
            // Aussie direction is always reachable by tapping the Aussie bubble.
            Language.ENGLISH -> primary
        }
    }

    private fun resetStatusesIfLatest(item: UtteranceItem, english: ConversationStatus, japanese: ConversationStatus) {
        _conversation.update { s ->
            if (item.id != currentUtteranceId) return@update s
            s.copy(statusEnglish = english, statusJapanese = japanese)
        }
    }

    private fun updateTurnBackTranslation(turnId: Long, text: String) {
        _conversation.update { s ->
            if (!s.active) return@update s
            fun ConversationTurn.withBack(): ConversationTurn =
                if (id == turnId) copy(testingBackTranslation = text) else this
            s.copy(
                latestTurn = s.latestTurn?.withBack(),
                history = s.history.map { it.withBack() },
            )
        }
    }

    private fun updateTurnMetrics(turnId: Long, ttsMs: Long? = null, totalMs: Long? = null) {
        _conversation.update { s ->
            fun ConversationTurn.withMetrics(): ConversationTurn = copy(
                ttsMs = ttsMs ?: this.ttsMs,
                totalMs = totalMs ?: this.totalMs,
            )
            val latest = s.latestTurn?.let { if (it.id == turnId) it.withMetrics() else it }
            val history = s.history.map { if (it.id == turnId) it.withMetrics() else it }
            s.copy(latestTurn = latest, history = history)
        }
    }

    private suspend fun <T> withReconnect(stage: String, block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                val result = block()
                _conversation.update { it.copy(reconnecting = false) }
                return result
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: MissingApiKeyException) {
                throw e
            } catch (e: Exception) {
                val status = (e as? MistralException)?.statusCode
                if (status == 401 || status == 403) {
                    _connection.update {
                        it.copy(serviceStatus = ServiceStatus.INVALID_KEY, detail = "Mistral API key rejected (HTTP $status)")
                    }
                    throw e
                }
                if (!networkAvailableFlow.value) {
                    _conversation.update { it.copy(reconnecting = true) }
                    _diagnostics.update { it.copy(lastError = "$stage: ${e.message ?: "connection lost"}") }
                    networkAvailableFlow.first { it }
                    attempt = 0
                    delay(250L)
                    continue
                }
                val retryable = (e is MistralException && e.retryable) || e is IOException
                if (!retryable || attempt >= 4) throw e
                attempt++
                _conversation.update { it.copy(reconnecting = true) }
                _diagnostics.update { it.copy(lastError = "$stage: ${e.message ?: "request failed"}") }
                delay(300L * attempt)
            }
        }
    }

    private fun handlePipelineFailure(item: UtteranceItem, error: Throwable) {
        val message = friendlyError(error)
        _diagnostics.update { it.copy(lastError = message) }
        if (error is MistralException && (error.statusCode == 401 || error.statusCode == 403)) {
            _connection.update {
                it.copy(serviceStatus = ServiceStatus.INVALID_KEY, detail = "Mistral API key rejected")
            }
        }
        _conversation.update { s ->
            val latest = item.id == currentUtteranceId
            s.copy(
                reconnecting = false,
                errorMessage = message,
                statusEnglish = if (latest) ConversationStatus.READY else s.statusEnglish,
                statusJapanese = if (latest) ConversationStatus.READY else s.statusJapanese,
            )
        }
    }

    private fun friendlyError(error: Throwable): String {
        return when {
            error is MissingApiKeyException -> "Mistral API key not configured."
            error is MistralException && (error.statusCode == 401 || error.statusCode == 403) -> "Mistral API key was rejected."
            error is MistralException && error.statusCode != null -> error.message ?: "Mistral request failed (HTTP ${error.statusCode})."
            error is java.net.UnknownHostException -> "No internet connection."
            error is java.net.SocketTimeoutException -> "Request timed out. Check your connection."
            else -> (error.message ?: "Translation failed. Please try again.").take(180)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Replay, voice tests, microphone test
    // ---------------------------------------------------------------------------------------------

    private suspend fun speakText(text: String, language: Language): PlaybackOutcome {
        val currentSettings = settingsRepository.settings.value
        val outcome = ttsService.speak(
            text = text,
            language = language,
            settings = currentSettings,
            onBeforePlayback = { suppressCaptureForPlayback() },
            onPlaybackStart = {},
            onAfterPlayback = { resumeCaptureAfterPlayback() },
        )
        if (outcome.provider.startsWith("Mistral")) {
            recordCost(CostEstimator.ttsCost(text.length), includeInConversation = false)
        }
        _diagnostics.update { d ->
            d.copy(
                lastTtsProvider = outcome.provider,
                ttsLatencyMs = if (outcome.synthMs > 0L) outcome.synthMs else d.ttsLatencyMs,
                totalTtsCharacters = d.totalTtsCharacters + text.length,
                lastError = if (!outcome.played && outcome.error != null) outcome.error else d.lastError,
            )
        }
        return outcome
    }

    fun replayLastTranslation() {
        val turn = _conversation.value.latestTurn ?: return
        replayTurn(turn, turn.targetLanguage)
    }

    fun replayTurn(turn: ConversationTurn, language: Language) {
        val text = if (language == turn.speaker) turn.original else turn.translated
        if (text.isBlank()) return
        viewModelScope.launch {
            val generation = playbackGeneration
            val outcome = speakText(text, language)
            if (!outcome.played && outcome.error != null &&
                playbackGeneration == generation &&
                _conversation.value.active && !_conversation.value.paused
            ) {
                _conversation.update { it.copy(errorMessage = "Replay unavailable: ${outcome.error}") }
            }
        }
    }

    fun testVoice(language: Language) {
        val sample = when (language) {
            Language.ENGLISH -> "Hello! This is a test of the English voice."
            Language.DUTCH -> "Hallo! Dit is een test van de Nederlandse stem."
            Language.JAPANESE -> "こんにちは。日本語の音声テストです。"
            Language.AUSSIE -> "G'day cunt, this is a bloody ripper test of the Aussie voice."
        }
        viewModelScope.launch {
            _diagnostics.update { it.copy(voiceTestMessage = "Testing ${language.englishName} voice...") }
            val outcome = speakText(sample, language)
            val message = if (outcome.played) {
                val voice = outcome.voiceIdUsed?.let { voiceId ->
                    if (voiceId == com.japapp.net.MistralVoices.SYSTEM_VOICE_ID) {
                        "Device voice"
                    } else {
                        com.japapp.net.MistralVoices.labelFor(voiceId, language)
                    }
                } ?: language.englishName
                val fallbackNote = outcome.error?.takeIf { it.isNotBlank() }?.let { " · fallback because: ${it.take(90)}" }.orEmpty()
                "${language.englishName} voice OK · $voice · ${outcome.provider} · ${outcome.synthMs} ms$fallbackNote"
            } else {
                "${language.englishName} voice failed: ${outcome.error ?: "unknown error"}"
            }
            _diagnostics.update { it.copy(voiceTestMessage = message) }
        }
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    fun testMicrophone() {
        if (_diagnostics.value.micTestActive) return
        if (!hasMicPermission()) {
            _diagnostics.update {
                it.copy(micTestMessage = "Microphone permission not granted. Tap Start Conversation once to grant it.")
            }
            return
        }
        if (_conversation.value.active) {
            if (!audioCapture.isRunning()) {
                _diagnostics.update {
                    it.copy(micTestMessage = "Microphone is paused (audio playback or connection loss). Try again in a moment.")
                }
                return
            }
            viewModelScope.launch {
                _diagnostics.update { it.copy(micTestActive = true, micTestPeak = 0f, micTestMessage = "Listening...") }
                var peak = 0f
                val endAt = System.currentTimeMillis() + 2500L
                while (System.currentTimeMillis() < endAt && _diagnostics.value.micTestActive) {
                    peak = maxOf(peak, _conversation.value.inputLevel)
                    _diagnostics.update { it.copy(micTestPeak = peak) }
                    delay(50L)
                }
                val pct = (peak * 100f).toInt().coerceIn(0, 100)
                val message = if (peak > 0.04f) {
                    "Mic test passed · peak $pct%"
                } else {
                    "No speech detected · peak $pct% — try speaking closer"
                }
                _diagnostics.update { it.copy(micTestActive = false, micTestPeak = peak, micTestMessage = message) }
            }
            return
        }
        val testCapture = AudioCaptureManager(appContext)
        micTestCapture = testCapture
        _diagnostics.update { it.copy(micTestActive = true, micTestPeak = 0f, micTestMessage = "Listening for 2.5 seconds...") }
        var peak = 0f
        testCapture.start(
            scope = viewModelScope,
            settingsProvider = { settingsRepository.settings.value },
            ignoreInitialMs = 100L,
            listener = object : AudioCaptureManager.Listener {
                override fun onLevel(level: Float) {
                    peak = maxOf(peak, level)
                    _diagnostics.update { it.copy(micTestPeak = peak) }
                }

                override fun onSpeechStart(preRoll: ByteArray) = Unit
                override fun onSpeechFrame(pcm: ByteArray) = Unit
                override fun onSpeechEnd(utterancePcm: ByteArray, durationMs: Long) = Unit
                override fun onError(message: String) {
                    _diagnostics.update { it.copy(micTestMessage = "Microphone error: $message") }
                }
            },
        )
        viewModelScope.launch {
            delay(2600L)
            testCapture.stop()
            if (micTestCapture === testCapture) micTestCapture = null
            val pct = (peak * 100f).toInt().coerceIn(0, 100)
            val message = if (peak > 0.04f) {
                "Mic test passed · peak $pct%"
            } else {
                "No sound detected · peak $pct% — check microphone volume or permission"
            }
            _diagnostics.update { it.copy(micTestActive = false, micTestPeak = peak, micTestMessage = message) }
        }
    }

    private fun recordCost(usd: Double, includeInConversation: Boolean) {
        if (!usd.isFinite() || usd <= 0.0) return
        costRepository.addCost(usd)
        _diagnostics.update { it.copy(estimatedCostUsd = it.estimatedCostUsd + usd) }
        if (includeInConversation) {
            _conversation.update { if (it.active) it.copy(conversationCostUsd = it.conversationCostUsd + usd) else it }
        }
    }

    override fun onCleared() {
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        audioCapture.stop()
        micTestCapture?.stop()
        ttsService.release()
        pipelineJob?.cancel()
        timerJob?.cancel()
        armTimeoutJob?.cancel()
        clearAllRealtimeHandles()
        super.onCleared()
    }
}
