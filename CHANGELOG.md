# Changelog

All notable changes to JapApp are recorded here, newest first.
A local Git repository is prepared for GitHub publication; rollback is by restoring the previous source/APK state or the prior release APK (see each entry).

## 2026-12-24 — Speed defaults and testing back-translation toggle (v2.5)

- **Task:** Restore speed without losing the v2.3 accuracy fixes: default translation back to Fast (Mistral Small), lower default silence wait from 800 ms to 400 ms (new pref key), cap Fast max_tokens at 300 (Natural stays 2048). Add a **Testing: back-translation on 日本語 side** switch in Settings → Translation; when on, the Japanese half also shows the English/Dutch meaning of its Japanese text (back-translation for English/Dutch→Japanese turns; reuses the primary translation for Japanese→English/Dutch turns). Bump to v2.5 (versionCode 16).
- **Reason:** User requested roughly half the turn latency without reverting file STT/raw mic/strict prompt, and a testing toggle to see how well Japanese translations capture what was said.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `data/AppSettings.kt` (`translationMode` default FAST, `silenceDurationMs` default 400, new `testingBackTranslation` + pref key, v3 translation-mode pref key / v2 silence key), `net/MistralClient.kt` (`max_tokens`: 300 Fast / 2048 Natural), `model/Models.kt` (`ConversationTurn.testingBackTranslation`), `JapAppViewModel.kt` (populates testing back-translation; async Fast back-translation job for English/Dutch→Japanese turns; records its token cost to daily tracker; `updateTurnBackTranslation`), `ui/ConversationScreen.kt` (Japanese half shows “Test · English/Nederlands” divider + back-translation when toggle on), `ui/SettingsScreen.kt` (Testing switch in Translation card), `test/.../AppSettingsTest.kt`, `app/build.gradle.kts` (`versionCode 16`, `versionName 2.5`), `ui/AboutDialog.kt` (Version 2.5), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Fast mode is default again (much faster; strict prompt + temperature 0 kept); silence detection defaults to 400 ms; Testing toggle shows back-translation on the Japanese half (English or Dutch matching the primary side). v2.4 reasoning-block parser still protects Natural mode.
- **Configuration/database changes:** SharedPreferences `testing_back_translation`; renamed keys `translation_mode_v3` (default FAST), `silence_duration_ms_v2` (default 400). No database.
- **Tests/validation:** `testDebugUnitTest` passed; signed release v2.5 built and installed on CPH1951 Android 11. Not yet verified: live back-translation display with toggle on and real speech.
- **Outstanding/limitations:** Back-translation adds one extra Fast request per English/Dutch→Japanese turn when enabled and only appears after that call returns (main translation/TTS is not blocked); Japanese→English/Dutch reuses the existing translation as the testing line.
- **Rollback:** Revert listed files, restore versionCode 15/versionName 2.4 and previous root `JapApp.apk`.

## 2026-12-24 — Parse reasoning-model content blocks; stop showing raw thinking JSON (v2.4)

- **Task:** Fix Natural translation displaying raw JSON `[{"type":"thinking","thinking":...` in the translation card. Add `TranslationContentParser` to extract only final text blocks from Mistral chat responses whose `content` is an array of typed blocks or stringified blocks (ignoring `thinking`/`reasoning` blocks); increase `max_tokens` from 512 to 2048 so reasoning models can finish thinking and produce the translation. Bump to v2.4 (versionCode 15).
- **Reason:** Screenshot after v2.3 showed Japanese transcript correctly as 「空港はどこですか。」 but English half displayed raw reasoning JSON because `mistral-large-latest` (Natural default) returned structured content blocks and `optString("content")` stringified the array; 512 max_tokens also truncated thinking.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified/created:** new `net/TranslationContentParser.kt`, `net/MistralClient.kt` (uses parser; max_tokens 2048), new `test/.../net/TranslationContentParserTest.kt`, `app/build.gradle.kts` (`versionCode 15`, `versionName 2.4`), `ui/AboutDialog.kt` (Version 2.4), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Final translation text is extracted from thinking+text blocks; thinking-only response now returns empty (retried/error) instead of dumping raw JSON; translation max output tokens raised. Accuracy-first STT/raw mic/strict prompt from v2.3 unchanged.
- **Configuration/database changes:** None.
- **Tests/validation:** `testDebugUnitTest` including `TranslationContentParserTest` passed; signed release v2.4 built and installed on CPH1951 Android 11. Verified on-device screenshot before fix showed correct Japanese transcript and raw thinking JSON; not yet re-verified live English output after parser fix.
- **Outstanding/limitations:** Natural model reasoning adds token usage/latency; long thinking outputs may still occasionally hit token limit (now 2048).
- **Rollback:** Revert listed files, restore versionCode 14/versionName 2.3 and previous root `JapApp.apk`.

## 2026-12-24 — Accuracy-first STT, raw mic capture and strict translation prompt (v2.3)

