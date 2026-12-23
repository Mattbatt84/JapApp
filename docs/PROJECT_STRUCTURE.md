# Project Structure

Android project (user-facing app name **JapApp**; package/`applicationId` `com.japapp`); a local Git repository is prepared for GitHub publication, no database. Excludes `build/`, `.gradle/`, `.kotlin/`, `node_modules/` (not used).

```text
JapApp/                                          # workspace folder name (historical)
├─ AGENTS.md, README.md, CHANGELOG.md
├─ .gitignore                                    # secrets/build/internal files excluded
├─ English–Japanese Translator App Mockup.png   # UI mockup reference (ignored)
├─ prompt.txt                                   # original requirements (ignored)
├─ build.gradle.kts, settings.gradle.kts (rootProject.name = "JapApp"), gradle.properties
├─ gradlew, gradlew.bat, gradle/                # Gradle wrapper
├─ local.properties                             # sdk.dir (local machine, ignored)
├─ keystore.properties                          # release signing secrets — DO NOT READ/COPY (ignored)
├─ keystore/japapp-release.jks                  # personal release keystore — DO NOT READ/COPY (ignored)
├─ .kilo/kilo.jsonc                             # Kilo project config
├─ docs/                                        # this documentation set
└─ app/
   ├─ build.gradle.kts, proguard-rules.pro       # versionName 1.2 / versionCode 3, abiFilters arm64-v8a/armeabi-v7a
   └─ src/
      ├─ main/
      │  ├─ AndroidManifest.xml                 # portrait lock, permissions, Application, FileProvider
      │  ├─ java/com/japapp/
      │  │  ├─ MainActivity.kt                  # edge-to-edge entry, ViewModel wiring
      │  │  ├─ JapAppViewModel.kt               # state, pipeline orchestration, API key state, controls (legacy class name)
      │  │  ├─ audio/
      │  │  │  ├─ AudioCaptureManager.kt        # 16kHz mono PCM capture, VAD, levels
      │  │  │  └─ PcmUtils.kt                   # PCM/level utilities
      │  │  ├─ data/
      │  │  │  ├─ AppSettings.kt                # SharedPreferences settings persistence
      │  │  │  ├─ ApiKeyStore.kt                # AES-256-GCM encrypted key in prefs japapp_secure
      │  │  │  └─ CostRepository.kt             # japapp_costs prefs, daily/"last" totals
      │  │  ├─ model/
      │  │  │  └─ Models.kt                     # UtteranceItem, ConversationUiState, diagnostics
      │  │  ├─ net/
      │  │  │  ├─ MistralConfig.kt              # endpoints/models/voices only (no key)
      │  │  │  ├─ ApiKeyParser.kt               # OCR text → key (mstrl_ prefix, wrapped lines)
      │  │  │  ├─ MistralClient.kt              # chat, TTS, file transcription, key check/validation
      │  │  │  ├─ MistralRealtimeSession.kt     # realtime WebSocket session
      │  │  │  ├─ LanguageDetector.kt           # script heuristic / language detection
      │  │  │  └─ CostEstimator.kt              # usage → USD estimate
      │  │  ├─ ocr/
      │  │  │  └─ ApiKeyOcr.kt                  # bundled ML Kit text recognition (OCR)
      │  │  ├─ speech/
      │  │  │  └─ TtsService.kt                 # Mistral TTS playback + Android TTS fallback
      │  │  └─ ui/
      │  │     ├─ JapApp.kt                     # navigation/root composable (legacy name)
      │  │     ├─ HomeScreen.kt                 # scenic home, cost chips, key-gated start
      │  │     ├─ ApiKeyDialog.kt               # key entry, scan/paste, OCR, verify & save
      │  │     ├─ ConversationScreen.kt         # split view, tap-to-speak, controls, history
      │  │     ├─ SettingsScreen.kt             # settings, Mistral API key card, diagnostics, usage
      │  │     ├─ AboutDialog.kt, Components.kt, Theme.kt
      │  └─ res/
      │     ├─ drawable/ic_launcher_background.xml   # adaptive Union Jack
      │     ├─ drawable/ic_launcher_foreground.xml   # rising sun red dot
      │     ├─ mipmap-anydpi-v26/ic_launcher.xml, ic_launcher_round.xml
      │     ├─ xml/file_paths.xml               # FileProvider cache-path ocr/
      │     └─ values/strings.xml, themes.xml
      └─ test/java/com/japapp/
         ├─ audio/PcmUtilsTest.kt
         └─ net/LanguageDetectorTest.kt, CostEstimatorTest.kt, ApiKeyParserTest.kt
```

## Key locations

- **API key & OCR:** `data/ApiKeyStore.kt` (encrypted `japapp_secure`), `net/ApiKeyParser.kt` (OCR text parsing), `ocr/ApiKeyOcr.kt` (ML Kit OCR), `ui/ApiKeyDialog.kt` (entry/scan/verify), `net/MistralClient.kt` (`hasApiKey`, `validateKey`), `SettingsScreen.kt` (key card), `HomeScreen.kt` (start gating), `res/xml/file_paths.xml` + manifest FileProvider.
- **Tap-to-speak plumbing:** `ui/ConversationScreen.kt` (bubbles/mic pulse) → `JapAppViewModel.kt` (`RealtimeHandle.forcedLanguage`) → `model/Models.kt` (`UtteranceItem.forcedLanguage`) → `processUtterance`.
- **Cost tracking:** `net/CostEstimator.kt` (prices/formulas) + `data/CostRepository.kt` (persistence `japapp_costs`), surfaced in `HomeScreen.kt`, `ConversationScreen.kt` (History dialog), `SettingsScreen.kt`.
- **Configuration:** `net/MistralConfig.kt` (endpoint/model/voice constants only), `data/AppSettings.kt` (user settings), `AndroidManifest.xml` (portrait, permissions, FileProvider).
