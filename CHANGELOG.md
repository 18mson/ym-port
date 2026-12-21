# Changelog

All notable changes to ym-port are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.5.0] - 2026-12-21

### Added

- **Sing (karaoke) completed:** Settings › Sing turns the vocal down (0–100%
  kept, default 30%) while a song plays. Both MDX-Net models download on
  demand (lead-vocal and all-vocals) with hash verification, resume of the
  card while downloading, and removal; ONNX Runtime is bundled in the APK
  (Gradle `onnxruntime-android`, the app is arm64-only now) and separation
  runs in-process in the core (`sing::android`) instead of upstream's worker
  process. The original keeps playing and is swapped for the rendered WAV
  at the same position once ready (rendered per song/level/model in cache;
  skipped in Jam rooms and at 100%).
- **Sign in with Google:** a WebView sign-in window (upstream's login window
  on Android) that waits for the flow to land on music.youtube.com with its
  SAPISID cookie and hands the session to the core — device-bound
  (`__Secure-*PSIDRTS`) cookies are dropped so the copy lasts like a desktop
  cookie paste. The same window signs in to Spotify for the transfer
  (`sp_dc`). Cookie pasting remains as the fallback.
- **Downloads completed:** the core downloads streamed in chunks now, with
  byte progress polled by the UI and mid-file cancel (the player download
  button cancels while running; Download-all rows get a Cancel too);
  **Download liked songs** (auto-download on like and at start, deleted on
  unlike with cleanup when the file came from liking); **Keep downloaded
  playlists synced** globally (downloading a playlist turns its keep on);
  Library › Downloads grouped by the folder each file was saved in.

### Fixed

- **Downloaded songs couldn't play:** the player's data-source factory was
  HTTP-only (loopback proxy + audio cache), so every `file://` download
  failed to open through `DefaultHttpDataSource`. Local files now route
  through `DefaultDataSource` (file/content sources) with an explicit MIME
  type by extension (`.ts` legacy files included), and a song whose local
  file vanished falls back to streaming instead of erroring.
- **Mini player band:** the translucent mini-player card stacked over the
  swipe-dismiss background and the page behind it showed as a thick band of
  a different shade across its middle; it is one solid surface card now.
- **Lyrics download label:** on the lyrics page the download button is
  icon-first — the percentage alone while downloading, a check icon alone
  once downloaded.
- **Spotify buttons:** the transfer card's three buttons are a `FlowRow`
  now; on narrow screens they wrap whole to the next line instead of the
  last one being squeezed into a tall vertical strip.

## [0.5.0] - 2026-12-21

### Added

- **Incremental lyrics loading:** lyrics now appear as soon as the first
  provider responds (`Client::fetch_streaming` + `get_lyrics_set_streaming`),
  instead of waiting for every provider to finish. Higher-priority sources
  that arrive later automatically replace lower-priority ones unless a source
  chip was selected manually; disk caching still waits for all providers.

## [0.4.0] - 2026-12-20

### Added

- **Keep pitch toggle:** Settings › Playback extras › "Keep pitch at playback
  speed" (on by default, the previous behaviour). Turning it off makes pitch
  follow the playback speed, record-style; transpose always shifts pitch.
- **Lyrics translation language:** the full-screen lyrics page's Translation
  toggle now has a language picker next to it (defaults to Indonesian, as
  before) and the choice is remembered across songs.

### Added

- **Light theme palettes, background options, cache tools:** preset themes
  now also style light mode (derived from their dark colours instead of
  being ignored there). The animated cover background gains speed
  (0 = static), brightness and dim-bright-covers controls. Settings ›
  About gains a Cache card (audio cache size with clear-on-next-start,
  thumbnail cache and diagnostics log, both clearable immediately) and a
  copyable version line (app + core).
- **Visualizer:** spectrum bars above the seek bar (Settings › Appearance,
  off by default), fed by the device's `audiofx.Visualizer` on the player
  session. Best-effort — devices without a working visualizer show flat bars.
- **Drag to reorder:** long-press the ≡ handle to drag songs in the queue
  and in your own playlists (commits on release; ↑/↓ buttons remain).
  Dragging is disabled while a find/filter narrows the list.