- **Task:** Improve translation accuracy after Japanese "where is the airport?" came back as "where is the bathroom?". Switch all pairs from realtime streaming to Mistral file transcription (54 languages incl. Japanese/Dutch); default audio capture to raw `VOICE_RECOGNITION` with echo cancellation/noise suppression off; increase pre-roll to 500 ms, lower VAD threshold, reduce post-playback ignore to 60 ms; tighten the translation prompt to translate only the exact transcript and never substitute a different common phrase; set temperature 0.0; default translation mode to Natural (Mistral Large + context); reset old audio/translation-mode prefs via new v2 pref keys; bump to v2.3 (versionCode 14).
- **Reason:** Likely STT mis-hearing/clipping of far-field Japanese speech (or speaking during/just after TTS suppression) causing a common-phrase guess, plus heavy Android VOICE_COMMUNICATION processing potentially mangling speech. Accuracy prioritised over realtime speed.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `JapAppViewModel.kt` (`usesRealtimeStt` returns false for all pairs → file transcription; ignoreInitialMs 60ms), `audio/AudioCaptureManager.kt` (`VOICE_RECOGNITION` source when no effects requested, MIC fallback; pre-roll 500ms; base VAD threshold 0.026 - 0.020*sensitivity), `data/AppSettings.kt` (defaults: noiseSuppression=false, echoCancellation=false, translationMode=NATURAL; new pref keys `noise_suppression_v2`, `echo_cancellation_v2`, `translation_mode_v2`), `net/MistralClient.kt` (temperature 0.0; strict "translate ONLY the exact transcript; never replace with a different common phrase; airport must stay airport, never bathroom" instructions), `app/build.gradle.kts` (`versionCode 14`, `versionName 2.3`), `ui/AboutDialog.kt` (Version 2.3), new `test/.../data/AppSettingsTest.kt`, `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** All conversation pairs use file transcription (higher accuracy, ~1–2s extra latency, cheaper STT $0.0035/min); raw mic capture by default with better far-field sensitivity; Natural translation is default with strict no-substitution prompt and zero temperature; user can still enable noise suppression/echo cancellation and choose Fast mode in Settings.
- **Configuration/database changes:** New SharedPreferences keys `noise_suppression_v2`, `echo_cancellation_v2`, `translation_mode_v2`; old values ignored so defaults apply. No database.
- **Tests/validation:** `testDebugUnitTest` passed including new `AppSettingsTest` (30 tests); signed release v2.3 built and installed on CPH1951 Android 11. Not yet verified: live Japanese "where is the airport?" → English "Where is the airport?" conversation with real speech.
- **Outstanding/limitations:** File transcription adds latency and no live interim text; speaker should wait until the phone finishes speaking before starting a new sentence to avoid clipped starts; realtime code remains bypassed.
- **Rollback:** Revert listed files, restore versionCode 13/versionName 2.2 and previous root `JapApp.apk`; old pref keys remain stored and are ignored by v2.3.

## 2026-12-24 — Non-tapped side switches to muted-mic standby animation (v2.2)

- **Task:** Give the non-tapped half its own clear standby animation/status when one side has tapped to speak: muted-mic slow-pulse icon + localised waiting text; tapped side keeps the listening waveform. While that speaker is being recorded, the other half stays in standby instead of anything listening-like; after speech ends it returns to the thinking indicator. Bump to v2.2 (versionCode 13).
- **Reason:** User feedback: tapping the Japanese tap-to-speak bubble left the Dutch half looking like it was also listening to the same mic; they wanted the Dutch animation to visibly change to show it is not listening / waiting.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `model/Models.kt` (`ConversationStatus.STANDBY`, label texts, `standbyLabel(language, other)`), `ui/ConversationScreen.kt` (`effectiveStatus` returns STANDBY for non-tapped/non-speaker half while armed/recording; `StandbyIndicator` muted-mic pulsing icon; status pill/centre use `standbyLabel`; compact standby indicator when text present), `test/.../LanguagePairTest.kt` (standby label tests), `app/build.gradle.kts` (`versionCode 13`, `versionName 2.2`), `ui/AboutDialog.kt` (Version 2.2), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Tapping a bubble immediately shows the listening waveform on that side and a muted-mic standby animation on the other side (Dutch: “Wachten op 日本語…”, English: “Waiting for 日本語…”, Japanese: “Nederlandsの番です…”, Aussie: fun equivalent). During recording the non-speaker side remains in standby; after speech ends it shows thinking/translating as before. Auto language detection behaviour from v2.0 unchanged.
- **Configuration/database changes:** None.
- **Tests/validation:** `testDebugUnitTest` passed; signed release v2.2 built and installed on CPH1951 Android 11; not yet visually re-tested with live speech after install.
- **Outstanding/limitations:** Auto-start without tapping still shows listening on both sides briefly until the speaker is identified (by design).
- **Rollback:** Revert listed files, restore versionCode 12/versionName 2.1 and previous root `JapApp.apk`.

## 2026-12-24 — Only tapped side shows listening while speaking (v2.1)

- **Task:** When a tap-to-speak bubble is pressed, show the live listening waveform/status only on the tapped side and show the thinking indicator on the other half while that utterance is captured; auto language detection still decides the actual language. Bump to v2.1 (versionCode 12).
- **Reason:** User feedback: tapping the Japanese bubble to speak still showed the Dutch side's listening icon too (both halves showed listening while STT language was unknown).
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `JapAppViewModel.kt` (`handleSpeechStart` captures the tapped bubble as UI hint without forcing STT; sets `activeSpeaker` and primary/companion statuses so only the tapped side shows LISTENING and the other shows PROCESSING; auto-detect result still overrides when STT returns), `app/build.gradle.kts` (`versionCode 12`, `versionName 2.1`), `ui/AboutDialog.kt` (Version 2.1), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Tapping a side shows listening only on that side during capture; the other side shows thinking. Untapped auto-start still shows listening on both until the language is known. Wrong-language forcing remains fixed from v2.0 (tap hint ignored for auto Japanese pairs).
- **Configuration/database changes:** None.
- **Tests/validation:** `testDebugUnitTest` passed; release v2.1 built and installed on CPH1951 Android 11. Not yet verified: visual tap-to-speak check with real speech after install.
- **Outstanding/limitations:** None specific to this change; auto-start without tapping still shows both sides listening briefly before language detection.
- **Rollback:** Revert the `handleSpeechStart` UI-hint block, restore versionCode 11/versionName 2.0 and previous root `JapApp.apk`.

## 2026-12-24 — Fix tap-to-speak forcing wrong language in Japanese pairs (v2.0)

- **Task:** Stop tap-to-speak bubbles from pinning the STT language for auto-detected Japanese pairs (English ↔ 日本語, Nederlands ↔ 日本語). When auto language detection is on and the rotated side is Japanese, bubble taps now interrupt playback/arm the listening UI but the recogniser auto-detects the actual speaker (Japanese or English/Dutch) instead of forcing the tapped language. Bump to v2.0 (versionCode 11).
- **Reason:** User report: Japanese "where is the train station?" produced a nonsensical Dutch phrase (forced-Dutch transcription of Japanese audio). Tapping "Tik om te praten" (or the other bubble) set a forced language hint that was applied to whoever spoke next, so the Japanese speaker was transcribed with Dutch language pinning and mistranslated. There is only one shared microphone; the bug was the forced language hint, not two microphones.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `model/Models.kt` (new pure `tapForcedLanguage(autoDetectionEnabled, companion, armed)`), `JapAppViewModel.kt` (new `effectiveArmedLanguage()` used by `handleSpeechStart`, `prewarmRealtime`, `obtainHandleForSpeech`; forced tap hint ignored for auto Japanese pairs, preserved for Aussie pairs and when auto-detect is off), `test/.../LanguagePairTest.kt` (tap hint unit tests), `app/build.gradle.kts` (`versionCode 11`, `versionName 2.0`), `ui/AboutDialog.kt` (Version 2.0), plus v1.9 local changes included in this push: remove broken Willem/Wouter Dutch presets, single selected-voice Mistral TTS attempt with honest fallback error, optional `dutchCustomVoiceId` setting, voice test message shows actual voice used. `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk` updated.
- **Functionality changed:** For auto-detected Japanese conversations, tapping either bubble no longer forces that language onto the next speaker; speech is auto-detected and routed to the correct side/direction. Tapping still interrupts TTS playback and resumes listening immediately. Aussie modes still use the bubble to pin the Aussie direction; auto-detect-off manual override still works. Dutch voice list shows working Lotte + device voice; custom cloned Dutch voice ID supported.
- **Configuration/database changes:** SharedPreferences `dutch_custom_voice_id`; invalid stored Dutch voice IDs normalize to Lotte. No database.
- **Tests/validation:** `assembleDebug` and `testDebugUnitTest` passed (tap hint logic covered); signed release v2.0 built and installed on CPH1951 Android 11. Not yet verified: real Japanese → Dutch conversation after the tap-hint change on the phone (needs live voice test).
- **Outstanding/limitations:** Mistral has no working male Dutch preset; cloned voice ID is required for male Dutch. Live Dutch/Japanese conversation still needs confirmation with real speakers.
- **Rollback:** Revert listed files, restore versionCode 10/versionName 1.9 and previous root `JapApp.apk`; tap hint logic can be restored by using `armedLanguage` directly instead of `effectiveArmedLanguage()`.

## 2026-12-24 — Dutch male voice truth: remove broken presets, add Custom Dutch voice ID (v1.9)

- **Task:** Remove the misleading Willem (`voice_3160`) and Wouter Flemish (`voice_3157`) Dutch presets (Mistral rejects both; the app silently fell back to Lotte, so choosing male still sounded female); stop cross-voice Mistral fallback so a selected voice failure surfaces honestly; add an optional **Custom Dutch voice ID** setting for a cloned Mistral Dutch male voice; sanitize stored Dutch voice IDs; include used voice and fallback reason in the voice test message; bump to v1.9 (versionCode 10).
- **Reason:** User selected Willem (male) and still heard Lotte (female). Live on-device test confirmed: Willem and Wouter both fail TTS and Lotte succeeds; Mistral docs list them without samples. Mistral has no working Dutch male preset, so a cloned voice ID is the supported route.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `net/MistralConfig.kt` (Dutch voice list now Lotte + Device voice; default remains voice_3145), `speech/TtsService.kt` (single selected Mistral voice attempt; `voiceIdUsed` in `PlaybackOutcome`; device fallback keeps the Mistral error), `data/AppSettings.kt` (`dutchCustomVoiceId` + `dutch_custom_voice_id`; `voiceIdFor(DUTCH)` prefers non-blank custom ID; stored invalid Dutch voice IDs normalize to Lotte), `ui/SettingsScreen.kt` (Custom Dutch voice ID text field with guidance and supporting text), `JapAppViewModel.kt` (voice test message shows actual voice label + fallback reason), `app/build.gradle.kts` (`versionCode 10`, `versionName 1.9`), `ui/AboutDialog.kt` (Version 1.9), `test/.../LanguagePairTest.kt` (broken presets absent from options), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Dutch voice picker no longer offers non-working male presets; custom cloned voice ID overrides Lotte for Dutch; voice failures fall back to device TTS with the error shown instead of silently changing to another Mistral voice; voice tests report which voice played. No changes to English/Japanese/Aussie voices.
- **Configuration/database changes:** SharedPreferences key `dutch_custom_voice_id`; invalid stored `dutch_voice` values reset to Lotte on load.
- **Tests/validation:** `testDebugUnitTest` passed; release v1.9 built and installed on CPH1951; verified on-device before the change that Willem/Wouter tests actually played Lotte (`Dutch voice OK · Lotte · Dutch female · Mistral Voxtral TTS`), confirming the cause. Not yet verified: entering a real cloned Dutch male voice ID and hearing it play.
- **Outstanding/limitations:** A male Dutch voice requires the user to create a cloned voice in Mistral (recording + voice ID) and paste it into Settings; Mistral has no working male Dutch preset. Device voice may sound robotic and depends on Android `nl-NL` voice data.
- **Rollback:** Revert listed files, restore versionCode 9/versionName 1.8 and previous root `JapApp.apk`; existing `dutch_custom_voice_id` is ignored by older builds.

## 2026-12-24 — Fix Dutch STT unsupported-language error and robotic TTS (v1.8)

- **Task:** Fix Dutch mode: bypass the realtime WebSocket for pairs containing Dutch and use Mistral file transcription (officially supports `nl`); make Lotte (`voice_3145`) the default Dutch voice, migrate the old Willem default, and retry other Dutch Mistral presets before falling back to device TTS; bump to v1.8 (versionCode 9).
- **Reason:** User report: Mistral error said Dutch was not supported/on the list, and Dutch playback was robotic (device TTS fallback). Realtime STT rejects `nl` in the 46-language realtime endpoint; file transcription supports 54 languages including Dutch. Default Willem preset had no sample/failed and fell straight back to Android TTS.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, wireless phone CPH1951 (Android 11).
- **Files modified:** `net/MistralConfig.kt` (`DEFAULT_DUTCH_VOICE_ID` → `voice_3145` Lotte, reordered Dutch presets, added `fallbackVoiceIds`), `data/AppSettings.kt` (migrate stored old default `voice_3160` to new Lotte default), `speech/TtsService.kt` (Mistral TTS retries up to two alternate presets for the language; stops retrying on 401/403; device TTS only after Mistral presets fail), `JapAppViewModel.kt` (`usesRealtimeStt` skips realtime for Dutch pairs; `obtainHandleForSpeech` nullable; `currentUtteranceForcedLanguage` preserves tap-to-speak/Dutch forced language into file transcription; file fallback uses nl/ja hints when forced), `app/build.gradle.kts` (`versionCode 9`, `versionName 1.8`), `ui/AboutDialog.kt` (Version 1.8), `test/.../LanguagePairTest.kt` (Lotte default + fallback assertions), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Dutch ↔ 日本語 / Dutch ↔ Aussie now go straight to file transcription (no realtime unsupported-language error); English ↔ 日本語 and English ↔ Aussie unchanged (realtime). Dutch TTS defaults to Lotte and automatically tries the other Mistral Dutch voices (Willem, Wouter) if the chosen voice fails before device TTS fallback.
- **Configuration/database changes:** SharedPreferences `dutch_voice` old default `voice_3160` migrates in-memory to `voice_3145` on load. No database.
- **Tests/validation:** `assembleDebug` and `testDebugUnitTest` passed; signed release v1.8 built and installed on CPH1951 Android 11; app launch verified. Not yet verified: live Dutch speech → file transcription → Dutch TTS conversation on the phone with the user's key.
- **Outstanding/limitations:** Dutch file transcription adds latency compared with realtime (recognition after utterance ends); live Dutch end-to-end still needs real-device confirmation; device voice for Dutch may still require Android voice data if the user selects System voice.
- **Rollback:** Revert listed files, restore versionCode 8/versionName 1.7 and previous root `JapApp.apk`; realtime Dutch can be re-enabled by removing the `usesRealtimeStt` check.

## 2026-12-24 — Live in-app QR scanner (v1.7)

- **Task:** Replace the photo-based QR capture with a proper live in-app QR scanner for Scan QR: CameraX back-camera preview with a framed viewfinder, continuous Y-plane analysis decoded by ZXing core, automatic handoff to the key field; add CAMERA permission and runtime permission flow; bump to v1.7 (versionCode 8).
- **Reason:** User feedback: "Scan QR needs to open the QR code scanner, come do better." The v1.6 flow opened the system camera to take a photo instead of a live scanner.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, connected wireless phone CPH1951 (Android 11). Signed release v1.7 built and installed on the new phone.
- **Files modified/created:** `app/build.gradle.kts` (`versionCode 8`, `versionName 1.7`; CameraX core/camera2/lifecycle/view 1.5.3), `AndroidManifest.xml` (adds `android.permission.CAMERA`), `qr/ApiKeyQr.kt` (new `decodeYPlane(yData, width, height)` using ZXing `PlanarYUVLuminanceSource` + `HybridBinarizer` + `MultiFormatReader` with QR-only/TRY_HARDER; existing photo decoder kept), new `ui/QrScannerDialog.kt` (full-screen `Dialog`, CameraX `PreviewView` + `ImageAnalysis` with `STRATEGY_KEEP_ONLY_LATEST`, throttled analyzer, Y-plane row-stride handling, `image.close()` in finally, `PreviewView` cleanup/unbind on dispose, runtime CAMERA permission request + Allow camera UI, framed viewfinder overlay, instruction overlay), `ui/ApiKeyDialog.kt` (Scan QR opens `QrScannerDialog`; on scanned raw QR extracts key via `ApiKeyParser` + trims, caps 200 chars, fills field and leaves manual Verify & save; OCR photo path unchanged; removes unused QR photo mode), `ui/AboutDialog.kt` (Version 1.7), new test `test/.../qr/ApiKeyQrCodecTest.kt` (`yPlaneDecodeRoundTrip`), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality added:** Scan QR opens a live camera viewfinder, scans QR codes containing a Mistral API key, and fills the key field; no photo saved; Show QR from v1.6 unchanged; OCR photo scan unchanged.
- **Configuration/database changes:** CAMERA permission; CameraX dependencies; no database/preferences changes.
- **Tests/validation:** `assembleDebug` and `testDebugUnitTest` passed (ZXing QR and Y-plane decode roundtrip tests); signed release v1.7 built and installed on CPH1951 Android 11; home/UI verified; live scanner permission/dialog behavior to be verified on device (see outstanding).
- **Outstanding/limitations:** Live QR scanner camera preview/preview-to-decode still needs a real two-phone scan test; CAMERA permission must be granted in-app (OEM blocks shell grant); camera unavailable/no permission UI falls back to Allow camera/Cancel.
- **Rollback:** Remove CameraX deps/CAMERA permission/QrScannerDialog and restore ApiKeyDialog photo QR mode; revert versionCode 7/versionName 1.6 and previous root `JapApp.apk`.

## 2026-12-24 — API key QR scan and Show QR (v1.6)

- **Task:** Add offline API key QR support: **Scan QR** in the Add / scan key dialog and **Show QR** in Settings for a saved key (with security warning); bump to v1.6 (versionCode 7).
- **Reason:** Make adding/transferring the Mistral key between group phones easier without typing; user-requested QR flow.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, connected wireless phone CPH1951 (Android 11). Signed release v1.6 built and installed on the new phone for verification.
- **Files modified/created:** `app/build.gradle.kts` (`versionCode 7`, `versionName 1.6`, ZXing core 3.6.0 dependency), `app/proguard-rules.pro` (`-dontwarn java.awt.**`), new `qr/ApiKeyQr.kt` (ZXing `QRCodeWriter` to ARGB Bitmap; photo decode via `ImageDecoder`/`BitmapFactory` + `RGBLuminanceSource`/`MultiFormatReader` with TRY_HARDER; recycles bitmap; extracts key via `ApiKeyParser`), `ui/ApiKeyDialog.kt` (three buttons: Scan key (OCR), Scan QR, Paste; shared `TakePicture` launcher with OCR/QR mode; QR result fills key field for normal Verify & save), `ui/SettingsScreen.kt` (Show QR button when key configured; warning AlertDialog showing 250dp QR bitmap + masked key + raw-key warning; Remove key moved to full-width row), `ui/JapApp.kt` (`onGenerateKeyQr` wiring), `JapAppViewModel.kt` (`generateApiKeyQrBitmap` reading `ApiKeyStore.getKey()` without logging), `ui/AboutDialog.kt` (Version 1.6), new `test/.../qr/ApiKeyQrCodecTest.kt` (ZXing QR encode/decode roundtrip + key parser), `README.md`, `CHANGELOG.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality added:** Scan QR from a camera photo fills the key field and runs the existing verification/save flow; Show QR displays a QR of the stored key for another phone to scan; existing OCR key scan and Paste unchanged. QR is generated/decoded entirely offline on-device; raw key is inside the QR so a warning is shown; no key is logged.
- **Configuration/database changes:** ZXing core dependency; no database or preference schema changes.
- **Tests/validation:** `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` passed including QR roundtrip test; signed release v1.6 built and installed on CPH1951 (Android 11); home/UI verified; Scan QR button and Show QR dialog implemented. Not yet verified: scanning a real QR from a second phone screen (needs a saved key / second device) and full QR transfer between two phones.
- **Outstanding/limitations:** QR payload is the raw Mistral key (anyone scanning gets it); QR decoding is photo-based via the system camera rather than a live in-app viewfinder; R8/minified QR behavior verified by unit test and release build, not yet by a real scan on the release APK.
- **Rollback:** Remove `qr/ApiKeyQr.kt` and the QR buttons/dialog, remove ZXing dependency, restore versionCode 6/versionName 1.5 and previous root `JapApp.apk`.

