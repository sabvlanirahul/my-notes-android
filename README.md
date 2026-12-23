# My Notes (Android — Step 1)

Native Android notes app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Jetpack Ink (`androidx.ink:*:1.0.0`)**.

## What's in Step 1
- Clean blank **"My Notes"** screen (`MainActivity.kt` + `Theme.kt`)
- Edge-to-edge Material 3 with Light, Dark, and Android 12+ dynamic color support
- Jetpack Ink `1.0.0` dependencies configured (`minSdk = 26`, Android 8.0+)
- Fixed debug signing keystore (`keystore/debug.keystore`) so **every debug build uses the exact same signing key** (updates install smoothly over previous versions without uninstalling)
- GitHub Actions workflow (`.github/workflows/build-debug-apk.yml`) that builds `my-notes-debug.apk`, verifies & prints the signing certificate SHA-256 fingerprint, and uploads the APK as a downloadable artifact

### Debug Signing Key Fingerprint
- Alias: `androiddebugkey`
- Validity: until May 10, 2054
- SHA-256: `81:45:B7:66:3D:AE:17:3C:93:64:65:EB:22:35:A9:50:91:DA:93:2C:A7:EB:4E:A3:F7:80:6D:61:20:80:F8:F8`

> Note: `keystore/debug.keystore` uses standard Android debug credentials (`android` / `androiddebugkey` / `android`) strictly for development installs. Never use it for Play Store release builds. Optionally, you can override it with GitHub Secrets: `DEBUG_KEYSTORE_BASE64`, `DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_ALIAS`, and `DEBUG_KEY_PASSWORD`.

## How to Install the APK on Your Android Phone
1. Push this project to a GitHub repository (`main` or `master` branch).
2. Open the **Actions** tab on GitHub and wait for **Build Debug APK** to turn green (about 2–3 minutes).
3. Scroll down to **Artifacts** and tap **my-notes-debug-apk** to download the ZIP file.
4. Unzip it on your phone (using Files / My Files) to extract `my-notes-debug.apk`.
5. Tap `my-notes-debug.apk`. If prompted, allow **Install unknown apps** for your browser/file manager.
6. Tap **Install** (and **Update** for future builds — same signing key keeps all your data intact!).
