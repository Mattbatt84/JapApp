# Known Issues and Limitations

## Open / unverified

- **OCR scan → save flow unverified from a real photo:** Camera launch via Scan key (without CAMERA permission), API key dialog rendering, and the Settings "No API key saved" state are verified on device; a full OCR extraction → verify → save from a real photo has not yet been verified end-to-end.
- **Tap-to-speak live Japanese utterance:** UI/screenshot verified on device, but an actual live Japanese speech test after tapping the bubble has not been performed (needs a real two-person test).
- **Billing is estimated:** Mistral's Admin usage/billing endpoint (`/v1/admin/usage`) is Enterprise-only and returns 401 with a standard API key. Costs are calculated from actual per-request usage at list prices, not pulled account billing.
- **Settings session cost nuance:** Settings still shows the current-session cost row including replay/test TTS nuance.
- **Audio focus interruptions:** Handling of audio focus interruptions (calls, other media apps) is minimal.
- **Live API checks are manual:** Model list, translation, English/Japanese TTS, and file transcription were verified manually via live API calls, not automated tests. Automated unit tests cover `LanguageDetector`, `PcmUtils`, `CostEstimator`, and `ApiKeyParser` (19 tests).
- **Realtime WebSocket full-pipeline device test:** Realtime transcription, translation, and auto TTS are implemented and wired, but no full two-speaker end-to-end conversation test has been recorded as verified on either build. Earlier debug-build evidence confirmed cost persistence after one live turn; that predates the in-app API key flow.
- **Release v1.2 voice pipeline unverified:** The signed, minified release APK v1.2 (`app-release.apk`, 23,368,925 bytes / ~22.3 MB) is installed on the phone (Nothing A142, Android 16) in-place over v1.1 (same signing key, data preserved) and verified for version metadata (versionName 1.2, versionCode 3, minSdk 28, targetSdk 36), API key gating/card/dialog, and camera launch via Scan key. A full voice conversation (realtime transcription, translation, auto TTS) on the release build is not yet verified.
- **Android 9 runtime unverified:** Supported range is Android 9 (API 28) through Android 16 (API 36), but the app has only been runtime-verified on Android 16 (A142, Android 16).
- **Release APK size:** Bundled ML Kit OCR adds ARM-only native libraries (`arm64-v8a`, `armeabi-v7a`), increasing the release APK from ~2.3 MB to ~22.3 MB. Other ABIs (x86/x86_64) are not packaged.
- **Debug/release signature mismatch:** Installing debug over release (or vice versa) fails with a signature mismatch and requires `adb uninstall com.japapp` first, which erases local settings, cost history, and the stored encrypted API key.
- **Release keystore backup risk:** `keystore/japapp-release.jks` and `keystore.properties` are private local files. If lost, the release app cannot be updated in place (a new key has a different signature), requiring uninstall/reinstall. Keep secure backups.

## Security / operational notes

- **Rotate the exposed old key:** Earlier JapApp source/APK versions contained a hardcoded Mistral API key and must be treated as exposed. Rotate that key in the Mistral console before making anything public; earlier builds/source containing it must not be shared or published. Current source and builds no longer contain a key; installs require entering one in-app, stored encrypted via AndroidKeyStore AES-256-GCM in `japapp_secure`. Never copy key values, `japapp_secure` contents, or stored key material into docs, logs, or reports.
- Release signing files (`keystore.properties`, `keystore/japapp-release.jks`) must never be read, printed, committed, or documented; never record passwords or key material.
- `.gitignore` is prepared to exclude signing files, `local.properties`, build outputs, APKs/AABs, IDE/OS files, and internal `prompt.txt` + `*Mockup.png`. No Git repository exists yet; publication is pending GitHub authentication. Check `git status`/ignored files before any commit or push.
- No Git repository currently exists, so there is no automated version history or rollback. Keep manual backups before changes.
- Local-only project: no staging/production servers, no server changelogs, no database.
