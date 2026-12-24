package com.japapp.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.japapp.JapAppViewModel

private enum class Screen { HOME, CONVERSATION, SETTINGS }

private enum class PendingMicAction { START, TEST_MIC }

@Composable
fun JapAppRoot(viewModel: JapAppViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val todayCostUsd by viewModel.todayCostUsd.collectAsStateWithLifecycle()
    val lastConversationCostUsd by viewModel.lastConversationCostUsd.collectAsStateWithLifecycle()
    val apiKeyInfo by viewModel.apiKeyInfo.collectAsStateWithLifecycle()
    val keyValidation by viewModel.keyValidation.collectAsStateWithLifecycle()

    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showApiKeyDialog by rememberSaveable { mutableStateOf(false) }
    var pendingMicAction by remember { mutableStateOf(PendingMicAction.START) }
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            when (pendingMicAction) {
                PendingMicAction.START -> {
                    viewModel.startConversation()
                    screen = Screen.CONVERSATION
                }
                PendingMicAction.TEST_MIC -> viewModel.testMicrophone()
            }
        } else {
            Toast.makeText(
                context,
                "Microphone permission is required for live translation.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun beginConversation() {
        if (!viewModel.hasApiKey()) {
            viewModel.resetKeyValidation()
            showApiKeyDialog = true
            return
        }
        if (viewModel.hasMicPermission()) {
            viewModel.startConversation()
            screen = Screen.CONVERSATION
        } else {
            pendingMicAction = PendingMicAction.START
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun testMicrophoneWithPermission() {
        if (viewModel.hasMicPermission()) {
            viewModel.testMicrophone()
        } else {
            pendingMicAction = PendingMicAction.TEST_MIC
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }

    DisposableEffect(settings.screenBrightness, activity) {
        val window = activity?.window
        val attributes = window?.attributes
        val previousBrightness = attributes?.screenBrightness
        if (window != null && attributes != null) {
            attributes.screenBrightness = settings.screenBrightness.coerceIn(0.05f, 1f)
            window.attributes = attributes
        }
        onDispose {
            if (window != null && attributes != null && previousBrightness != null) {
                attributes.screenBrightness = previousBrightness
                window.attributes = attributes
            }
        }
    }

    DisposableEffect(settings.keepScreenAwake, screen, view) {
        val previousKeepOn = view.keepScreenOn
        view.keepScreenOn = settings.keepScreenAwake && screen == Screen.CONVERSATION
        onDispose { view.keepScreenOn = previousKeepOn }
    }

    BackHandler(enabled = screen == Screen.CONVERSATION) {
        if (conversation.historyVisible) {
            viewModel.setHistoryVisible(false)
        } else {
            viewModel.endConversation()
            screen = Screen.HOME
        }
    }
    BackHandler(enabled = screen == Screen.SETTINGS) {
        screen = Screen.HOME
    }

    JapAppTheme(settings.themeMode) {
        when (screen) {
            Screen.HOME -> HomeScreen(
                connection = connection,
                primaryLanguage = settings.primaryLanguage,
                companionLanguage = settings.companionLanguage,
                todayCostUsd = todayCostUsd,
                lastConversationCostUsd = lastConversationCostUsd,
                onSelectPrimary = { language ->
                    viewModel.updateSettings { it.copy(primaryLanguage = language) }
                },
                onSelectCompanion = { language ->
                    viewModel.updateSettings { it.copy(companionLanguage = language) }
                },
                onStartConversation = { beginConversation() },
                onOpenSettings = { screen = Screen.SETTINGS },
                onOpenAbout = { showAbout = true },
                onRefreshConnection = { viewModel.checkServiceConnection() },
            )

            Screen.CONVERSATION -> ConversationScreen(
                state = conversation,
                settings = settings,
                connection = connection,
                todayCostUsd = todayCostUsd,
                onPause = viewModel::pauseConversation,
                onResume = viewModel::resumeConversation,
                onEnd = {
                    viewModel.endConversation()
                    screen = Screen.HOME
                },
                onSetHistoryVisible = viewModel::setHistoryVisible,
                onReplayTurn = viewModel::replayTurn,
                onTapToSpeak = viewModel::armSpeaker,
                onClearHistory = viewModel::clearHistory,
                onToggleSwap = viewModel::toggleSwapLanguages,
                onToggleManualLanguage = viewModel::toggleManualInputLanguage,
                onDismissError = viewModel::dismissError,
            )

            Screen.SETTINGS -> SettingsScreen(
                settings = settings,
                diagnostics = diagnostics,
                connection = connection,
                apiKeyInfo = apiKeyInfo,
                todayCostUsd = todayCostUsd,
                lastConversationCostUsd = lastConversationCostUsd,
                canReplayLast = conversation.latestTurn != null,
                onBack = { screen = Screen.HOME },
                onUpdate = viewModel::updateSettings,
                onOpenApiKeyDialog = {
                    viewModel.resetKeyValidation()
                    showApiKeyDialog = true
                },
                onGenerateKeyQr = { viewModel.generateApiKeyQrBitmap() },
                onRemoveApiKey = viewModel::removeApiKey,
                onTestMic = { testMicrophoneWithPermission() },
                onTestVoice = viewModel::testVoice,
                onReplayLast = viewModel::replayLastTranslation,
                onRefreshConnection = viewModel::checkServiceConnection,
            )
        }

        if (showAbout) {
            AboutDialog(onDismiss = { showAbout = false })
        }

        if (showApiKeyDialog) {
            ApiKeyDialog(
                configured = apiKeyInfo.configured,
                maskedKey = apiKeyInfo.maskedKey,
                validation = keyValidation,
                onDismiss = {
                    showApiKeyDialog = false
                    viewModel.resetKeyValidation()
                },
                onValidateAndSave = viewModel::validateAndSaveApiKey,
                onSaved = {
                    showApiKeyDialog = false
                    viewModel.resetKeyValidation()
                    Toast.makeText(context, "Mistral API key saved", Toast.LENGTH_SHORT).show()
                },
                onClearValidation = viewModel::resetKeyValidation,
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
