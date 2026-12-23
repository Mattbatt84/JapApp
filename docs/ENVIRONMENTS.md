# Environments

JapApp is a personal Android project. There are **no staging or production servers**, no server-side deployment, and no server changelogs.

| Environment | Description | Location / access |
|---|---|---|
| Local workspace | Windows development machine; source, Gradle build, docs | `C:\Users\MattBatt\Desktop\JapApp` |
| Android device | Connected phone (Android 16) used for install and live verification; currently runs the signed release build | Phone model A142 (ADB over USB) |

## Installed build on device

- As of 2026-12-23 the connected phone (Nothing A142, Android 16) runs the signed, minified release APK v1.2 (`app/build/outputs/apk/release/app-release.apk`, 23,368,925 bytes / ~22.3 MB).
- v1.2 was installed in-place over v1.1 (same release signing key; existing app data/settings preserved). Earlier, moving from debug to release required uninstalling `com.japapp`.
- Microphone permission was granted via `adb shell pm grant com.japapp android.permission.RECORD_AUDIO`.
- Verified on device: package `com.japapp`, versionName 1.2, versionCode 3, minSdk 28, targetSdk 36, non-debuggable, home screen renders, Start Conversation gated on API key, connection pill/API key card behavior, Settings Mistral API key card shows "No API key saved" when unset, API key dialog renders, camera launches via Scan key without CAMERA permission.
- Not yet verified: full OCR extraction → verify → save from a real photo; full voice conversation (realtime transcription, translation, TTS) on the release build; Android 9 runtime.

## Local toolchain

- Android SDK: `C:\Users\MattBatt\AppData\Local\Android\Sdk` (set in `local.properties`).
- JDK 17.
- Build config: Android 9 (API 28) through Android 16 (API 36) (minSdk 28, target/compileSdk 36), AGP 8.13.2, Kotlin 2.2.21, Compose BOM 2025.09.01, OkHttp 4.12.0, bundled ML Kit text-recognition 16.0.1; `ndk` ABI filters `arm64-v8a`, `armeabi-v7a`.
- No Git repository exists yet; publication is pending GitHub authentication. `.gitignore` is prepared and excludes signing files, `local.properties`, build outputs, and internal prompt/mockup files. Do not initialize or push without explicit approval.

## External services

- Mistral API (`https://api.mistral.ai`): chat completions, TTS, file transcription; realtime transcription WebSocket (`wss://api.mistral.ai/v1/audio/transcriptions/realtime`).
- Credentials: Mistral API key entered in-app and stored encrypted with AndroidKeyStore AES-256-GCM in private SharedPreferences `japapp_secure` (key material not documented). No API key is hardcoded in source or builds. The old hardcoded key from earlier versions was exposed and must be rotated in the Mistral console before publication.
- Mistral Admin usage endpoint (`/v1/admin/usage`) is Enterprise-only and returns 401 with a standard API key; it is not used.
- Google ML Kit text recognition 16.0.1 is bundled in the app (on-device OCR, no network/API key required).
- Android system TextToSpeech as fallback voice provider.

## Local storage on device

- `SharedPreferences` for settings (`AppSettings`), costs (`japapp_costs`: `last_conversation_cost_usd`, `daily_YYYY-MM-DD`), and the encrypted API key (`japapp_secure`).
- Cache files for camera-captured OCR images under the app cache `ocr/` directory via FileProvider.
- No database.