## 2026-12-24 — Dutch primary language, direct Nederlands ↔ 日本語 (v1.5)

- **Task:** Add Dutch (Nederlands) as a selectable primary/plain language that swaps with English, so the pair can be Nederlands ↔ 日本語 directly (and Nederlands ↔ Aussie); add English/Nederlands + 日本語/Aussie selectors on Home/Settings, Dutch flag/palette/status labels/tap bubble, Dutch Mistral TTS voices + Android `nl-NL` fallback, direct Dutch ↔ Japanese translation prompts with no English pivot, and bump to v1.5 (versionCode 6).
- **Reason:** Two Dutch friends in the group need a direct Dutch ↔ Japanese interpreter mode.
- **Environment:** Local workspace, GitHub `Mattbatt84/JapApp`, newly connected wireless ADB phone CPH1951 (Android 11, API 30). Signed release v1.5 built and installed on the new phone; home screen rendering verified, no crash. Old A142 phone was disconnected. No in-app downloads were triggered.
- **Files modified/created:** `model/Models.kt` (`Language.DUTCH`, pair-aware `translationTarget(source, primary, companion)`, Dutch status labels, `ConversationUiState.primaryLanguage/companionLanguage`, primary-aware `statusFor`), `data/AppSettings.kt` (`primaryLanguage`, `dutchVoiceId`, `dutchSpeed` + pref keys), `net/LanguageDetector.kt` (nl/nl-NL/dutch mapping), `net/MistralClient.kt` (direct pair prompts for Dutch ↔ Japanese, Dutch target instructions, Australian/Dutch/English context labels, no English pivot), `net/MistralConfig.kt` (`DEFAULT_DUTCH_VOICE_ID = voice_3160`, `dutchVoices`: Willem voice_3160, Lotte voice_3145, Wouter Flemish voice_3157, device voice), `speech/TtsService.kt` (`nl-NL` Android fallback), `JapAppViewModel.kt` (primary/companion slots, pair-aware target and language normalization, shortlist per pair, Dutch voice test sample, settings invalidation, manual toggle primary↔companion), `ui/Theme.kt` (Dutch orange/brown palette), `ui/Components.kt` (`NetherlandsFlag`), `ui/HomeScreen.kt` (two selector rows English/Nederlands and 日本語/Aussie, dynamic flags/subtitle/tagline), `ui/ConversationScreen.kt` (pair top/bottom, Dutch bubble labels/content descriptions/manual label), `ui/SettingsScreen.kt` (Plain side/Rotated side selectors, dynamic primary voice/speed, dynamic test buttons, Dutch/Aussie/Japanese voice rows), `ui/AboutDialog.kt`, `ui/JapApp.kt` (primary selector wiring), `app/build.gradle.kts` (`versionCode 6`, `versionName 1.5`), tests `LanguagePairTest.kt` (Dutch/Aussie/direct pair cases), `LanguageDetectorTest.kt`, `README.md`, `AGENTS.md`, root `JapApp.apk` (v1.5).
- **Functionality added/changed:** Home has two selectors: English/Nederlands (upright half) and 日本語/Aussie (rotated half); Nederlands ↔ 日本語 translates directly in one Mistral request; Dutch flag, orange theme, Dutch statuses and “Tik om te praten” tap bubble; Dutch voices (Willem default) with Android nl-NL fallback; auto language detection shortlists the selected pair (nl/ja or en/ja; en pinned for English↔Aussie); tap-to-speak pins either side; existing English ↔ 日本語 and English ↔ Aussie modes unchanged.
- **Configuration/database changes:** New SharedPreferences keys `primary_language`, `dutch_voice`, `dutch_speed`; no database.
- **Tests/validation:** `.\gradlew.bat :app:testDebugUnitTest` passed; release v1.5 built (APK Signature v2, label JapApp, versionCode 6, versionName 1.5, minSdk 28, targetSdk 36); installed via wireless ADB on CPH1951 (Android 11); launched, process alive, no crash, home screen verified with both selectors and English/Nederlands flags. Mic runtime permission could not be granted via adb on this OEM (`SecurityException`); grant via the in-app prompt. Not yet verified: live Dutch speech → Japanese translation/voice and Japanese → Dutch end-to-end with a real API key and Dutch speakers.
- **Outstanding/limitations:** Live Dutch STT/translation/TTS and Dutch Mistral voice IDs are implemented from Mistral docs but not yet verified end-to-end on a real conversation; Android device `nl-NL` voice may require system TTS voice data; Android 9 runtime still unverified.
- **Rollback:** Revert listed files, restore versionCode 5/versionName 1.4 and previous root `JapApp.apk`; new preference keys can remain (ignored when defaults load as English/Japanese).

