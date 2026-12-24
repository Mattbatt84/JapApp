package com.japapp.ui

import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import com.japapp.data.AppSettings
import com.japapp.data.ThemeMode
import com.japapp.model.ConnectionUiState
import com.japapp.model.ConversationStatus
import com.japapp.model.ConversationTurn
import com.japapp.model.ConversationUiState
import com.japapp.model.Language
import com.japapp.model.label
import com.japapp.model.standbyLabel
import com.japapp.net.CostEstimator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConversationScreen(
    state: ConversationUiState,
    settings: AppSettings,
    connection: ConnectionUiState,
    todayCostUsd: Double,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    onSetHistoryVisible: (Boolean) -> Unit,
    onReplayTurn: (ConversationTurn, Language) -> Unit,
    onTapToSpeak: (Language) -> Unit,
    onClearHistory: () -> Unit,
    onToggleSwap: () -> Unit,
    onToggleManualLanguage: () -> Unit,
    onDismissError: () -> Unit,
) {
    val density = LocalDensity.current
    val statusBarInset = with(density) { WindowInsets.statusBars.getBottom(this).toDp() }
    val navBarInset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }

    val primary = settings.primaryLanguage
    val companion = settings.companionLanguage
    val topLanguage = if (settings.swapLanguages) primary else companion
    val bottomLanguage = if (settings.swapLanguages) companion else primary
    val topPalette = halfPalette(topLanguage, settings.themeMode)
    val bottomPalette = halfPalette(bottomLanguage, settings.themeMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        topPalette.background[0],
                        topPalette.background[1],
                        bottomPalette.background[0],
                        bottomPalette.background[1],
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HalfPane(
                language = topLanguage,
                rotated = true,
                state = state,
                settings = settings,
                connection = connection,
                topExtra = 38.dp,
                bottomExtra = statusBarInset + 10.dp,
                onReplayTurn = onReplayTurn,
                onTapToSpeak = onTapToSpeak,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            HalfPane(
                language = bottomLanguage,
                rotated = false,
                state = state,
                settings = settings,
                connection = connection,
                topExtra = 38.dp,
                bottomExtra = navBarInset + 10.dp,
                onReplayTurn = onReplayTurn,
                onTapToSpeak = onTapToSpeak,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }

        CenterControls(
            modifier = Modifier.align(Alignment.Center),
            state = state,
            settings = settings,
            onPause = onPause,
            onResume = onResume,
            onEnd = onEnd,
            onSetHistoryVisible = onSetHistoryVisible,
            onToggleSwap = onToggleSwap,
            onToggleManualLanguage = onToggleManualLanguage,
        )

        state.errorMessage?.let { message ->
            ErrorBanner(
                message = message,
                onDismiss = onDismissError,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
            )
        }

        if (state.historyVisible && settings.showHistory) {
            HistoryDialog(
                history = state.history,
                conversationCostUsd = state.conversationCostUsd,
                todayCostUsd = todayCostUsd,
                onDismiss = { onSetHistoryVisible(false) },
                onReplayTurn = onReplayTurn,
                onClear = onClearHistory,
            )
        }
    }
}

private fun effectiveStatus(
    language: Language,
    state: ConversationUiState,
    connection: ConnectionUiState,
): ConversationStatus {
    if (!state.active) return ConversationStatus.READY
    if (state.paused) return ConversationStatus.PAUSED
    if (state.reconnecting || !connection.networkAvailable) return ConversationStatus.RECONNECTING
    if (state.armedSpeaker != null) {
        return if (state.armedSpeaker == language) ConversationStatus.LISTENING else ConversationStatus.STANDBY
    }
    val base = state.statusFor(language)
    if (state.recordingSpeech) {
        val speaker = state.activeSpeaker
        return when {
            speaker == language -> ConversationStatus.LISTENING
            speaker != null -> ConversationStatus.STANDBY
            base == ConversationStatus.PLAYING -> base
            base == ConversationStatus.TRANSLATING -> base
            else -> ConversationStatus.LISTENING
        }
    }
    return base
}

