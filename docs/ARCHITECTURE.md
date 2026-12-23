# Architecture

## Overview

Native Android Kotlin + Jetpack Compose app, user-facing name **JapApp**, package `com.japapp` (legacy internal identifiers `JapAppViewModel`, `JapAppRoot`, `JapAppTheme`, `Theme.JapApp` retained). Single-activity (`MainActivity`) with a ViewModel (`JapAppViewModel`) holding conversation state and orchestrating the capture → transcription → translation → TTS pipeline. State is in memory except user settings, cost totals (`SharedPreferences` `japapp_costs`), and the encrypted API key (`SharedPreferences` `japapp_secure`). No database.

## Components

- **UI (`ui/`):**
  - `HomeScreen`: scenic Canvas background (Mt Fuji, pagoda, blossoms, moon), title JapApp, English ↔ 日本語, Start Conversation mic, connection pill (shows "API key not configured" when no key), Today / Last chat cost chips, Settings/About pills, top-right settings icon, About dialog. Start Conversation is gated on a saved API key: with none, `ApiKeyDialog` opens instead of starting.
  - `ApiKeyDialog`: multi-line wrapping monospace key field with show/hide and character count; Scan key (`ActivityResultContracts.TakePicture` + FileProvider `${applicationId}.fileprovider`, cache-path `ocr/`, no CAMERA permission), Paste, manual entry; Verify & save validates the candidate via `GET /v1/models` (`MistralClient.validateKey`) before saving; OCR message reports detected character count; whitespace stripped on save; OCR result remains editable; supports clear/remove.
  - `ConversationScreen`: split 50/50; top half rotated 180° Japanese by default (swap setting), large flags/names, Tap-to-speak bubbles, status pill, scrollable translation/transcript card with replay, waveform/thinking dots/ready mic pulse/playing waveform/paused/reconnecting states, central 44dp control pill (pause/resume, history, swap, manual language only when auto-detect is off, end), error banner, full-screen History dialog with per-turn original/translation/latency, replay, copy, clear, and cost rows.
  - `SettingsScreen`: Speech recognition, Translation, Audio, Display, **Mistral API key card** (Add / scan key when absent, Replace / scan key when present, Remove key with confirmation, masked key display), Connection & diagnostics, Performance, Usage & Mistral cost, Tests (microphone, English/Japanese voice, refresh connection, replay last translation). Status labels in English and Japanese per `prompt.txt`.
  - `Components.kt`, `Theme.kt` (dark/light), `AboutDialog.kt` (title/text, "Version 1.2"), `JapApp.kt` (root, legacy name).
  - Portrait locked, edge-to-edge, app-wide brightness slider, keep-screen-awake during conversation.
- **API key security (`data/ApiKeyStore.kt`, `net/ApiKeyParser.kt`, `ocr/ApiKeyOcr.kt`):**
  - `ApiKeyStore` stores the Mistral key encrypted with AndroidKeyStore AES-256-GCM in private `SharedPreferences` `japapp_secure`; supports masked display and clear/remove. No hardcoded key exists in source (`MistralConfig.kt` holds endpoints/models/voices only).
  - `ApiKeyParser` extracts a key from OCR text: `mstrl_` prefix normalization, wrapped-line joining, editable result.
  - `ApiKeyOcr` uses bundled Google ML Kit text-recognition 16.0.1 (`TextRecognizerOptions.DEFAULT_OPTIONS`) via `InputImage.fromFilePath`. Bundled ML Kit adds ARM-only native libs (`arm64-v8a`, `armeabi-v7a`), increasing release APK size.