## 2026-12-24 — Aussie joke language mode, home selector and outback scene (v1.4)

- **Task:** Add a second companion language, **Aussie** (broad, colourful Australian English with swearing for a laugh/marketing), selectable against 日本語 on the home screen; switch the home Canvas between the Japanese scene and an Aussie outback scene; run the conversation pair as English ↔ companion with Aussie-specific prompts, statuses, flag, colours, tap bubble, voices and Android `en-AU` fallback; bump to v1.4 (versionCode 5).
- **Reason:** User-requested marketing/joke mode ("G'day cunt" energy) and a visible home-screen language selector.
- **Environment:** Local workspace, connected phone A142 (Android 16), GitHub repo `Mattbatt84/JapApp`. Signed release v1.4 installed in place over v1.3 (same release key, data preserved); root `JapApp.apk` updated.
- **Files modified:** `model/Models.kt` (`Language.AUSSIE`, `translationTarget`, Aussie status labels, explicit `ConversationTurn.targetLanguage`, companion status slot), `data/AppSettings.kt` (`companionLanguage`, `aussieVoiceId`, `aussieSpeed` + persistence), `net/LanguageDetector.kt` (en-AU mapping), `net/MistralClient.kt` (pair-aware target and Aussie slang/profanity translation prompts, plain-English reverse), `net/MistralConfig.kt` (Aussie voice list = English presets, `DEFAULT_AUSSIE_VOICE_ID`), `speech/TtsService.kt` (`en-AU` Android fallback locale), `JapAppViewModel.kt` (pair-aware target/language handling, English-pinned STT in Aussie mode, manual toggle against companion, settings invalidation, voice test sample), `ui/Theme.kt` (Aussie green/gold palette), `ui/Components.kt` (Australian flag; Aussie outback scene with Uluru, eucalyptus, kangaroo, Southern Cross), `ui/HomeScreen.kt` (日本語/Aussie selector, dynamic subtitle/tagline, aussie background), `ui/ConversationScreen.kt` (companion pair top/bottom, Aussie bubble labels/statuses/native names), `ui/SettingsScreen.kt` (Languages card, dynamic companion voice/speed rows, conditional Japanese style, dynamic test voice), `ui/AboutDialog.kt`, `ui/JapApp.kt` (home selector wiring), `app/build.gradle.kts` (`versionCode 5`, `versionName 1.4`), new `app/src/test/java/com/japapp/model/LanguagePairTest.kt`, `LanguageDetectorTest.kt`, `README.md`, `AGENTS.md`, root `JapApp.apk`.
- **Functionality changed:** Home selector 日本語/Aussie; Aussie mode swaps home scenery to outback; conversation top half becomes Aussie with Australian flag and Aussie slang/profane statuses; English→Aussie translation prompt encourages colourful slang/swearing; Aussie→plain English reverse via tapping the Aussie bubble; auto-detection in Aussie mode defaults spoken language to English; English Mistral preset voice for Aussie with Android `en-AU` fallback; Japanese mode unchanged.
- **Configuration/database changes:** New SharedPreferences keys `companion_language`, `aussie_voice`, `aussie_speed`; no database.
- **Tests/validation:** `.\gradlew.bat :app:testDebugUnitTest` passed (new `LanguagePairTest` + updated `LanguageDetectorTest`); debug and signed release built; release v1.4 (versionCode 5, label JapApp, APK Signature v2) installed on A142; user confirmed working. Root APK verified signed and ~23.4 MB.
- **Outstanding/limitations:** Mistral preset voices do not include a verified Australian-accented voice — Aussie uses English presets / `en-AU` device fallback; Aussie vs plain English cannot be auto-detected (tap bubble pins it); profanity is intentional in Aussie mode; Android 9 runtime still unverified.
- **Rollback:** Revert listed files, restore versionCode 4/versionName 1.3 and root `JapApp.apk` from the previous commit; settings defaults fall back to Japanese mode.

