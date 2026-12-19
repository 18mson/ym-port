# Changelog

All notable changes to ym-port are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
