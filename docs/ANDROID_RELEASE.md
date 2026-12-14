# Android release signing and updates

Android only installs an update when the new APK is signed with the **same
certificate** as the installed app. A debug keystore is generated on every CI
runner, so a debug-signed release can never update a previous build.

SecretPiece therefore builds `assembleRelease` on tags and refuses to publish a
tag without a stable signing key.

## 1. Create the release keystore once

```bash
keytool -genkeypair -v \
  -keystore secretpiece-release.jks \
  -alias secretpiece \
  -keyalg RSA -keysize 4096 -validity 10000
```

Back it up in a password manager. **If this file is lost, existing users cannot
install future updates without uninstalling the app and losing local settings.**
Never commit it: `*.jks` and `*.keystore` are in `.gitignore`.

## 2. Add GitHub Actions secrets

Open `Settings → Secrets and variables → Actions` in the repository and add:

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | base64 of `secretpiece-release.jks`, one line |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | `secretpiece` |
| `ANDROID_KEY_PASSWORD` | key password (often the same as the keystore password) |

Base64 without line breaks:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("secretpiece-release.jks")) |
  Set-Content -NoNewline keystore.b64
```

```bash
base64 -w0 secretpiece-release.jks > keystore.b64
```

Paste the file contents as `ANDROID_KEYSTORE_BASE64`.

## 3. Local release build

```bash
export SP_ANDROID_KEYSTORE=/absolute/path/secretpiece-release.jks
export SP_ANDROID_KEYSTORE_PASSWORD=...
export SP_ANDROID_KEY_ALIAS=secretpiece
export SP_ANDROID_KEY_PASSWORD=...
gradle -p android assembleRelease
```

Without these variables the build falls back to the debug key. That is fine for
a local smoke test, but such an APK must not be published as an update.

## 4. What CI publishes

The Android job uploads:

- `secretpiece-<version>-android.apk` — signed with the release key;
- `version.json`:

```json
{
  "version": "1.32.0",
  "versionCode": 42,
  "apk": "secretpiece-1.32-android.apk",
  "sha256": "…"
}
```

The in-app updater:

1. reads `version.json` from the latest GitHub release;
2. compares `versionCode`/SemVer with the installed package;
3. downloads the APK from the release asset;
4. verifies its SHA-256;
5. checks `REQUEST_INSTALL_PACKAGES` / "install unknown apps";
6. opens the system installer.

The app also compares the downloaded APK's signing certificate with the
installed package before launching the installer, so a key mismatch is reported
as a clear error instead of a generic "App not installed".

Android still verifies the APK signature during installation, so the SHA-256 is
an integrity check, not a replacement for code signing.

## 5. Migration from debug-signed builds

Every release up to **v1.31** was built with `assembleDebug`, so each CI run
used a different debug certificate. Android cannot install v1.32 over such a
build. One-time migration:

1. Export server presets and Shamir shares from the old app.
2. Uninstall SecretPiece (this removes only app settings, not `.spv` files).
3. Install the release-signed v1.32 APK.
4. Import the presets/shares again.

From v1.32 onward the same release key is used, so in-app updates install
normally.

## 6. Version bump checklist

1. `Cargo.toml` workspace `version = "1.32.0"`.
2. `android/app/build.gradle.kts` `versionCode += 1`, `versionName = "1.32.0"`.
3. `CHANGELOG.md` section `## [1.32.0]`.
4. Commit, tag `v1.32`, push the tag.
5. The release workflow normalizes `v1.32` and `1.32.0`, builds all platforms,
   requires the Android signing secrets, and publishes the APK plus
   `version.json`.