## 2026-12-23 — APK at repo root, vibe-coded disclaimer and Mistral cost guide

- **Task:** Put the signed release APK at the repository root (`JapApp.apk`) for one-click download/install; expand the README with a direct download link, quick install steps, a candid "vibe-coded left, right and centre — use at your own peril" note, and a plain-English explanation of why Mistral is needed, where to get a key, and how cheap it is.
- **Reason:** Make the app easy to find and install without digging through GitHub menus, and set expectations for a fun AI-assisted personal project.
- **Environment:** Local workspace and GitHub repository `Mattbatt84/JapApp`; no app source changed; installed app remains JapApp v1.3 (v1.3 release APK copied to root).
- **Files modified/created:** `JapApp.apk` (new at repo root; copy of `app/build/outputs/apk/release/app-release.apk`, signed release v1.3, ~22.3 MB), `.gitignore` (allow root `/JapApp.apk` while still ignoring build APKs), `README.md` (download banner + install steps + vibe-coded disclaimer + Mistral explanation/pricing table), `CHANGELOG.md` (this entry). `LICENSE` (MIT) unchanged.
- **Functionality changed:** None in the app; distribution/documentation only.
- **Tests/validation:** APK signature verified v2; label `JapApp`; versionName 1.3/versionCode 4; no API key, keystore, `keystore.properties`, `local.properties`, build output, prompt or mockup tracked; root APK visible in repo file list after push.
- **Rollback:** Delete `JapApp.apk` and revert `README.md`/`.gitignore` to the previous commit; no runtime impact.

## 2026-12-23 — Fun README rewrite and clean repository for re-upload

- **Task:** Rewrite `README.md` in a plain-English, feature-first style describing what the app does, what has been built, and how a conversation flows — without code dumps. Keep the MIT `LICENSE` and `.gitattributes`, confirm the repository contains no secrets, and prepare the fresh single-commit repo for re-upload after the old GitHub repository was deleted.
- **Reason:** Make the public project friendly to read and understand at a glance rather than looking like a wall of code documentation.
- **Environment:** Local workspace only. No app source changed; installed release remains JapApp v1.3 (versionCode 4) on the phone.
- **Files modified:** `README.md` (full rewrite), `CHANGELOG.md` (this entry). `LICENSE` (MIT, Copyright (c) 2026 Mattbatt84) retained; `.gitignore` unchanged.
- **Functionality changed:** None; documentation/repository presentation only.
- **Tests/validation:** Documentation-only change; correct app name confirmed everywhere in tracked files; secret/ignored-path checks show no API key, keystore, `keystore.properties`, `local.properties`, build output, APK, prompt, or mockup tracked.
- **Rollback:** Restore the previous `README.md` from the earlier local source copy; no runtime impact.

## 2026-12-23 — Restore JapApp name (v1.3) and repository cleanup