- **Hidden songs & sections, unplayed shuffle:** long-pressing a song row
  gains "Hide this song" — hidden songs are dimmed in lists and skipped
  when the queue advances. Home sections get a ⋮ menu with "Hide section".
  Both can be undone from the new Settings › Hidden content section.
  Shuffle also gains upstream's "Shuffle only unplayed songs" option
  (off by default): with shuffle on, already-played songs in the queue
  come around again only after everything unplayed has played.
- **Lyrics look & source hiding:** the lyrics timing dialog is now
  "Lyrics timing & look" — text size (0.6–1.8×) and weight join the offset
  sliders, plus a "Romanized lyrics only" toggle that shows the
  romanization in place of each line where available. In the manual
  lyrics search, any source can be hidden ("Hide this source"): hidden
  providers are skipped by the automatic fetch (full page and player
  preview alike) but remain searchable manually.
- **More settings parity:** Appearance gets a free-form accent hex picker
  (with a swatch for the current custom colour) and an "Open on" start-page
  choice; Playback extras gain Show comments, Playlist suggestions and
  Hide videos in Search toggles; the proxy section gains a **Test** button
  that actually connects to the entered host:port; About gains
  export/import of all preferences (JSON file, secrets and queue snapshot
  excluded on both sides).
- **Downloads now use the core downloader (Fase 2):** songs save as tagged
  `.m4a`/`.opus`/`.mp3` files (cover art + embedded lyrics) in
  `filesDir/downloads`, indexed by the core (`downloads.json`) — replacing
  the old concatenated-`.ts` HLS downloads. Legacy `.ts` downloads remain
  listed, playable and deletable. New Settings › Downloads section:
  file format (AAC/Opus/MP3), lyrics in the file (synced/plain/off),
  folder per album/playlist, folder per artist, and kept-playlist
  cleanup. Playlist pages get a **Keep downloaded** toggle: songs added
  to the playlist download automatically on open, and with cleanup on,
  songs removed from it are deleted from disk. Library › Downloads shows
  each file's folder, artist and size, with share (via FileProvider) and
  delete actions. Known limits: download progress is coarse (start/done)
  and a running download can't be cancelled mid-file (the core call is
  one blocking fetch; the next song in a download-all run is skipped
  only between songs via cancellation of the surrounding loop).
- **Lyrics timing offset:** on the full-screen lyrics page, the timer button
  opens a dialog with a global offset and a per-song (per-source) offset
  (±5 s, 0.1 s steps; positive delays the lyrics). Persisted separately, so
  correcting one source's timing doesn't shift another's. The same offset
  applies to the player page's lyric preview. Timing maths is in the pure,
  unit-tested `LyricsTiming`.
- **Release signing config:** `assembleRelease` signs automatically when
  `android/keystore.properties` is present (git-ignored); otherwise the
  build stays unsigned as before. Verified end-to-end with a throwaway
  keystore. R8/minify still off pending a device-tested keep-rules pass.
  Note: AGP 8.7.3's lint-vital crashes on build-tools 37.1, so release
  lint (`checkReleaseBuilds`) is disabled until AGP is upgraded.
- **Audio cache:** recently played streams are kept on disk (256 MB LRU by
  default, Settings › Playback extras › Audio cache): within a play,
  seek-backs hit the cache (both paths), and on the file-stream path
  repeats hit it too (keyed by video id via a `?v=` proxy-URL parameter,
  not the one-off token). The HLS playlist is intentionally not keyed by
  video id — a cached manifest would freeze its expiring segment URLs —
  and the Rust proxy's HLS token parsing now tolerates a trailing query
  like the file path already did.
- **Resume on open:** Settings › Playback extras › "Resume playback when
  the app opens" (off by default). The queue, current index and position
  are snapshotted continuously and, when on, the last song is played on
  from where it was left at launch.
- **Lyrics dialog extracted:** the manual-lyrics dialog is now its own
  `ManualLyricsDialog` composable (states local to the dialog, results
  reported via callbacks); `PlayerScreen`/`YtmPortApp` internals were
  assessed and left alone — their captured state is too wide for a light
  extraction.

### Changed

