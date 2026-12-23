# API Integrations

Base URL: `https://api.mistral.ai`. Authentication: Mistral API key **entered in-app** (manual entry, paste, or OCR scan) and stored encrypted with AndroidKeyStore AES-256-GCM in private SharedPreferences `japapp_secure` (`data/ApiKeyStore.kt`). No API key is hardcoded in source (`net/MistralConfig.kt` holds endpoints/models/voices only) or documented here. Start Conversation requires a configured key; connection pill shows "API key not configured" when absent. The old hardcoded key from earlier versions was exposed and must be rotated in the Mistral console before publication.

## Endpoints used

| Purpose | Endpoint | Notes |
|---|---|---|
| Realtime transcription | `wss://api.mistral.ai/v1/audio/transcriptions/realtime` WebSocket | Model `voxtral-mini-transcribe-realtime-3`; `pcm_s16le`, 16kHz mono; `languages: ["en","ja"]`; `target_streaming_delay_ms: 480`; client sends `input_audio.append` and `input_audio.end`. One session per utterance with prewarming. |
| File transcription (fallback) | `/v1/audio/transcriptions` | Model `voxtral-mini-transcribe-3` (alternative `-3-0`). |
| Translation | `/v1/chat/completions` | Models `mistral-small-latest` (Fast) and `mistral-large-latest` (Natural). |
| Speech (TTS) | `/v1/audio/speech` | Model `voxtral-mini-tts-3-0`; `response_format: wav`; preset voices. **`language` field must be omitted** — preset voices reject it with HTTP 400. |
| Model list / diagnostics / key validation | `/v1/models` | Used for connection/refresh checks and `MistralClient.validateKey(candidate)` before saving a key (`Verify & save`). |
| Billing usage | `/v1/admin/usage` | **Not usable:** Enterprise-only; returns 401 with a standard API key. Cost tracking uses per-request usage instead. |

## API key handling

- `data/ApiKeyStore.kt`: AndroidKeyStore AES-256-GCM encryption in private SharedPreferences `japapp_secure`; masked display; clear/remove.
- `net/ApiKeyParser.kt`: extracts a key from OCR text — `mstrl_` prefix normalization, wrapped-line joining; result is editable in the dialog; whitespace stripped on save.
- `net/MistralClient.kt`: takes `ApiKeyStore`, checks the key dynamically, exposes `hasApiKey()` and `validateKey(candidate)` against `GET /v1/models`; validation result is one of `CONNECTED`, `INVALID_KEY`, `OFFLINE`, `UNAVAILABLE`.
- `ui/ApiKeyDialog.kt`: show/hide monospace multi-line field, character count, Scan key, Paste, manual entry, Verify & save, OCR message reporting detected character count. Scan key uses `ActivityResultContracts.TakePicture` and FileProvider authority `${applicationId}.fileprovider` (cache-path `ocr/`); no CAMERA permission is required or declared.
- `ocr/ApiKeyOcr.kt`: bundled Google ML Kit text-recognition 16.0.1 (`TextRecognizerOptions.DEFAULT_OPTIONS`) via `InputImage.fromFilePath`.
- `speech/TtsService.kt` uses `client.hasApiKey()`; `JapAppViewModel` exposes `apiKeyInfo`, `keyValidation`, `validateAndSaveApiKey`, `removeApiKey`.

## Voices

| Language | Voice ID | Name |
|---|---|---|
| UK English (default English) | `voice_1788` | David |
| Japanese (default Japanese) | `voice_3133` | Haruto |

Fallback: Android system `TextToSpeech` (cost $0).

## Cost estimation (`net/CostEstimator.kt`)

Calculated from actual API usage returned by Mistral (audio seconds, prompt/completion tokens, TTS characters) at list prices current as of Dec 2026:

| Item | Price |
|---|---|
| Mistral Small 4 input | $0.15 / M tokens |
| Mistral Small 4 output | $0.60 / M tokens |
| Mistral Large 4 input | $0.70 / M tokens |
| Mistral Large 4 output | $2.10 / M tokens |
| Voxtral Mini Transcribe 3 (file fallback) | $0.0035 / min |
| Voxtral Mini Transcribe Realtime 3 | $0.008 / min |
| Voxtral Mini TTS 3 | $13 / M characters |
| Android TTS fallback | $0 |

These are **calculated estimates**, not pulled account billing. Persistence: `SharedPreferences` `japapp_costs` (`last_conversation_cost_usd`, `daily_YYYY-MM-DD`, 30-day prune). Verified on device: after one live turn, `daily_2026-12-23` and `last_conversation_cost_usd = 5.439e-4` were stored.

## Android platform integrations

- Microphone capture: `AudioRecord`, 16kHz mono PCM; `AudioEffect`-based toggles for AcousticEchoCanceler, NoiseSuppressor, AutomaticGainControl; source `VOICE_COMMUNICATION`/`MIC`.
- Permissions: `RECORD_AUDIO` (runtime), network access; no CAMERA permission (OCR capture uses system camera intent via `TakePicture` + FileProvider). Connectivity via `ConnectivityManager` callback.
- FileProvider: authority `${applicationId}.fileprovider`; `res/xml/file_paths.xml` exposes cache-path `ocr/` for camera output images.
- OCR: bundled ML Kit text-recognition 16.0.1 runs on-device; adds ARM-only native libs (`arm64-v8a`, `armeabi-v7a`).
- TextToSpeech: Android engine fallback.
- No custom/exported app API or backend of its own.
