# SecretPiece for Android

Compose app that opens a `.spv` container directly from a USB drive over
OTG/USB-C. No root, no drivers, no `MANAGE_EXTERNAL_STORAGE`.

## Current status (v1.32)

| Part | Status |
|---|---|
| Compose UI (RU/EN) | done |
| System file picker (SAF) | done |
| Open a `.spv` from a file manager (`VIEW` intent) | done |
| App disguise (calculator/gallery/notes/weather) | done |
| Password field, unlock flow, create vault | done |
| Argon2id / XChaCha20-Poly1305 / BLAKE3 | done via `sp-ffi` |
| Folder browsing, import, export, rename, delete | done |
| Text editing inside the vault | done (UTF-8 text files) |
| Image, audio and video preview | done |
| PDF preview (first 10 pages via `PdfRenderer`) | done |
| "Open with…" for other formats | done (private cache + FileProvider) |
| Search, sort by name/size, multi-select delete | done |
| In-app update checker with SHA-256 and install permission | done |
| Stable release signing on CI tags | requires repository secrets, see [`../docs/ANDROID_RELEASE.md`](../docs/ANDROID_RELEASE.md) |

## How the container is read

The app never copies the `.spv` into internal storage. It takes the
`ParcelFileDescriptor` from the Storage Access Framework, calls `detachFd()`, and
passes the descriptor to the Rust core (`sp-ffi`). There it becomes a `File` and
is opened with `Vault::open_file`, using the same `sp-vault` crate as the desktop
GUI and CLI.

## Scenario: USB drive + phone

1. Plug the USB drive into the phone with an OTG adapter (or USB-C drive).
2. The system mounts it read/write (exFAT/NTFS/ext4/FAT32 — whatever the phone supports).
3. Tap **Choose .spv file**, pick `personal.spv` from the drive.
4. Enter the password.
5. Browse, preview, edit, import or export files.

Alternatively, tap the `.spv` file in any file manager: SecretPiece registers a
`VIEW` intent and receives the content URI.

## What is an `.spv` file

See [`../docs/SPV.md`](../docs/SPV.md). Short version: a regular file with an
encrypted vault inside. The extension is cosmetic — the format comes from the
header, so the same file still opens after renaming it to `photo.jpg`.

## App disguise (optional)

Under **Advanced** there is a **Disguise app** switch. When it is on, the
launcher shows Calculator/Gallery/Notes/Weather instead of SecretPiece. The
container, its name and the password are unchanged. The `.spv` file itself is
not hidden; use a hidden volume or rename it for that.

## Build

Requires JDK 17, Android SDK (compileSdk 34), NDK, and Rust Android targets:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo install cargo-ndk
cargo ndk -t arm64-v8a -t armeabi-v7a \
  -o android/app/src/main/jniLibs build --release -p sp-ffi
cd android
gradle assembleDebug
# apk: app/build/outputs/apk/debug/app-debug.apk
```

For a signed release APK, see
[`../docs/ANDROID_RELEASE.md`](../docs/ANDROID_RELEASE.md). CI tags must use the
release keystore; debug APKs cannot update an installed release.

## Security notes

- The app declares `INTERNET` only for the opt-in GitHub release check and
  `REQUEST_INSTALL_PACKAGES` for the system installer. It does not upload vault
  data.
- Storage is accessed through the Storage Access Framework; the app receives a
  content URI, not a raw block device.
- Keys live in the Rust core's memory and are zeroized on `close`/exit.
- Decrypted previews are kept in RAM. External "Open with…" writes a temporary
  file into the app's private cache; stale previews are wiped on the next launch.
- Media previews may be written to the private cache depending on the storage
  setting; they are wiped when the dialog closes.
- Android may cache thumbnails produced by other apps. The in-app viewer does
  not write thumbnails to shared storage.
- USB drives can disappear mid-read; reads never modify the container.