- **Task:** Revert the accidental user-facing rename and restore the app name JapApp; bump version to 1.3 (versionCode 4); rebuild and reinstall the signed release; clean documentation and prepare a fresh single-commit local Git repository for a new GitHub push.
- **Reason:** The earlier rename was a misread of the user's instruction; the app name was always intended to be JapApp.
- **Environment:** Local workspace and phone A142 (Android 16); release v1.3 installed in-place over v1.2 (same signing key, data preserved). No server/staging/production.
- **Files modified:** `app/src/main/res/values/strings.xml` (`app_name` → JapApp), `ui/HomeScreen.kt`, `ui/AboutDialog.kt` (title/text, Version 1.3), `ui/SettingsScreen.kt`, `settings.gradle.kts` (`rootProject.name = "JapApp"`), `app/build.gradle.kts` (`versionName 1.3`, `versionCode 4`), `README.md`, `AGENTS.md`, `CHANGELOG.md`, `docs/ARCHITECTURE.md`, `docs/ENVIRONMENTS.md`, `docs/PROJECT_STRUCTURE.md`, `docs/DEPLOYMENT.md` (name references corrected to JapApp).
- **Functionality changed:** Only the display/package project name restored to JapApp; in-app API key/OCR, tap-to-speak, cost tracking, and diagnostics unchanged. Package/`applicationId` remains `com.japapp`.
- **Configuration/database changes:** `versionName 1.3`, `versionCode 4`, `rootProject.name = "JapApp"`. No database or preference changes.
- **Tests/validation:**
  - `.\gradlew.bat testDebugUnitTest`: 19/19 pass.
  - `.\gradlew.bat :app:assembleRelease` succeeded; signed release v1.3 installed in-place on A142 (Android 16).
  - All incorrect name references removed from source and docs.
- **Outstanding/limitations:** Old hardcoded Mistral key from earlier builds must still be rotated in the Mistral console. GitHub repository publication is being redone from a clean single-commit repository.
- **Rollback:** Revert the six name/version files and reinstall the previous release APK; signing key and package ID unchanged.

## 2026-12-23 — v1.2 release and GitHub preparation

- **Task:** Bump version to 1.2 (versionCode 3), add `.gitignore` and document repository hygiene/GitHub prep. (An incorrect rename was mistakenly applied here and reverted in v1.3.)
- **Reason:** Prepare source for GitHub publication with no secrets committed.
- **Environment:** Local workspace and connected phone A142 (Android 16); no server/staging/production. Release v1.2 installed in-place over v1.1 on the phone (same release signing key, data preserved).
- **Files modified:** `app/build.gradle.kts` (`versionName 1.2`, `versionCode 3`); docs updated.
- **Files created:** `.gitignore` (excludes `keystore.properties`, `keystore/`, `*.jks`/`*.keystore`/`*.p12`/`*.pepk`, `local.properties`, `.gradle/`, `.kotlin/`, `build/**`, APKs/AABs, IDE/OS files, internal `prompt.txt` and `*Mockup.png`).
- **Functionality changed:** Version bump and repository hygiene only; app name remains JapApp.
- **Configuration/database changes:** versionName/versionCode. No database or preference schema changes.
- **Tests/validation:**
  - `.\gradlew.bat testDebugUnitTest`: 19/19 pass (`LanguageDetectorTest`, `PcmUtilsTest`, `CostEstimatorTest`, `ApiKeyParserTest`).
  - `.\gradlew.bat :app:assembleRelease` succeeded; `app/build/outputs/apk/release/app-release.apk` = 23,368,925 bytes (~22.3 MB). Signed release verifies with APK Signature Scheme v2.
  - `aapt dump badging`: package `com.japapp`, minSdk 28, targetSdk 36.
  - Installed in-place over v1.1 on Nothing A142 (Android 16): same release signing key, existing app data/settings preserved.
  - Earlier verified: Settings Mistral API key card shows "No API key saved", API key dialog renders, camera launches via Scan key with no CAMERA permission.
  - Not yet verified: full OCR extraction → verify → save from a real photo; full voice conversation on the release build; Android 9 runtime.
- **Outstanding/limitations:** The old hardcoded API key was exposed in earlier source/APK versions and must be rotated in the Mistral console before making anything public; current source/builds no longer contain it and new installs require entering a key in-app.
- **Rollback:** Restore the prior version fields and rebuild/reinstall; package ID and signing key are unchanged, so release rollback is an in-place install of the prior v1.1 APK.

## 2026-12-23 — In-app API key with OCR and encrypted storage (v1.1)

- **Task:** Remove the hardcoded Mistral API key and add in-app key entry with OCR scan, encrypted storage, and key validation; bump version to 1.1.
- **Reason:** Stop shipping a secret in the app and allow entering/rotating the key on-device.
- **Environment:** Local workspace and connected phone A142 (Android 16); no server/staging/production.
- **Files modified:** `net/MistralConfig.kt` (hardcoded key removed; endpoints/models/voices only), `net/MistralClient.kt` (takes `ApiKeyStore`, dynamic key lookup, `hasApiKey()`, `validateKey(candidate)` returning CONNECTED/INVALID_KEY/OFFLINE/UNAVAILABLE, validation via `GET /v1/models`), `speech/TtsService.kt` (`client.hasApiKey()`), `JapAppViewModel.kt` (`apiKeyInfo`, `keyValidation`, `validateAndSaveApiKey`, `removeApiKey`), `ui/SettingsScreen.kt` (Mistral API key card: Add / scan key, Replace / scan, Remove key with confirmation, masked key), `ui/HomeScreen.kt` (Start Conversation gated on key; API key dialog opens if none), `ui/JapApp.kt` (API key dialog wiring), `ui/Components.kt` (connection pill shows "Online · API key not configured"), `AndroidManifest.xml` (FileProvider `${applicationId}.fileprovider`), `app/build.gradle.kts` (ML Kit OCR dependency; `ndk` ABI filters `arm64-v8a`, `armeabi-v7a`; version 1.1).
- **Files created:** `data/ApiKeyStore.kt` (AndroidKeyStore AES-256-GCM encrypted key in private SharedPreferences `japapp_secure`; masked display; clear/remove), `net/ApiKeyParser.kt` (OCR text → key; `mstrl_` prefix normalization, wrapped-line joining, editable result), `ocr/ApiKeyOcr.kt` (bundled Google ML Kit text-recognition 16.0.1, `TextRecognizerOptions.DEFAULT_OPTIONS`, `InputImage.fromFilePath`), `ui/ApiKeyDialog.kt` (multi-line wrapping monospace key field, show/hide, character count, Scan key via `ActivityResultContracts.TakePicture` + FileProvider cache-path `ocr/` without CAMERA permission, Paste, manual entry, Verify & save validates candidate via `GET /v1/models` before saving, OCR message reports detected character count, whitespace stripped on save), `res/xml/file_paths.xml` (cache-path `ocr/`), `app/src/test/java/com/japapp/net/ApiKeyParserTest.kt` (incl. wrapped lines and prefix normalization).
- **Functionality added/changed:** New installs start without a key; Start Conversation opens the API key dialog until a key is saved. Key is stored encrypted on-device and never displayed in full in Settings. Key must verify against `GET /v1/models` before save. Release APK grew to ~22 MB because bundled ML Kit OCR native libs are ARM-only (`arm64-v8a`, `armeabi-v7a`).
- **Configuration/database changes:** New SharedPreferences file `japapp_secure` (encrypted key blob via AndroidKeyStore); new FileProvider in manifest; ML Kit OCR dependency; ARM-only native ABI filter. No database.
- **Tests/validation:**
  - `.\gradlew.bat testDebugUnitTest`: 19/19 pass, including `ApiKeyParserTest` (wrapped lines, `mstrl_` prefix normalization).
  - Debug and signed release builds succeeded; device checks on A142 (Android 16): Settings Mistral API key card shows "No API key saved"; API key dialog renders; camera opens via Scan key without CAMERA permission.
  - Not yet verified: full OCR extraction → verify → save from a real photo; full voice conversation on release build; Android 9 runtime.
