package com.japapp.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.japapp.data.AppSettings
import com.japapp.data.JapaneseStyle
import com.japapp.data.ThemeMode
import com.japapp.data.TranslationMode
import com.japapp.model.ApiKeyInfo
import com.japapp.model.ConnectionUiState
import com.japapp.model.DiagnosticsUiState
import com.japapp.model.Language
import com.japapp.model.ServiceStatus
import com.japapp.net.CostEstimator
import com.japapp.net.MistralVoices
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    diagnostics: DiagnosticsUiState,
    connection: ConnectionUiState,
    apiKeyInfo: ApiKeyInfo,
    todayCostUsd: Double,
    lastConversationCostUsd: Double,
    canReplayLast: Boolean,
    onBack: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    onGenerateKeyQr: () -> Bitmap?,
    onRemoveApiKey: () -> Unit,
    onTestMic: () -> Unit,
    onTestVoice: (Language) -> Unit,
    onReplayLast: () -> Unit,
    onRefreshConnection: () -> Unit,
) {
    var showRemoveKeyConfirm by remember { mutableStateOf(false) }
    var keyQrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val primary = settings.primaryLanguage
    val companion = settings.companionLanguage
    val isAussie = companion == Language.AUSSIE
    val isDutch = primary == Language.DUTCH
    val background = MaterialTheme.colorScheme.background
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Settings",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SettingsCard(
                title = "Mistral API key",
                subtitle = "Verified with Mistral, then stored encrypted on this device",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (apiKeyInfo.configured) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (apiKeyInfo.configured) "API key saved" else "No API key saved",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (apiKeyInfo.configured) {
                                apiKeyInfo.maskedKey ?: "••••••"
                            } else {
                                "Add or scan a key to enable transcription, translation and Mistral speech."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onOpenApiKeyDialog,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = if (apiKeyInfo.configured) "Replace / scan" else "Add / scan key",
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                    }
                    if (apiKeyInfo.configured) {
                        OutlinedButton(
                            onClick = { keyQrBitmap = onGenerateKeyQr() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Show QR", fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
                if (apiKeyInfo.configured) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showRemoveKeyConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                    ) {
                        Text("Remove key", fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }

        item {
            SettingsCard(
                title = "Languages",
                subtitle = "Choose who is on each side; switch English for Nederlands to get Dutch ↔ 日本語 directly",
            ) {
                SegmentedRow(
                    title = "Plain side",
                    description = "The upright half. English or Nederlands (Dutch).",
                    options = listOf(
                        "English" to (primary == Language.ENGLISH),
                        "Nederlands" to (primary == Language.DUTCH),
                    ),
                ) { index ->
                    onUpdate {
                        it.copy(primaryLanguage = if (index == 0) Language.ENGLISH else Language.DUTCH)
                    }
                }
                SegmentedRow(
                    title = "Rotated side",
                    description = "The half facing the other person: Japanese, or the Aussie joke mode.",
                    options = listOf(
                        "日本語" to (companion == Language.JAPANESE),
                        "Aussie" to (companion == Language.AUSSIE),
                    ),
                ) { index ->
                    onUpdate {
                        it.copy(companionLanguage = if (index == 0) Language.JAPANESE else Language.AUSSIE)
                    }
                }
            }
        }

        item {
            SettingsCard(
                title = "Speech recognition",
                subtitle = "Continuous microphone capture and voice activity detection",
            ) {
                SliderRow(
                    title = "Mic sensitivity",
                    description = "Higher values respond to quieter speech",
                    value = settings.micSensitivity,
                    range = 0f..1f,
                    steps = 9,
                    valueText = "${(settings.micSensitivity * 100).roundToInt()}%",
                ) { value -> onUpdate { it.copy(micSensitivity = value) } }

                SwitchRow(
                    title = "Noise suppression",
                    description = "Reduce steady background noise while listening",
                    checked = settings.noiseSuppression,
                ) { checked -> onUpdate { it.copy(noiseSuppression = checked) } }

                SwitchRow(
                    title = "Echo cancellation",
                    description = "Reduce the phone speaker from being re-captured",
                    checked = settings.echoCancellation,
                ) { checked -> onUpdate { it.copy(echoCancellation = checked) } }

                SliderRow(
                    title = "Silence detection",
                    description = "How long to wait after speech stops before translating",
                    value = settings.silenceDurationMs.toFloat(),
                    range = 300f..2500f,
                    steps = 21,
                    valueText = String.format(Locale.US, "%.1f s", settings.silenceDurationMs / 1000f),
                ) { value -> onUpdate { it.copy(silenceDurationMs = value.roundToInt()) } }

                SwitchRow(
                    title = "Automatic language detection",
                    description = "Detect the spoken language automatically. Turn off to choose the input language from the conversation screen. Aussie mode treats plain speech as English and uses the Aussie tap bubble for the other way.",
                    checked = settings.autoLanguageDetection,
                ) { checked -> onUpdate { it.copy(autoLanguageDetection = checked) } }
            }
        }

        item {
            SettingsCard(
                title = "Translation",
                subtitle = "Mistral language models for ${primary.nativeName} ↔ ${companion.nativeName} (direct translation, no English pivot)",
            ) {
                SegmentedRow(
                    title = "Translation mode",
                    description = "Fast prioritises response time. Natural uses recent conversation context and fuller phrasing.",
                    options = listOf(
                        "Fast" to (settings.translationMode == TranslationMode.FAST),
                        "Natural" to (settings.translationMode == TranslationMode.NATURAL),
                    ),
                ) { index ->
                    onUpdate {
                        it.copy(translationMode = if (index == 0) TranslationMode.FAST else TranslationMode.NATURAL)
                    }
                }

                if (!isAussie) {
                    SegmentedRow(
                        title = "Japanese style",
                        description = "Voice and tone used when translating into Japanese",
                        options = listOf(
                            "Polite" to (settings.japaneseStyle == JapaneseStyle.POLITE),
                            "Casual" to (settings.japaneseStyle == JapaneseStyle.CASUAL),
                        ),
                    ) { index ->
                        onUpdate {
                            it.copy(japaneseStyle = if (index == 0) JapaneseStyle.POLITE else JapaneseStyle.CASUAL)
                        }
                    }
                } else {
                    Text(
                        text = "Aussie mode translates into colourful broad Australian English (including swearing) for a laugh — no extra style setting needed.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }

                SwitchRow(
                    title = "Auto-speak translations",
                    description = "Play the translated phrase automatically after translating",
                    checked = settings.autoSpeakTranslations,
                ) { checked -> onUpdate { it.copy(autoSpeakTranslations = checked) } }

                SwitchRow(
                    title = "Display original transcription",
                    description = "Show what was said on the speaker's half",
                    checked = settings.showOriginalTranscription,
                ) { checked -> onUpdate { it.copy(showOriginalTranscription = checked) } }

                SwitchRow(
                    title = "Display translated text",
                    description = "Show the translation on the listener's half",
                    checked = settings.showTranslatedText,
                ) { checked -> onUpdate { it.copy(showTranslatedText = checked) } }

                if (!isAussie) {
                    SwitchRow(
                        title = "Testing: back-translation on 日本語 side",
                        description = "For checking translation quality: also shows on the Japanese half what its Japanese text means back in ${primary.nativeName}. Adds one extra Fast Mistral request per ${primary.nativeName} line.",
                        checked = settings.testingBackTranslation,
                    ) { checked -> onUpdate { it.copy(testingBackTranslation = checked) } }
                }
            }
        }

        item {
            SettingsCard(
                title = "Audio",
                subtitle = "Mistral Voxtral TTS voices with device TTS fallback",
            ) {
                DropdownRow(
                    title = if (isDutch) "Nederlands voice" else "English voice",
                    description = if (isDutch) {
                        if (settings.dutchCustomVoiceId.isNotBlank()) "Lotte / device voice (custom voice ID overrides this)"
                        else "Voice used for spoken Dutch — Lotte is the working Mistral Dutch preset"
                    } else {
                        "Voice used for spoken English"
                    },
                    selectedLabel = MistralVoices.labelFor(settings.voiceIdFor(primary), primary),
                    options = MistralVoices.optionsFor(primary).map { voice ->
                        voice.label to {
                            onUpdate {
                                if (isDutch) it.copy(dutchVoiceId = voice.id) else it.copy(englishVoiceId = voice.id)
                            }
                        }
                    },
                )
                if (isDutch) {
                    OutlinedTextField(
                        value = settings.dutchCustomVoiceId,
                        onValueChange = { value ->
                            if (value.length <= 120) {
                                onUpdate { it.copy(dutchCustomVoiceId = value) }
                            }
                        },
                        label = { Text("Custom Dutch voice ID (optional)") },
                        placeholder = { Text("Cloned male Dutch voice ID") },
                        supportingText = {
                            Text(
                                "Mistral's Willem/Wouter male presets are no longer accepted (they fall back to Lotte). Paste a cloned Dutch voice ID from Mistral here to use a male voice; it overrides the dropdown above.",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (isAussie) {
                    DropdownRow(
                        title = "Aussie voice",
                        description = "Voice used for spoken Aussie translations (English preset or device voice)",
                        selectedLabel = MistralVoices.labelFor(settings.aussieVoiceId, Language.AUSSIE),
                        options = MistralVoices.englishVoices.map { voice ->
                            voice.label to { onUpdate { it.copy(aussieVoiceId = voice.id) } }
                        },
                    )
                } else {
                    DropdownRow(
                        title = "Japanese voice",
                        description = "Voice used for spoken Japanese",
                        selectedLabel = MistralVoices.labelFor(settings.japaneseVoiceId, Language.JAPANESE),
                        options = MistralVoices.japaneseVoices.map { voice ->
                            voice.label to { onUpdate { it.copy(japaneseVoiceId = voice.id) } }
                        },
                    )
                }
                SliderRow(
                    title = if (isDutch) "Nederlands speed" else "English speed",
                    value = settings.speedFor(primary),
                    range = 0.6f..1.8f,
                    steps = 11,
                    valueText = String.format(Locale.US, "%.1f×", settings.speedFor(primary)),
                ) { value ->
                    onUpdate {
                        if (isDutch) it.copy(dutchSpeed = value) else it.copy(englishSpeed = value)
                    }
                }
                if (isAussie) {
                    SliderRow(
                        title = "Aussie speed",
                        value = settings.aussieSpeed,
                        range = 0.6f..1.8f,
                        steps = 11,
                        valueText = String.format(Locale.US, "%.1f×", settings.aussieSpeed),
                    ) { value -> onUpdate { it.copy(aussieSpeed = value) } }
                } else {
                    SliderRow(
                        title = "Japanese speed",
                        value = settings.japaneseSpeed,
                        range = 0.6f..1.8f,
                        steps = 11,
                        valueText = String.format(Locale.US, "%.1f×", settings.japaneseSpeed),
                    ) { value -> onUpdate { it.copy(japaneseSpeed = value) } }
                }
                SliderRow(
                    title = "Playback volume",
                    value = settings.playbackVolume,
                    range = 0f..1f,
                    steps = 9,
                    valueText = "${(settings.playbackVolume * 100).roundToInt()}%",
                ) { value -> onUpdate { it.copy(playbackVolume = value) } }

                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onReplayLast,
                    enabled = canReplayLast,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Replay last translation")
                }
            }
        }

        item {
            SettingsCard(title = "Display") {
                SliderRow(
                    title = "Text size",
                    value = settings.textScale,
                    range = 0.8f..1.6f,
                    steps = 15,
                    valueText = "${(settings.textScale * 100).roundToInt()}%",
                ) { value -> onUpdate { it.copy(textScale = value) } }

                SegmentedRow(
                    title = "Theme",
                    description = "App-wide dark or light appearance",
                    options = listOf(
                        "Dark" to (settings.themeMode == ThemeMode.DARK),
                        "Light" to (settings.themeMode == ThemeMode.LIGHT),
                    ),
                ) { index ->
                    onUpdate { it.copy(themeMode = if (index == 0) ThemeMode.DARK else ThemeMode.LIGHT) }
                }

                SliderRow(
                    title = "Screen brightness",
                    description = "Applied while JapApp is open",
                    value = settings.screenBrightness,
                    range = 0.1f..1f,
                    steps = 17,
                    valueText = "${(settings.screenBrightness * 100).roundToInt()}%",
                ) { value -> onUpdate { it.copy(screenBrightness = value) } }

                SwitchRow(
                    title = "Keep screen awake",
                    description = "Prevent the display sleeping during conversations",
                    checked = settings.keepScreenAwake,
                ) { checked -> onUpdate { it.copy(keepScreenAwake = checked) } }

                SwitchRow(
                    title = "Swap screen sides",
                    description = "Swap which half is upright and which is rotated",
                    checked = settings.swapLanguages,
                ) { checked -> onUpdate { it.copy(swapLanguages = checked) } }

                SwitchRow(
                    title = "Show conversation history",
                    description = "Allow opening session history from the conversation controls",
                    checked = settings.showHistory,
                ) { checked -> onUpdate { it.copy(showHistory = checked) } }
            }
        }

        item {
            SettingsCard(
                title = "Connection & diagnostics",
                subtitle = "Live connection, latency, usage and audio tests",
            ) {
                DiagnosticRow("Internet", if (connection.networkAvailable) "Online" else "Offline")
                DiagnosticRow("Translation service", serviceStatusLabel(connection.serviceStatus))
                DiagnosticRow("API round-trip", connection.roundTripMs?.let { "$it ms" } ?: "—")
                DiagnosticRow("Last checked", formatTime(connection.lastCheckedAt))
                if (connection.detail.isNotBlank()) {
                    DiagnosticRow("Detail", connection.detail)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onRefreshConnection, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Refresh connection status")
                }
            }
        }

        item {
            SettingsCard(title = "Performance (latest turn)") {
                DiagnosticRow("Speech recognition latency", formatMs(diagnostics.sttLatencyMs))
                DiagnosticRow("Translation latency", formatMs(diagnostics.translationLatencyMs))
                DiagnosticRow("Audio generation latency", formatMs(diagnostics.ttsLatencyMs))
                DiagnosticRow("Total end-to-end latency", formatMs(diagnostics.totalLatencyMs))
                DiagnosticRow("Session duration", formatDuration(diagnostics.sessionDurationMs))
            }
        }

        item {
            SettingsCard(
                title = "Usage & Mistral cost",
                subtitle = "Calculated from actual Mistral usage at current list prices",
            ) {
                DiagnosticRow("This conversation cost", CostEstimator.formatUsd(diagnostics.estimatedCostUsd))
                DiagnosticRow("Last conversation cost", CostEstimator.formatUsd(lastConversationCostUsd))
                DiagnosticRow("Today's total cost", CostEstimator.formatUsd(todayCostUsd))
                DiagnosticRow("Conversation turns", diagnostics.turnCount.toString())
                DiagnosticRow("Audio processed", String.format(Locale.US, "%.1f s", diagnostics.totalAudioSeconds))
                DiagnosticRow("TTS characters", formatTokens(diagnostics.totalTtsCharacters))
                DiagnosticRow(
                    "Tokens",
                    "${formatTokens(diagnostics.totalPromptTokens)} / ${formatTokens(diagnostics.totalCompletionTokens)} / ${formatTokens(diagnostics.totalTokens)}"
                )
                DiagnosticRow("Speech recognition provider", diagnostics.lastSttProvider)
                DiagnosticRow("Speech generation provider", diagnostics.lastTtsProvider)
                DiagnosticRow("Last error", diagnostics.lastError ?: "None", isError = diagnostics.lastError != null)
            }
        }

        item {
            SettingsCard(
                title = "Tests",
                subtitle = "Verify microphone and voice playback before a conversation",
            ) {
                Button(
                    onClick = onTestMic,
                    enabled = !diagnostics.micTestActive,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (diagnostics.micTestActive) "Listening..." else "Test microphone")
                }
                Spacer(Modifier.height(8.dp))
                MicLevelBar(level = diagnostics.micTestPeak, active = diagnostics.micTestActive)
                if (diagnostics.micTestMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = diagnostics.micTestMessage,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onTestVoice(primary) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isDutch) "Test Nederlands" else "Test English", fontSize = 13.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onTestVoice(if (isAussie) Language.AUSSIE else Language.JAPANESE) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAussie) "Test Aussie" else "Test 日本語", fontSize = 13.sp, maxLines = 1)
                    }
                }
                if (diagnostics.voiceTestMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = diagnostics.voiceTestMessage,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                }
            }
        }
    }

    if (showRemoveKeyConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveKeyConfirm = false },
            title = { Text("Remove Mistral API key?") },
            text = {
                Text("Transcription, translation and Mistral speech will stop working until you add a key again. The device TTS fallback remains available.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveKeyConfirm = false
                        onRemoveApiKey()
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveKeyConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    val qrBitmap = keyQrBitmap
    if (qrBitmap != null) {
        AlertDialog(
            onDismissRequest = { keyQrBitmap = null },
            title = { Text("Mistral API key QR") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR code containing the saved Mistral API key",
                        modifier = Modifier.size(250.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Saved key: ${apiKeyInfo.maskedKey ?: "••••••"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Warning: anyone who scans this QR gets your full Mistral API key. Only show it to your own phones and never post or screenshot it publicly.",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { keyQrBitmap = null }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = title.uppercase(Locale.US),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: String,
    description: String? = null,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
        )
    }
}

@Composable
private fun SegmentedRow(
    title: String,
    description: String? = null,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { index, (label, selected) ->
                val shape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onSelect(index) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun DropdownRow(
    title: String,
    description: String,
    selectedLabel: String,
    options: List<Pair<String, () -> Unit>>,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = description,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = "Choose $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            expanded = false
                            action()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    isError: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.1f),
        )
    }
}

@Composable
private fun MicLevelBar(level: Float, active: Boolean) {
    val background = MaterialTheme.colorScheme.surfaceVariant
    val fillColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(level.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(fillColor)
        )
    }
}

private fun serviceStatusLabel(status: ServiceStatus): String = when (status) {
    ServiceStatus.CHECKING -> "Checking..."
    ServiceStatus.CONNECTED -> "Connected"
    ServiceStatus.INVALID_KEY -> "API key rejected"
    ServiceStatus.NOT_CONFIGURED -> "API key not configured"
    ServiceStatus.OFFLINE -> "Offline"
    ServiceStatus.UNAVAILABLE -> "Unavailable"
}

private fun formatMs(value: Long?): String = if (value != null) "$value ms" else "—"

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}

private fun formatTokens(value: Long): String = String.format(Locale.US, "%,d", value)

private fun formatTime(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return try {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(epochMs))
    } catch (e: Exception) {
        "—"
    }
}