@Composable
private fun HalfPane(
    language: Language,
    rotated: Boolean,
    state: ConversationUiState,
    settings: AppSettings,
    connection: ConnectionUiState,
    topExtra: Dp,
    bottomExtra: Dp,
    onReplayTurn: (ConversationTurn, Language) -> Unit,
    onTapToSpeak: (Language) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = halfPalette(language, settings.themeMode)
    val status = effectiveStatus(language, state, connection)
    val otherLanguage = if (language == state.primaryLanguage) state.companionLanguage else state.primaryLanguage
    val statusText = if (status == ConversationStatus.STANDBY) standbyLabel(language, otherLanguage) else status.label(language)
    val interim = if (language == state.primaryLanguage) state.interimEnglish else state.interimJapanese
    val isInterimSide = state.activeSpeaker == language && interim.isNotBlank()
    val turn = state.latestTurn
    val displayText = when {
        isInterimSide && settings.showOriginalTranscription -> interim
        isInterimSide -> ""
        turn != null && turn.speaker == language -> if (settings.showOriginalTranscription) turn.original else ""
        turn != null && turn.speaker != language -> if (settings.showTranslatedText) turn.translated else ""
        else -> ""
    }
    val canReplay = turn != null && !isInterimSide && displayText.isNotBlank()
    val baseTextSize = if (language == Language.JAPANESE) 26f else 24f
    val textSize = (baseTextSize * settings.textScale).coerceIn(16f, 46f)
    val lineHeight = textSize * 1.36f
    val nativeName = language.nativeName

    Box(
        modifier = modifier
            .then(if (rotated) Modifier.graphicsLayer(rotationZ = 180f) else Modifier)
            .background(Brush.verticalGradient(palette.background))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = topExtra, bottom = bottomExtra),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val isArmed = state.armedSpeaker == language
            val isListeningNow = status == ConversationStatus.LISTENING
            val bubbleActive = isArmed || isListeningNow
            val bubbleLabel = when (language) {
                Language.JAPANESE -> if (bubbleActive) "聞き取り中…" else "タップして話す"
                Language.AUSSIE -> if (bubbleActive) "Listenin', mate…" else "Tap to yarn"
                Language.DUTCH -> if (bubbleActive) "Luisteren…" else "Tik om te praten"
                Language.ENGLISH -> if (bubbleActive) "Listening..." else "Tap to speak"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageFlag(
                        language = language,
                        modifier = Modifier
                            .width(40.dp)
                            .height(27.dp),
                    )
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = nativeName,
                        color = palette.text,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.3.sp,
                    )
                }
                val activeFg = palette.background[1]
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (bubbleActive) palette.accent else palette.card)
                        .border(
                            width = 1.5.dp,
                            color = if (bubbleActive) palette.accent else palette.text.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(50),
                        )
                        .clickable(role = Role.Button) { onTapToSpeak(language) }
                        .semantics {
                            contentDescription = when (language) {
                                Language.JAPANESE -> "日本語で話す"
                                Language.AUSSIE -> "Speak Aussie"
                                Language.DUTCH -> "Spreek Nederlands"
                                Language.ENGLISH -> "Speak English"
                            }
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = if (bubbleActive) activeFg else palette.text,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = bubbleLabel,
                        color = if (bubbleActive) activeFg else palette.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (displayText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.card)
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (status) {
                        ConversationStatus.PROCESSING, ConversationStatus.TRANSLATING -> {
                            ThinkingDots(
                                color = palette.accent,
                                modifier = Modifier.height(18.dp),
                                dotSize = 10.dp,
                                spacing = 6.dp,
                            )
                            Spacer(Modifier.width(9.dp))
                        }
                        else -> {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .background(
                                        when (status) {
                                            ConversationStatus.RECONNECTING -> Color(0xFFFFB86B)
                                            ConversationStatus.PAUSED, ConversationStatus.STANDBY -> palette.textSecondary
                                            else -> palette.accent
                                        },
                                        CircleShape,
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    Text(
                        text = statusText,
                        color = palette.text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                    )
                }
            }
            Spacer(Modifier.height(if (displayText.isBlank()) 6.dp else 8.dp))

            if (displayText.isBlank()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (status) {
                        ConversationStatus.READY -> Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { onTapToSpeak(language) },
                            contentAlignment = Alignment.Center,
                        ) {
                            ReadyMicPulse(
                                tint = palette.accent,
                                container = palette.card,
                                size = 100.dp,
                            )
                        }
                        ConversationStatus.LISTENING -> Waveform(
                            level = state.inputLevel,
                            color = palette.text,
                            modifier = Modifier
                                .width(200.dp)
                                .height(78.dp),
                        )
                        ConversationStatus.STANDBY -> StandbyIndicator(
                            tint = palette.textSecondary,
                            container = palette.card,
                            size = 68.dp,
                            iconSize = 30.dp,
                        )
                        ConversationStatus.PROCESSING, ConversationStatus.TRANSLATING -> ThinkingDots(
                            color = palette.accent,
                            modifier = Modifier.height(34.dp),
                            dotSize = 15.dp,
                            spacing = 10.dp,
                        )
                        ConversationStatus.PLAYING -> Waveform(
                            level = 0.55f,
                            color = palette.text,
                            modifier = Modifier
                                .width(180.dp)
                                .height(68.dp),
                        )
                        ConversationStatus.PAUSED -> LargeStatusIcon(
                            icon = Icons.Default.Pause,
                            tint = palette.accent,
                            container = palette.card,
                        )
                        ConversationStatus.RECONNECTING -> CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 3.5.dp,
                            modifier = Modifier.size(46.dp),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = statusText,
                        color = palette.text,
                        fontSize = (27f * settings.textScale.coerceIn(0.85f, 1.3f)).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .height(54.dp)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (status) {
                            ConversationStatus.LISTENING -> Waveform(
                                level = state.inputLevel,
                                color = palette.text,
                                modifier = Modifier
                                    .width(175.dp)
                                    .height(48.dp),
                            )
                            ConversationStatus.STANDBY -> StandbyIndicator(
                                tint = palette.textSecondary,
                                container = palette.card,
                                size = 38.dp,
                                iconSize = 18.dp,
                            )
                            ConversationStatus.PROCESSING, ConversationStatus.TRANSLATING -> ThinkingDots(
                                color = palette.accent,
                                modifier = Modifier.height(22.dp),
                                dotSize = 12.dp,
                                spacing = 8.dp,
                            )
                            ConversationStatus.PLAYING -> Waveform(
                                level = 0.55f,
                                color = palette.text,
                                modifier = Modifier
                                    .width(150.dp)
                                    .height(44.dp),
                            )
                            ConversationStatus.RECONNECTING -> CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp),
                            )
                            ConversationStatus.PAUSED -> Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = null,
                                tint = palette.text,
                                modifier = Modifier.size(28.dp),
                            )
                            ConversationStatus.READY -> Unit
                        }
                    }
                    GlassCard(
                        background = palette.card,
                        border = palette.cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 4.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = displayText,
                                    color = palette.text,
                                    fontSize = textSize.sp,
                                    lineHeight = lineHeight.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            val testingBack = turn?.testingBackTranslation?.takeIf { it.isNotBlank() }
                            if (language == Language.JAPANESE && settings.testingBackTranslation && !isInterimSide && testingBack != null) {
                                HorizontalDivider(
                                    color = palette.textSecondary.copy(alpha = 0.35f),
                                    thickness = 1.dp,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (state.primaryLanguage == Language.DUTCH) "Test · Nederlands" else "Test · English",
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.3.sp,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = testingBack,
                                    color = palette.textSecondary,
                                    fontSize = (textSize * 0.72f).coerceIn(13f, 22f).sp,
                                    lineHeight = (textSize * 0.96f).coerceIn(18f, 30f).sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (canReplay) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    IconButton(
                                        onClick = { turn?.let { onReplayTurn(it, language) } },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Replay,
                                            contentDescription = if (language == Language.JAPANESE) "音声を再生" else "Replay audio",
                                            tint = palette.text.copy(alpha = 0.85f),
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StandbyIndicator(
    tint: Color,
    container: Color,
    size: Dp,
    iconSize: Dp,
) {
    val transition = rememberInfiniteTransition(label = "standby")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "standbyAlpha",
    )
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, tint.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.MicOff,
            contentDescription = null,
            tint = tint.copy(alpha = alpha),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun LargeStatusIcon(
    icon: ImageVector,
    tint: Color,
    container: Color,
) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(CircleShape)
            .background(container)
            .border(1.5.dp, tint.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(38.dp),
        )
    }
}

@Composable
private fun CenterControls(
    modifier: Modifier,
    state: ConversationUiState,
    settings: AppSettings,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    onSetHistoryVisible: (Boolean) -> Unit,
    onToggleSwap: () -> Unit,
    onToggleManualLanguage: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xF00A1628))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ControlIcon(
            icon = if (state.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
            description = if (state.paused) "Resume conversation" else "Pause conversation",
            onClick = if (state.paused) onResume else onPause,
        )
        ControlIcon(
            icon = Icons.Default.History,
            description = "Conversation history",
            enabled = settings.showHistory,
            onClick = { onSetHistoryVisible(true) },
        )
        ControlIcon(
            icon = Icons.Default.SwapVert,
            description = "Swap screen positions",
            onClick = onToggleSwap,
        )
        if (!settings.autoLanguageDetection) {
            val label = when (state.manualInputLanguage) {
                Language.ENGLISH -> "EN"
                Language.DUTCH -> "NL"
                Language.JAPANESE -> "日"
                Language.AUSSIE -> "AU"
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleManualLanguage)
                    .semantics { contentDescription = "Switch manual input language" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = Color(0xFFDCEBFF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        ControlIcon(
            icon = Icons.Default.Close,
            description = "End conversation",
            tint = Color(0xFFFFA3A3),
            onClick = onEnd,
        )
    }
}

@Composable
private fun ControlIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Color.White,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xEE4A1212))
            .border(1.dp, Color(0x80FF8A8A), RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            color = Color(0xFFFFE4E4),
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(vertical = 4.dp),
        )
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss error",
                tint = Color(0xFFFFCACA),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun HistoryDialog(
    history: List<ConversationTurn>,
    conversationCostUsd: Double,
    todayCostUsd: Double,
    onDismiss: () -> Unit,
    onReplayTurn: (ConversationTurn, Language) -> Unit,
    onClear: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close history",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = "会話履歴 · History",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onClear) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "This conversation",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = CostEstimator.formatUsd(conversationCostUsd),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Today (all usage)",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = CostEstimator.formatUsd(todayCostUsd),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (history.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No conversation yet.\nStart speaking — both languages are detected automatically.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        )
                    }
                } else {
                    val listState = rememberLazyListState()
                    LaunchedEffect(history.size) {
                        listState.animateScrollToItem((history.size - 1).coerceAtLeast(0))
                    }
                    val copyAction = clipboardForCopy()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(history, key = { it.id }) { turn ->
                            HistoryItem(
                                turn = turn,
                                onReplay = { onReplayTurn(turn, turn.targetLanguage) },
                                onCopy = { copyAction(turn.translated) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun clipboardForCopy(): (String) -> Unit {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    return remember(clipboard, context) {
        { text: String ->
            clipboard.setText(AnnotatedString(text))
            Toast.makeText(context, "Copied translation", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun HistoryItem(
    turn: ConversationTurn,
    onReplay: () -> Unit,
    onCopy: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LanguageFlag(
                    language = turn.speaker,
                    modifier = Modifier
                        .width(26.dp)
                        .height(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = turn.speaker.nativeName,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "→ ${turn.targetLanguage.nativeName}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatHistoryTime(turn.timestampMs),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = turn.original,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = turn.translated,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 22.sp,
            )
            if (turn.totalMs > 0L) {
                Spacer(Modifier.height(4.dp))
                val model = turn.translationModel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                Text(
                    text = "${turn.totalMs} ms end-to-end$model",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onReplay) {
                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replay")
                }
                TextButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
            }
        }
    }
}

private fun formatHistoryTime(epochMs: Long): String {
    return try {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(epochMs))
    } catch (e: Exception) {
        ""
    }
}
