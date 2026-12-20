# ym-port

Android port of [`ytm-rs`](https://github.com/grapedjuice/ytm-rs) (YouTube Music desktop player) — this project is a porting effort based on that upstream project, which serves as the reference implementation. Using a hybrid architecture:

- **`ytm-core/`** — Rust core library (YouTube Music API, queue, synced lyrics from multiple sources, downloads, audio recognition, casting) exposed to Kotlin via [UniFFI](https://mozilla.github.io/uniffi-rs/).
- **`android/`** — Native Android app (Kotlin, Jetpack Compose, Media3/ExoPlayer) that talks to `ytm-core` through the generated UniFFI bindings (`android/app/src/main/java/uniffi/ytm_core/ytm_core.kt`).
- **`tools/uniffi-bindgen`** — CLI used to (re)generate the Kotlin bindings from the Rust core.

The UI is in English. Lyrics are loaded once on the player page and reused by the full-screen lyrics view.

The launcher icon is an adaptive vinyl-and-play mark on a crimson gradient, with a deepened gradient in dark mode and a monochrome layer for Android 13+ themed icons. The mini player is a floating card over the page content (one solid surface card like the rest of the app); it only appears while a song is queued, and swiping it away stops playback and clears the queue.

Current release: **0.5.0**.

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
gradle :app:assembleRelease   # release APK -> app/build/outputs/apk/release/app-release.apk (signed when keystore.properties exists, else app-release-unsigned.apk)
```

Release signing is wired through `android/keystore.properties` (git-ignored, never commit it) with `storeFile` (relative to `android/` or absolute), `storePassword`, `keyAlias` and `keyPassword`. With it, `assembleRelease` produces a signed APK directly; without it, the build stays unsigned as before (sign manually with `apksigner` if you prefer). The wiring was verified end-to-end with a throwaway keystore (`apksigner verify` v2); R8/minify is still off pending a device-tested keep-rules pass.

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

## Port status vs `ytm-rs`

The Rust core (`ytm-core/`) is mostly upstream code; what was missing was the
surface above it. This shows what the Android app exposes today and what is
still only in the desktop app.

**Ported (Android):** Home feed + paging, Explore (charts, new releases),
search (songs/videos, Library/Uploads scopes, offline, autocomplete with
forget-a-past-search, recents, moods), library (liked songs, playlists,
albums, artists, history, uploads, podcasts), song/album/artist pages,
like/dislike/save/subscribe, queue (find, remove, reorder, clear upcoming),
song radio and autoplay, repeat/shuffle, sleep timer (minutes or end of
track), playback speed, A-B repeat, SponsorBlock, heatmap, comments,
credits, related, synced lyrics (all sources, manual search, custom lyrics,
reset, romanization/translation (with a remembered choice of translation
language), and separate Romaji/Furigana toggles for
Japanese lyrics on the full-screen lyrics page), downloads (streamed with
byte progress and mid-file cancel, auto-download of liked songs, kept
playlists synced globally or per playlist, grouped by folder in
Library › Downloads), account sign-in with Google in a WebView window (or
by cookie) and channel switching, deep links for songs/albums/playlists/artists (incl.
shared text), proxy settings (system/off/custom, applied at once), content
language & country, Restricted Mode, hide-explicit, ListenBrainz scrobbling,
the device equalizer (presets and per-band custom gains), light/dark/system
appearance with accent colours, playlist create/edit (title, description,
privacy, cover photo)/delete, add to playlist (incl. from a song's
long-press menu), remove/move playlist rows, playlist sort orders,
playlist collaboration (invite link), and playlist export (CSV/JSON, copied
to the clipboard); playback speed (optional keep-pitch/record-style toggle)
and transpose (pitch), smart shuffle,
uploading your own songs (and deleting uploads), comment likes, Speed-dial
pins on Home, and a manual update check against GitHub releases; Listen
Together (Jam) rooms — host or join by code, the host's queue/playback is
followed by guests, guests can add/play-next and, when allowed, control
playback; transfer from Spotify (public playlist links, or sign in with
the `sp_dc` cookie for the library and Liked Songs, with doubtful-match
review, resume and pause); the desktop theme presets' palettes (30 looks,
dark mode) and an animated cover background behind the player; gapless
playback (one timeline for the rest of the queue); playlist suggested
songs; full artist pages (releases, videos, playlists, similar artists);
Recognize Song from the microphone in the search box; Sing vocal
separation (both MDX-Net models download on demand, ONNX Runtime is
bundled in the APK and separation runs in-process in the core — the
original keeps playing and is swapped for the rendered version at the
same position once ready; Settings › Sing, with a vocal-level slider);
and web sign-in windows for Google and for Spotify (the transfer's
`sp_dc` cookie) that hand the session cookies to the core.

**Not ported yet:** Last.fm scrobbling (needs API keys at build time) and
Discord Rich Presence (desktop-only RPC); the desktop 10-band DSP
equalizer and crossfade (ExoPlayer plays the audio here); volume
normalization; Chromecast/AirPlay casting; music-video playback in Now
Playing (the resolver is stubbed on Android); posting/replying to comments
(likes are ported); canvas videos and the themes' shader/font effects
(their palettes are ported); the 21-language UI translation (only the
English UI plus song titles/shelves following the content language); and
the desktop-only set: tray/mini-player (there is a persistent mini-player
bar), hotkeys, system media keys beyond Android's own, automatic updates
(there is a manual check), and Wayland/Windows window chrome.

## Credits / upstream

Ported from [grapedjuice/ytm-rs](https://github.com/grapedjuice/ytm-rs) — the original desktop YouTube Music player this Android app is based on. The Rust core (`ytm-core/`) carries over ytm-rs's API client, lyrics providers, downloader, recognition, and casting logic; the Android UI (Kotlin/Jetpack Compose) is new.

## Versioning

App version (`versionName`/`versionCode` in `android/app/build.gradle.kts`) and the `ytm-core` crate version move together. Releases are tagged `v<version>` (e.g. `v0.1.0`); the signed APK/AAB for a tag is attached to the GitHub Release manually.
