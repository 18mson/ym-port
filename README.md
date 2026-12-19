# ym-port

Android port of [`ytm-rs`](https://github.com/grapedjuice/ytm-rs) (YouTube Music desktop player) — this project is a porting effort based on that upstream project, which serves as the reference implementation. Using a hybrid architecture:

- **`ytm-core/`** — Rust core library (YouTube Music API, queue, synced lyrics from multiple sources, downloads, audio recognition, casting) exposed to Kotlin via [UniFFI](https://mozilla.github.io/uniffi-rs/).
- **`android/`** — Native Android app (Kotlin, Jetpack Compose, Media3/ExoPlayer) that talks to `ytm-core` through the generated UniFFI bindings (`android/app/src/main/java/uniffi/ytm_core/ytm_core.kt`).
- **`tools/uniffi-bindgen`** — CLI used to (re)generate the Kotlin bindings from the Rust core.

The UI is in English. Lyrics are loaded once on the player page and reused by the full-screen lyrics view.

## Prerequisites

- Rust (stable) with the Android target installed:
  ```bash
  rustup target add aarch64-linux-android
  cargo install cargo-ndk
  ```
- Android SDK (platform 35, build-tools) and an NDK — `cargo-ndk` picks the NDK up from the SDK.
- JDK 17 and Gradle (or open `android/` in Android Studio).

## Build

### 1. Build the Rust core for Android (arm64-v8a)

```bash
cargo ndk -t arm64-v8a -o android/app/src/main/jniLibs build --release -p ytm-core
```

This produces `android/app/src/main/jniLibs/arm64-v8a/libytm_core.so` (git-ignored; rebuild it after changing `ytm-core/`).

### 2. (Optional) Regenerate the UniFFI Kotlin bindings

Only needed when the Rust FFI surface in `ytm-core/src/lib.rs` changes:

```bash
cargo run -p uniffi-bindgen -- generate \
  --library android/app/src/main/jniLibs/arm64-v8a/libytm_core.so \
  --language kotlin \
  --out-dir android/app/src/main/java/uniffi/ytm_core
```

### 3. Build the Android app

```bash
cd android
gradle :app:assembleDebug     # debug APK  -> app/build/outputs/apk/debug/app-debug.apk
gradle :app:assembleRelease   # release APK (unsigned) -> app/build/outputs/apk/release/app-release-unsigned.apk
```

Release builds have no signing config wired up yet, so the release APK is unsigned. To install/share it, sign it with `apksigner` from the Android build-tools, e.g. with your own release keystore:

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner sign \
  --ks <path-to-keystore> --ks-key-alias <alias> \
  --out ym-port-0.1.0-release.apk \
  android/app/build/outputs/apk/release/app-release-unsigned.apk
```

Keep the keystore and its password somewhere safe (never commit them — see `.gitignore`): Android requires the same signing key for every update of an installed app.

## Project layout

```
ym-port/
├── Cargo.toml                 # Rust workspace
├── ytm-core/                  # Rust core (UniFFI library)
│   └── src/                   # API client, lyrics, downloads, recognize, ...
├── android/                   # Android app (Kotlin + Compose)
│   └── app/src/main/
│       ├── java/com/ymport/   # MainActivity, PlaybackService, Downloads
│       ├── java/uniffi/       # Generated Kotlin bindings for ytm-core
│       └── jniLibs/arm64-v8a/ # libytm_core.so (built artifact, git-ignored)
└── tools/uniffi-bindgen/      # Binding generator CLI
```

## Credits / upstream

Ported from [grapedjuice/ytm-rs](https://github.com/grapedjuice/ytm-rs) — the original desktop YouTube Music player this Android app is based on. The Rust core (`ytm-core/`) carries over ytm-rs's API client, lyrics providers, downloader, recognition, and casting logic; the Android UI (Kotlin/Jetpack Compose) is new.

## Versioning

App version (`versionName`/`versionCode` in `android/app/build.gradle.kts`) and the `ytm-core` crate version move together. Releases are tagged `v<version>` (e.g. `v0.1.0`); the signed APK/AAB for a tag is attached to the GitHub Release manually.
