# Deployment

No servers are involved. "Deployment" means building the debug or signed release APK locally and installing it on the connected Android phone. No Git/deployment automation exists; do not add one without explicit approval.

## Prerequisites

- Windows with JDK 17.
- Android SDK at `C:\Users\MattBatt\AppData\Local\Android\Sdk` (already set as `sdk.dir` in `local.properties`).
- Phone connected via USB with USB debugging enabled; `adb` available.
- No Git repository currently initialized (do not create one without explicit approval).

## Build and test

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
.\gradlew.bat testDebugUnitTest
```

- Expected unit tests: 19 across `LanguageDetectorTest`, `PcmUtilsTest`, `CostEstimatorTest`, `ApiKeyParserTest` (including wrapped lines and `mstrl_` prefix normalization).
- Debug APK output: `app/build/outputs/apk/debug/app-debug.apk` (~62 MB, not minified).
- Release APK output: `app/build/outputs/apk/release/app-release.apk` (v1.2: 23,368,925 bytes / ~22.3 MB, minified/shrunk and signed). The size increase over the pre-OCR ~2.3 MB is from bundled ML Kit OCR native libs; `app/build.gradle.kts` sets `ndk` ABI filters to `arm64-v8a` and `armeabi-v7a`.
- Live API checks (models list, translation, English/Japanese TTS, file transcription) were run manually and passed on 2026-12-23 against the app's API endpoints; they are not automated. Key validation uses `GET /v1/models`. On-device OCR from a real photo is not yet verified end-to-end.

## Release build and signing

- Command: `.\gradlew.bat :app:assembleRelease` (v1.2 built 2026-12-23; output 23,368,925 bytes).
- `app/build.gradle.kts` defines `signingConfigs.release` loaded from the local root `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Keystore file: `keystore/japapp-release.jks`.
- Keystore identity (public certificate subject only): personal release key, CN=JapApp, OU=Personal, O=JapApp, L=London, ST=London, C=GB; RSA 2048; validity 10000 days; alias `japapp`; PKCS12. The historical "JapApp" DN is retained; it does not affect the user-facing JapApp name or `com.japapp` package.
- Release buildType: `isMinifyEnabled=true`, `isShrinkResources=true`, signing config release, default `proguard-android-optimize.txt` plus `app/proguard-rules.pro`. `minSdk 28`, `target/compileSdk 36`, `applicationId com.japapp`, `versionCode 3`, `versionName 1.2`. Debug build unchanged (no minify).
- Verify signature: `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk` — verified: Verifies, APK Signature Scheme v2 true, single signer certificate matching the DN above.
- APK badging verified: package `com.japapp`, versionCode 3, versionName 1.2, sdkVersion 28, targetSdkVersion 36, launchable `com.japapp.MainActivity`, non-debuggable.
- **Keystore handling:** `keystore.properties` and `keystore/japapp-release.jks` are private local files. Never read, print, copy into docs/logs, or commit them; never record passwords or key material. Back both up in a secure offline location. Losing them prevents in-place updates of the installed release app, because a different key produces a different signature.
- **API key:** No API key is embedded in the build. Each install requires entering a key in-app; it is stored encrypted in `japapp_secure`. The old hardcoded key from earlier versions was exposed and must be rotated in the Mistral console before making anything public; pre-OCR/apk builds containing it must not be distributed.

## Install on device

Debug build:

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.japapp android.permission.RECORD_AUDIO
```

Release build:

- In-place release updates work when signed with the same release key. On 2026-12-23 release v1.2 was installed in-place over v1.1 on the phone (Nothing A142, Android 16); existing app data/settings were preserved:

```powershell
adb install -r app/build/outputs/apk/release/app-release.apk
```

- Switching between debug and release builds fails with a signature mismatch (different keys). To switch, uninstall `com.japapp` first (`adb uninstall com.japapp`), which **removes local settings, cost history, and the stored encrypted API key**, then install.
- The permission grant is for testing convenience; the app also requests microphone permission through the normal UI flow. No CAMERA permission is declared: key scanning uses `ActivityResultContracts.TakePicture` with a FileProvider (`${applicationId}.fileprovider`, cache-path `ocr/`).
- Launcher icon is adaptive: `res/drawable/ic_launcher_background.xml` (Union Jack) + `res/drawable/ic_launcher_foreground.xml` (rising sun red dot), referenced by `res/mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`.

## Repository hygiene (GitHub prep)

- `.gitignore` excludes `keystore.properties`, `keystore/`, `*.jks`/`*.keystore`/`*.p12`/`*.pepk`, `local.properties`, `.gradle/`, `.kotlin/`, `build/` and `**/build/`, APK/AAB/DEX/class outputs, IDE/OS files, and internal `prompt.txt` + `*Mockup.png`.
- A local Git repository is prepared for GitHub publication. Before any commit/push: rotate the exposed old API key, verify `git status` and ignored files do not include signing files, `local.properties`, build outputs, prompt/mockup files, or any API key, and record only secrets-free source/build config. Never commit `japapp_secure` or device data (it is not in the workspace).

## Rollback / removal

- No Git repository: no automated rollback. Keep a backup of files or previous APK before changes; restore manually and rebuild/reinstall.
- Roll back release v1.2 to v1.1: install the previous signed v1.1 APK in place (`adb install -r <v1.1-release.apk>`); same release signing key, data preserved. Do not roll back to a pre-OCR build containing the old hardcoded key for distribution.
- Roll back from release to debug: uninstall `com.japapp`, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- Roll back release signing/minification configuration: restore prior `app/build.gradle.kts` release block (rebuild as needed). Keystore files can stay but remain private.
- Uninstall app and local data: `adb uninstall com.japapp`.
- Clear stored costs/API key/settings without uninstalling: `adb shell pm clear com.japapp` (also removes the encrypted key in `japapp_secure`).