- **Outstanding/limitations:** The previously hardcoded key was exposed in earlier source/APK versions and must be rotated in the Mistral console before publication. OCR accuracy from real photos and the complete scan/save flow are not yet verified end-to-end. Release APK size increased to ~22.3 MB.
- **Rollback:** Revert the files above, rebuild, and reinstall. The old hardcoded-key build must not be distributed because it contains an exposed key. Clearing app storage (`adb shell pm clear com.japapp`) removes the encrypted key in `japapp_secure`.

## 2026-12-23 — Signed, minified release build

- **Task:** Add release signing and minified release build configuration; document release build, signing, install, backup and rollback procedures. Documentation-only update in this session (no source or Gradle files modified here).
- **Reason:** Produce a small, signed release APK for distribution to the personal phone.
- **Environment:** Local workspace and connected phone A142 (Android 16) (no server/staging/production). Release APK installed on the device on 2026-12-23 after uninstalling the debug build (which cleared local settings and cost history).
- **Files modified (prior implementation, recorded here):** `app/build.gradle.kts` (added `signingConfigs.release` loaded from local root `keystore.properties`; release buildType `isMinifyEnabled=true`, `isShrinkResources=true`, signing config release).
- **Files created (prior implementation, recorded here):** `keystore/japapp-release.jks` (personal release key: CN=JapApp, OU=Personal, O=JapApp, L=London, ST=London, C=GB; RSA 2048; validity 10000 days; alias `japapp`; PKCS12), local `keystore.properties` (secrets not documented). Both must remain private and backed up.
- **Docs updated:** `README.md` (release build/signing), `docs/DEPLOYMENT.md` (release build, signing, install, backup, rollback), `docs/PROJECT_STRUCTURE.md` (release signing files), `AGENTS.md` (keystore handling rule, release build command). Also updated after device install on 2026-12-23: `docs/KNOWN_ISSUES.md` (release runtime partially verified, signature mismatch, keystore backup risk), `docs/ENVIRONMENTS.md` (installed release build on A142), and this entry.
- **Functionality changed:** Release buildType now minifies/shrinks resources with R8 (`proguard-android-optimize.txt` + `app/proguard-rules.pro`) and signs with the personal release key. minSdk 28, target/compileSdk 36, applicationId `com.japapp`, versionCode 1, versionName 1.0 unchanged. Debug build unchanged.
- **Configuration/database changes:** `signingConfigs.release` in `app/build.gradle.kts`; no database or SharedPreferences schema changes.
- **Tests/validation:**
  - `.\gradlew.bat :app:assembleRelease` succeeded in 1m 9s; output `app/build/outputs/apk/release/app-release.apk`, 2,344,633 bytes (~2.3 MB) vs debug ~62 MB.
  - `apksigner verify --verbose --print-certs`: Verifies true, APK Signature Scheme v2 true, 1 signer certificate with the DN above.
  - `aapt dump badging`: package `com.japapp`, versionCode 1, versionName 1.0, sdkVersion 28, targetSdkVersion 36, launchable `com.japapp.MainActivity`, non-debuggable.
  - Unit tests not re-run for release (13/13 had passed on debug).
  - Device install/verification on A142 (Android 16), 2026-12-23: uninstalled debug build (`com.japapp`), installed signed release APK, granted microphone permission via `adb shell pm grant com.japapp android.permission.RECORD_AUDIO`. Confirmed package `com.japapp`, versionName 1.0, versionCode 1, minSdk 28, targetSdk 36, flags no longer DEBUGGABLE, process running, no crash in logcat, home screen renders, connection pill shows "Online · Translation ready" (OkHttp + JSON working under R8), and Today/Last chat cost chips show $0.00 on fresh data (local settings/cost history cleared by the debug uninstall).
- **Outstanding/limitations:** Full voice conversation (realtime transcription, translation, TTS) not yet verified on the minified release build. Installing release over debug fails with signature mismatch and requires uninstalling `com.japapp` first (deletes local settings and cost history, as happened for this install); keystore/properties loss prevents in-place updates.
- **Rollback:** Uninstall the release build and reinstall the debug build via `adb install -r app/build/outputs/apk/debug/app-debug.apk` if needed (signature mismatch requires the uninstall; local settings/cost history will be cleared). Revert release config in `app/build.gradle.kts` (`isMinifyEnabled=false`, remove `signingConfigs`) if needed.

## 2026-12-23 — Minimum Android version raised to Android 9 (API 28)

- **Task:** Raise app `minSdk` from 26 to 28; update documentation to state supported range Android 9 (API 28) through Android 16 (API 36).
- **Reason:** Drop Android 8.0 support and target Android 9+ devices.
- **Environment:** Local workspace only (no server/staging/production). Installed/verified on connected phone model A142 (Android 16).
- **Files modified:** `app/build.gradle.kts` (minSdk 26 → 28; target/compileSdk unchanged at 36), `README.md`, `AGENTS.md`, `docs/ENVIRONMENTS.md`. Docs `docs/PROJECT_STRUCTURE.md`, `docs/ARCHITECTURE.md`, `docs/DEPLOYMENT.md`, `docs/API.md`, `docs/KNOWN_ISSUES.md` did not mention the SDK level and were left unchanged.
- **Functionality changed:** Supported OS range is now Android 9 (API 28) through Android 16 (API 36).
- **Configuration/database changes:** App Gradle `minSdk` configuration only; no database or SharedPreferences changes.
- **Tests/validation:**
  - APK badging verified `sdkVersion 28` / `targetSdkVersion 36`.
  - `.\gradlew.bat testDebugUnitTest` passed (13/13 tests).
  - APK installed and verified on device model A142 (Android 16).
- **Outstanding/limitations:** Devices running Android 8.0/8.1 (API 26–27) can no longer install the app.
- **Rollback:** Restore `minSdk = 26` in `app/build.gradle.kts` and the prior SDK wording in the three docs, then rebuild and reinstall the APK.

## 2026-12-23 — Cost tracking and usage display

- **Task:** Add usage-based Mistral cost tracking for translation, speech recognition (realtime and file fallback), and TTS, with in-session and daily display.
- **Reason:** Give the user visibility into spend per conversation and per day without external billing access.
- **Environment:** Local workspace only (no server/staging/production). Verified on a connected Android device (phone model A142).
- **Files created:** `app/src/main/java/com/japapp/net/CostEstimator.kt`, `app/src/main/java/com/japapp/data/CostRepository.kt`, `app/src/test/java/com/japapp/net/CostEstimatorTest.kt`.
- **Files modified:** `app/src/main/java/com/japapp/JapAppViewModel.kt`, `app/src/main/java/com/japapp/ui/HomeScreen.kt`, `app/src/main/java/com/japapp/ui/ConversationScreen.kt`, `app/src/main/java/com/japapp/ui/SettingsScreen.kt`, `app/src/main/java/com/japapp/model/Models.kt` (cost fields/events).
- **Functionality added:**
  - Cost calculated from actual API usage (audio seconds, prompt/completion tokens, TTS characters) at Dec 2026 list prices: Small 4 $0.15/M input + $0.60/M output; Large 4 $0.70/M input + $2.10/M output; Voxtral Mini Transcribe 3 $0.0035/min (file fallback); Voxtral Mini Transcribe Realtime 3 $0.008/min; Voxtral Mini TTS 3 $13/M chars; Android TTS $0.
  - Per-conversation cost tracked in `ConversationUiState.conversationCostUsd`, saved on `endConversation` to `SharedPreferences` `japapp_costs` as `last_conversation_cost_usd`; daily totals in `daily_YYYY-MM-DD` with 30-day pruning; exposed as `todayCostUsd` / `lastConversationCostUsd` StateFlows.
  - Displayed on Home chips (Today / Last chat), History dialog (This conversation cost / Today all usage cost), and Settings (Usage & Mistral cost).
