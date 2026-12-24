# AGENTS.md — JapApp project rules

Project-specific rules; global rules in `~/.config/kilo/AGENTS.md` still apply. JapApp is a personal Android project: no staging/production servers. A local Git repository is prepared for GitHub publication; never commit secrets or signing files, and create workflows or publish elsewhere only when the user explicitly approves.

- User-facing app name is **JapApp**. Package/`applicationId` remains `com.japapp` for update compatibility; internal class names `JapAppViewModel` / `JapAppRoot` / `JapAppTheme` and resource `Theme.JapApp` are legacy internal identifiers and stay as-is unless renaming is explicitly requested.

## Build / test / install

- JDK 17; `local.properties` has `sdk.dir=C:\Users\MattBatt\AppData\Local\Android\Sdk`.
- Build debug: `.\gradlew.bat :app:assembleDebug`
- Build signed release: `.\gradlew.bat :app:assembleRelease` (minified + resource-shrunk; release settings in `app/build.gradle.kts`)
- Unit tests: `.\gradlew.bat testDebugUnitTest` (covers `LanguageDetectorTest`, `PcmUtilsTest`, `CostEstimatorTest`, `ApiKeyParserTest`, `LanguagePairTest`, `ApiKeyQrCodecTest`; 27 tests)
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (~62 MB)
- Release APK: `app/build/outputs/apk/release/app-release.apk` and root `JapApp.apk` (v2.4, ~23 MB; larger than the pre-OCR ~2.3 MB due to bundled ML Kit ARM-only native libs; `ndk` abiFilters `arm64-v8a`, `armeabi-v7a`; ZXing core 3.6.0 + CameraX 1.5.3 for the live QR scanner; CAMERA permission is required for Scan QR)
- Install to connected phone: `adb install -r app/build/outputs/apk/debug/app-debug.apk` (installing debug over release, or vice versa, fails with a signature mismatch and requires uninstalling `com.japapp` first, which wipes local settings and cost history)
- Release v2.4 installed on wireless-ADB phone CPH1951 (Android 11, API 30); old A142 phone previously ran v1.4. On CPH1951, `adb shell pm grant ... RECORD_AUDIO` is blocked by the OEM; grant from the in-app prompt.
- Two language selectors on Home/Settings: upright side `English` or `Nederlands`; rotated side `日本語` or `Aussie`. Nederlands ↔ 日本語 is translated directly (no English pivot); All pairs use **file transcription** for accuracy (Dutch uses Voxtral code `"nl"`; the realtime stream is bypassed). Defaults are raw VOICE_RECOGNITION mic with echo/noise processing off, Natural translation (Mistral Large) and strict no-substitution prompt. Dutch Mistral voice: **Lotte (`voice_3145`) is the only working Dutch preset**; Willem (`voice_3160`) and Wouter Flemish (`voice_3157`) are rejected by Mistral TTS and removed from the picker. A user-supplied cloned voice ID in `dutchCustomVoiceId` (Settings → Custom Dutch voice ID) overrides Lotte; Android `nl-NL` device voice is the fallback. Aussie is the joke/marketing broad Australian English mode with intentional profanity; it uses code `"en"`, English preset voices + Android `en-AU` fallback, and tap-to-speak for Aussie→English because STT cannot distinguish it from plain English. Live Dutch conversation is not yet verified end-to-end.
- Test mic permission: `adb shell pm grant com.japapp android.permission.RECORD_AUDIO`

## Secrets and API key

- There is no hardcoded API key in source. The key is entered in-app (type/paste/OCR/QR scan) and stored encrypted with AndroidKeyStore AES-256-GCM in private SharedPreferences `japapp_secure` via `data/ApiKeyStore.kt`. Settings → Show QR can display the saved key as an offline QR (with an on-screen warning); the QR contains the raw key, so never log, print, copy or publicly share it. **Never** read, print, copy, log, or document any key value, stored key material, or `japapp_secure` contents.
- The old hardcoded Mistral key that existed in earlier versions was exposed and **must be rotated** in the Mistral console before making anything public. Earlier builds/source containing it must not be published or shared.
- Never commit secrets or signing files to Git: `.gitignore` excludes `keystore.properties`, `keystore/`, `*.jks`/`*.keystore`/`*.p12`/`*.pepk`, `local.properties`, build outputs, APKs, IDE/OS files, and internal `prompt.txt` + `*Mockup.png`. Verify `git status` / ignored files before any commit or push.
- Release signing secrets: `keystore.properties` (root) and `keystore/japapp-release.jks` are private local files. **Never** read, print, copy, log, commit, or document their contents, passwords, or key material. Do not open them; refer only to the public certificate DN if identity is needed. Keep both backed up securely—losing them prevents in-place updates of the installed release build.

## Scope and conventions

- Native Android Kotlin + Jetpack Compose, package `com.japapp`, Android 9 (API 28) through Android 16 (API 36) (minSdk 28, target/compileSdk 36), AGP 8.13.2, Kotlin 2.2.21, Compose BOM 2025.09.01, OkHttp 4.12.0, bundled ML Kit text-recognition 16.0.1, `org.json`, SharedPreferences. No database.
- Keep documentation aligned with implemented/verified state; do not invent infrastructure.
- Do not scan `build/`, `.gradle/`, `.kotlin/`, or generated outputs; scope searches to `app/src` and docs.
- Mistral TTS `/v1/audio/speech`: `language` field must be omitted — preset voices reject it with HTTP 400.
- Cost figures are calculated from actual API usage at Dec 2026 list prices; `/v1/admin/usage` is Enterprise-only (401) and must not be presented as working billing.
- No server changelogs apply to this project.
- Do not modify source code for documentation tasks; docs only (`*.md`, `docs/`).

## Not yet verified

- Full OCR extraction → verify → save from a real photo.
- Full voice conversation on the release build.
- Android 9 runtime.