- **Audio (`audio/`):** `AudioCaptureManager` captures 16kHz mono PCM (`VOICE_COMMUNICATION`/`MIC` source), toggles AEC/NoiseSuppressor/AGC, runs energy VAD with 300ms pre-roll, adaptive noise floor, 300ms–2.5s silence detection, 15s max utterance, and emits waveform level. `PcmUtils` holds PCM helpers.
- **Realtime session (`net/MistralRealtimeSession.kt`):** one WebSocket session per utterance to `wss://api.mistral.ai/v1/audio/transcriptions/realtime`, `pcm_s16le` 16kHz mono, languages `["en","ja"]`, `target_streaming_delay_ms` 480, `input_audio.append`/`input_audio.end`; sessions are prewarmed. Pause/resume/end and network loss clear/close sessions; reconnect uses exponential retries; a connectivity callback tracks network state.
- **HTTP client (`net/MistralClient.kt`):** takes `ApiKeyStore`, reads the key dynamically, exposes `hasApiKey()` and `validateKey(candidate)` (validates via `GET /v1/models`, returning CONNECTED / INVALID_KEY / OFFLINE / UNAVAILABLE). Translation via `/v1/chat/completions` (`mistral-small-latest` Fast / `mistral-large-latest` Natural), TTS via `/v1/audio/speech` (`voxtral-mini-tts-3-0`, `response_format: wav`, `language` field omitted), and file transcription fallback via `voxtral-mini-transcribe-3` (alt `-3-0`).
- **Language detection (`net/LanguageDetector.kt`):** script heuristic for Japanese vs English; tap-to-speak overrides it per utterance.
- **TTS (`speech/TtsService.kt`):** Mistral TTS playback (UK English `voice_1788` "David", Japanese `voice_3133` "Haruto") with Android `TextToSpeech` fallback; uses `client.hasApiKey()` to decide Mistral vs fallback. Capture is suppressed during playback.
- **State & persistence:** `JapAppViewModel` owns conversation state (`ConversationUiState` in `model/Models.kt`), API key info/validation (`apiKeyInfo`, `keyValidation`, `validateAndSaveApiKey`, `removeApiKey`), queued utterance processing, in-memory history (max 200 turns), diagnostics, and controls. `AppSettings` persists settings; `CostRepository` persists cost totals; `ApiKeyStore` persists the encrypted key.

## Conversation pipeline

1. `AudioCaptureManager` detects speech via energy VAD (adaptive noise floor, 300ms pre-roll) and streams PCM chunks to a prewarmed `MistralRealtimeSession` using the saved API key.
2. On end-of-utterance (`input_audio.end`), the session returns transcript and usage. Auto language detection (or `forcedLanguage` from tap-to-speak) selects source/target languages.
3. The utterance is queued and processed sequentially: `MistralClient` translates via chat completions.
4. `TtsService` speaks the translation, suppressing capture during playback.
5. Results append to the in-memory history; usage is priced by `CostEstimator` and recorded by `CostRepository`.

### API key flow

- No key saved → connection pill shows "API key not configured"; Start Conversation opens `ApiKeyDialog` instead of starting.
- Key entry: manual typing, Paste, or Scan key (camera capture via `TakePicture` → FileProvider cache `ocr/` → ML Kit OCR → `ApiKeyParser` extracts/normalizes the key → editable field; OCR message reports detected character count). No CAMERA permission is required.
- Verify & save: whitespace stripped, candidate validated with `MistralClient.validateKey` (`GET /v1/models`); only on success saved to `ApiKeyStore` (AndroidKeyStore AES-256-GCM in `japapp_secure`). Settings shows the key masked; Replace/Remove available.

### Tap-to-speak

Each half header shows a "Tap to speak" / 「タップして話す」 bubble plus a clickable ready mic pulse. Tapping sets `RealtimeHandle.forcedLanguage` for that speaker, interrupts TTS playback, resumes capture, and feeds `UtteranceItem.forcedLanguage` into `processUtterance`. The pin auto-clears after 9s and also clears on speech start, pause, end, network loss, or audio error. Auto detection is the default; the manual language control appears only when Automatic language detection is off.

### Cost tracking

- `CostEstimator` computes USD from actual API usage (audio seconds, prompt/completion tokens, TTS chars) using Dec 2026 list prices (see `docs/API.md`).
- `ConversationUiState.conversationCostUsd` accumulates per conversation; `endConversation` stores it as `last_conversation_cost_usd` in `SharedPreferences` `japapp_costs`.
- Daily totals are stored as `daily_YYYY-MM-DD` (30-day prune) and exposed as StateFlows `todayCostUsd` / `lastConversationCostUsd`.
- Displayed on Home chips (Today / Last chat), History dialog (This conversation cost / Today all usage cost), and Settings Usage & Mistral cost.
- Limitation: costs are calculated estimates; `/v1/admin/usage` is Enterprise-only (401 with standard key), so account billing is not pulled.

## Diagnostics

Tracked latencies, session duration, token counts, audio seconds, TTS characters, estimated cost, providers used, and last error; surfaced in Settings (Connection & diagnostics / Usage & Mistral cost).