- **Configuration/database changes:** New SharedPreferences file `japapp_costs` (no database).
- **Tests/validation:**
  - `.\gradlew.bat testDebugUnitTest` passed (13 tests total: `LanguageDetectorTest`, `PcmUtilsTest`, `CostEstimatorTest`).
  - `.\gradlew.bat :app:assembleDebug` passed; APK installed on device model A142.
  - Live API checks passed for model listing, translation, English + Japanese TTS, and file transcription.
  - Device check: after one live conversation turn, `shared_prefs` contained `daily_2026-12-23` and `last_conversation_cost_usd = 5.439e-4`.
  - `post-check` reported no blocking issues (run twice across the session).
- **Outstanding/limitations:** Mistral admin usage/billing endpoint (`/v1/admin/usage`) is Enterprise-only and returns 401 with a standard API key, so costs are calculated estimates from actual per-request usage rather than pulled account billing. Settings still shows the current-session cost row including replay/test TTS nuance.
- **Rollback:** Remove `CostEstimator.kt`, `CostRepository.kt`, `CostEstimatorTest.kt`, revert ViewModel/UI/model edits, rebuild APK, and clear the app's `japapp_costs` prefs if the stored data must be discarded.

## 2026-12-23 — Tap-to-speak and control prominence update

- **Task:** Add tap-to-speak bubbles and a ready mic pulse, and make conversation controls more prominent.
- **Reason:** Let either speaker force their language for the next utterance when auto-detection is ambiguous, and improve discoverability of controls.
- **Environment:** Local workspace only. Verified on device model A142.
- **Files modified:** `app/src/main/java/com/japapp/ui/ConversationScreen.kt`, `app/src/main/java/com/japapp/ui/Components.kt`, `app/src/main/java/com/japapp/JapAppViewModel.kt`, `app/src/main/java/com/japapp/model/Models.kt` (forced-language plumbing and UI prominence).
- **Functionality changed/added:**
  - Small, prominent "Tap to speak" / 「タップして話す」 bubble in each half header plus a clickable ready mic pulse.
  - Tapping pins that speaker's language for the next utterance (`RealtimeHandle.forcedLanguage` → `UtteranceItem.forcedLanguage` → `processUtterance`), interrupts TTS playback, resumes capture, and auto-clears after 9s.
  - Pinned language clears on speech start, pause, end, network loss, or audio error. Auto language detection remains the default; the manual language control is only shown when the Automatic language detection setting is off.
  - Controls (pause/resume, history, swap, manual language when applicable, end) enlarged/centralized for prominence.
- **Configuration/database changes:** None.
- **Tests/validation:** `assembleDebug` and `testDebugUnitTest` passed (13 tests); device screenshots verified the tap-to-speak bubble on the rotated Japanese half and the prominence changes. `post-check` reported no blocking issues.
- **Outstanding/limitations:** Live Japanese utterance after tapping the bubble has not yet been tested with a real two-person conversation.
- **Rollback:** Revert the Conversation UI/Components/ViewModel/model edits and reinstall the previous debug APK.

## 2026-12-23 — Initial JapApp Android app

- **Task:** Build the initial native Android app "JapApp" (user override of the mockup title "Translator").
- **Reason:** Real-time English ↔ Japanese spoken conversation with live translation and speech playback.
- **Environment:** Local workspace only. Installed on device model A142.
- **Files created:**
  - Build: root `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, `gradle/` wrapper, `local.properties` (local SDK path), `app/build.gradle.kts`, `app/proguard-rules.pro`.
  - App: `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/japapp/MainActivity.kt`, `JapAppViewModel.kt`, `audio/AudioCaptureManager.kt`, `audio/PcmUtils.kt`, `data/AppSettings.kt`, `model/Models.kt`, `net/MistralClient.kt`, `net/MistralConfig.kt`, `net/MistralRealtimeSession.kt`, `net/LanguageDetector.kt`, `speech/TtsService.kt`, `ui/JapApp.kt`, `ui/HomeScreen.kt`, `ui/ConversationScreen.kt`, `ui/SettingsScreen.kt`, `ui/AboutDialog.kt`, `ui/Components.kt`, `ui/Theme.kt`.
  - Resources: `res/drawable/ic_launcher_background.xml` (adaptive Union Jack), `res/drawable/ic_launcher_foreground.xml` (rising sun red dot), `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`, `res/values/strings.xml`, `themes.xml`.
  - Tests: `app/src/test/java/com/japapp/net/LanguageDetectorTest.kt`, `app/src/test/java/com/japapp/audio/PcmUtilsTest.kt`.
  - Mockup reference: `English–Japanese Translator App Mockup.png`; requirements reference: `prompt.txt`.
- **Functionality added:**
  - Native Kotlin + Jetpack Compose app (package `com.japapp`, minSdk 26, target/compileSdk 36); portrait-locked, edge-to-edge, dark/light theme setting, app-wide brightness slider, keep-screen-awake during conversation.
  - Mistral backend with API key hardcoded in `net/MistralConfig.kt` for this personal build: realtime transcription (`voxtral-mini-transcribe-realtime-3`, WebSocket, `pcm_s16le` 16kHz mono, `en`/`ja`, `target_streaming_delay_ms` 480), file fallback (`voxtral-mini-transcribe-3`, alt `-3-0`), translation (`mistral-small-latest` Fast / `mistral-large-latest` Natural), TTS (`voxtral-mini-tts-3-0` WAV, preset UK English `voice_1788` "David" / Japanese `voice_3133` "Haruto"; Android `TextToSpeech` fallback).
  - Conversation pipeline: 16kHz mono capture with AEC/NoiseSuppressor/AGC toggles, energy VAD with 300ms pre-roll, adaptive noise floor, 300ms–2.5s silence detection, 15s max utterance, waveform level, realtime session prewarming, queued utterance pipeline, auto language detection with script heuristic, auto TTS playback with capture suppression, in-memory history (max 200 turns), pause/resume/end controls, history/swap/manual-language controls, connection indicator with exponential reconnect, network callback, diagnostics, settings persistence via SharedPreferences.
  - UI: scenic Home (Canvas Mt Fuji/pagoda/blossoms/moon), split conversation view (top half rotated 180° Japanese by default), history dialog, settings (Speech recognition, Translation, Audio, Display, Connection & diagnostics, Performance, Usage & Mistral cost, Tests), About dialog.
- **Configuration/database changes:** No database. Settings stored in SharedPreferences.
- **Tests/validation:** `.\gradlew.bat :app:assembleDebug` and `.\gradlew.bat testDebugUnitTest` passed (13 tests across `LanguageDetectorTest`, `PcmUtilsTest`, `CostEstimatorTest`). Live API checks passed for model list, translation, English + Japanese TTS, and file transcription. Installed on device model A142; home, conversation, and tap-to-speak UI screenshots verified. `post-check` reported no blocking issues.
- **Outstanding/limitations:** See `docs/KNOWN_ISSUES.md` (earlier entries predate cost tracking; live Japanese utterance via tap-to-speak needs two-person test; billing API unavailable; minimal audio focus interruption handling).
- **Rollback:** No Git repository exists. Restore the previous version of the changed files from backup, or delete the project folder to remove the app source; uninstall from the device with `adb uninstall com.japapp`.
