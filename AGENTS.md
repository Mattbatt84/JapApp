# AGENTS.md — JapApp project rules

Project-specific rules; global rules in `~/.config/kilo/AGENTS.md` still apply. JapApp is a personal Android project: no staging/production servers. A local Git repository is prepared for GitHub publication; never commit secrets or signing files, and create workflows or publish elsewhere only when the user explicitly approves.

- User-facing app name is **JapApp**. Package/`applicationId` remains `com.japapp` for update compatibility; internal class names `JapAppViewModel` / `JapAppRoot` / `JapAppTheme` and resource `Theme.JapApp` are legacy internal identifiers and stay as-is unless renaming is explicitly requested.

## Build / test / install

- JDK 17; `local.properties` has `sdk.dir=C:\Users\MattBatt\AppData\Local\Android\Sdk`.
- Build debug: `.\gradlew.bat :app:assembleDebug`
- Build signed release: `.\gradlew.bat :app:assembleRelease` (minified + resource-shrunk; release settings in `app/build.gradle.kts`)
- Unit tests: `.\gradlew.bat testDebugUnitTest` (expect 19 tests: `LanguageDetectorTest`, `PcmUtilsTest`, `CostEstimatorTest`, `ApiKeyParserTest`)
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (~62 MB)
- Release APK: `app/build/outputs/apk/release/app-release.apk` and root `JapApp.apk` (v1.4, ~22.3 MB / 23,385,309 bytes; larger than the pre-OCR ~2.3 MB due to bundled ML Kit ARM-only native libs; `ndk` abiFilters `arm64-v8a`, `armeabi-v7a`)
- Install to connected phone: `adb install -r app/build/outputs/apk/debug/app-debug.apk` (installing debug over release, or vice versa, fails with a signature mismatch and requires uninstalling `com.japapp` first, which wipes local settings and cost history)
- Release v1.4 installed in-place over v1.3 on the phone (same release signing key, data preserved).
- Companion language selectable on home/Settings: `日本語` (Japanese) or `Aussie` (joke/marketing broad Australian English with intentional profanity; pairs English ↔ selected companion, top rotated half). Aussie uses spec code `"en"`, English preset voices + Android `en-AU` fallback, and tap-to-speak for Aussie→English because STT cannot distinguish it from plain English.
- Test mic permission: `adb shell pm grant com.japapp android.permission.RECORD_AUDIO`

## Secrets and API key

- There is no hardcoded API key in source. The key is entered in-app and stored encrypted with AndroidKeyStore AES-256-GCM in private SharedPreferences `japapp_secure` via `data/ApiKeyStore.kt`. **Never** read, print, copy, log, or document any key value, stored key material, or `japapp_secure` contents.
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