- **Monolith split (no behaviour change):** `MainActivity.kt` went from
  6,280 lines to 103 (the Activity and tab enum only). Each screen now has
  its own file — `PlayerScreen.kt`, `LyricsPage.kt`, `SearchScreen.kt`,
  `CollectionScreen.kt`, `HomeScreen.kt`, `LibraryScreen.kt`,
  `SettingsScreen.kt`, `QueuePage.kt`, `CommentsPage.kt`, `CreditsPage.kt`,
  `RelatedPage.kt`, `TrackRow.kt` — plus `YtmPortApp.kt` (app state/nav),
  `SharedUi.kt`, `TrackItem.kt`, and `Features.kt` split into
  `PlaylistDialogs.kt` + `SettingsSections.kt`. Imports in the new files
  were pruned to what each file actually uses. What remains large inside
  single files (`YtmPortApp`, `PlayerScreen`, `LyricsPage`) is the next
  decomposition step: extract their state holders and dialog sub-trees.
- **Rust test suite fixed:** `cargo test -p ytm-core` now compiles and passes
  (563 tests). Upstream test modules needed the desktop crates they were
  written against (`egui`, `env_logger`, `zip`, rodio playback, tokio
  test-util) as dev-dependencies, plus `cpal`/CoreML target deps for the
  non-Android code paths they exercise. The shipped Android library is
  unchanged (dev-dependencies and cfg'd-out code only).
- **Core display strings fixed:** several strings the core builds for the UI
  were showing raw i18n keys (`ui-audio-kbps`, `status-songs`,
  `lyrics-source-local-file`, …) because the core's `tr!` macro is an
  identity stub. Quality/origin labels, cache sizes, playlist counts and
  the local-file lyrics provider now render their English text.
- **Vault directory is owner-only:** `vault/` is now created/chmodded 0700
  on Unix (the secret files inside already were 0600).
- **Diagnostics log:** handled failures that used to vanish into empty
  `catch` blocks (playback, lyrics extras, watchtime reporting, speed-dial
  sync, device EQ) are recorded by `AppLog` and shareable from
  Settings › About › Share diagnostics. No cookies or tokens are logged.
- **Code organisation (no behaviour change):** speed-dial pins, theme
  palettes and the thumbnail cache moved out of the monolithic
  `MainActivity.kt` into `SpeedDialPins.kt`, `ThemePalettes.kt` and
  `Thumbs.kt` — the first step of `IMPROVEMENT_PLAN.md` Fase 0.
- **Equalizer settings** now state how many bands the device's equalizer has
  and that presets stretch to fit them.
- **Copy consistency:** two leftover Indonesian UI strings ("Bersihkan",
  the SponsorBlock subtitle) are English now, like the rest of the UI.

## [0.3.0] - 2026-12-19

### Added

- **Japanese lyrics helpers:** on the full-screen lyrics page, Japanese lyrics
  get separate **Romaji** and **Furigana** toggles, remembered across songs.
  Romaji shows a romanized line under each sung line, independently of the
  translation toggle; furigana puts each kanji run's reading over it as ruby
  text, derived from the line's romanization and cached with the other lyric
  extras (older cached extras gain theirs without a refetch). Both apply only
  to Japanese sources and only on the full-screen page; the player page's
  lyric preview is unchanged.

### Changed

- **Mini player:** now a floating translucent card over the page content
  instead of a card in the bottom bar over its blurred cover — the content
  scrolling underneath shows through it. Appearance (only while a song is
  queued) and swipe-to-dismiss behaviour are unchanged.
- **Design consistency:** the Jam tab now follows the Search tab's design
  language (pill text fields, surface cards with hairline borders, section
  headers, equal-weight button rows), and the same shared components
  (`AppTextField`, `AppCard`, `SectionHeader`) now back every text field in
  the app — queue/collection find fields, the manual lyrics dialog, playlist
  dialogs, proxy and ListenBrainz settings, dropdowns, and the Spotify
  transfer section.

### Fixed

- **Furigana karaoke:** with furigana on, the sung-colour fill now runs
  character by character (and only the active line recomposes per tick)
  instead of segment by segment, which looked delayed. The active line's
  romaji line is also shown larger.

## [0.2.0] - 2026-12-19

The first big porting release: most of the desktop `ytm-rs` feature set that
the initial Android port did not expose yet is now available, on top of the
Rust core.

### Added

- **Listen Together (Jam):** start a room or join one by code from the new
  Jam tab; the host's queue and playback position are followed by guests,
  guests can add songs or play a song next, and the host decides whether
  guests may also control playback (play/pause, skip, seek). Rooms can be
  shared by link.
- **Transfer from Spotify:** bring playlists and Liked Songs over to YouTube
  Music from Settings › Connections — public playlist links without a
  Spotify sign-in, or sign in with the `sp_dc` cookie for your library and
  Liked Songs. Uncertain matches are presented for review (keep, skip, or
  pick an alternative), stopped transfers can be resumed, and a running
  transfer can be paused or cancelled.
- **Recognize Song:** the headphones button in the search box records a few
  seconds from the microphone and identifies the song, using the same
  fingerprinting as the desktop.
- **Playlist management:** create playlists; edit title, description,
  privacy and cover photo; delete playlists; sort orders; collaboration
  (invite link, allow-new-collaborators toggle); suggested songs to add;
  remove and reorder rows; export a playlist as CSV or JSON.
- **Uploads:** upload your own audio files from Library › Uploads and
  delete uploads.
- **Playback:** sleep timer (minutes or end of track), playback speed and
  transpose (semitone pitch shift), A-B repeat, playback speed kept in
  settings, Smart shuffle (songs like the current one mixed into the
  queue), autoplay (song radio when the queue runs out), keep-screen-on
  while the player is open, and opt-in gapless playback.
- **Comments:** like and unlike comments when signed in.
- **Search & discovery:** autocomplete suggestions (past searches first,
  with forget), Library and Uploads search scopes, Charts and New releases
  on Home, full artist pages (releases, music videos, playlists, similar
  artists), and Speed-dial pins shown on Home.
- **Library:** podcasts (shows and episodes) behind a settings toggle;
  channel switching when the account has more than one channel.
- **Settings:** proxy (system/off/custom, applied immediately), content
  language and country for song titles/shelves/charts, Restricted Mode,
  hide-explicit filter (with an “E” badge on remaining rows), ListenBrainz
  scrobbling (playing-now and listens at the half-length/four-minute mark),
  device equalizer presets plus per-band custom gains, light/dark/system
  appearance with a choice of accent colours, and the desktop's 30 theme
  presets' palettes applied to the dark theme.
- **Player background:** optional animated cover background behind the
  player.
- **Update check:** Settings › About › Check for updates compares the
  installed build against the latest GitHub release.

### Changed

- **New launcher icon:** an adaptive vinyl-and-play mark on a crimson
  gradient, with a deepened gradient in dark mode and a monochrome layer
  for Android 13+ themed icons.
- **Mini player:** now a translucent glass card over the current artwork.
  It only appears while a song is queued — the placeholder “Welcome to
  ym-port” track is gone — and swiping it away stops playback and clears
  the queue.
- **Deep links:** song, album, playlist, artist and channel links (and
  text shared from other apps) now resolve through the same link handling
  as the desktop instead of only `/watch` video ids.
- **Search:** filter chips scroll horizontally; submitting a search
  (keyboard search action, tapping a suggestion, or tapping a recent
  search) hides the suggestions and runs the search immediately.

### Fixed

- Secrets backed by the vault (custom proxy URL, Spotify sign-in, custom
  sources) were silently discarded on Android; they are now stored in
  app-private files.
- Comments are parsed from the current view-model format, which also
  provides each comment's like state and like/unlike actions.
- Search filter chips could be squeezed into unreadable vertical text when
  they did not fit the screen width.

## [0.1.0] - 2026-12-19

- Initial release: Android port of `ytm-rs` with a Rust core exposed over
  UniFFI — home feed, search, library, synced lyrics from multiple sources,
  downloads, SponsorBlock skipping, heatmap, comments (read-only), credits,
  related songs, moods, and sign-in by pasting the `music.youtube.com`
  cookie.

[0.3.0]: https://github.com/18mson/ym-port/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/18mson/ym-port/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/18mson/ym-port/releases/tag/v0.1.0
