# Rencana Penyempurnaan Fitur yang Sudah Ada — ym-port

> Scope: **menyempurnakan fitur yang sudah ada** (dari "berjalan" menjadi stabil,
> lengkap, dan setara upstream di bagian yang sudah diporting).
> Fitur yang belum ada sama sekali (Last.fm, Discord RPC, casting
> AirPlay/Chromecast, music-video & canvas, Sing, posting komentar, i18n 21
> bahasa) **di luar rencana ini** — lihat bagian "Di luar scope".
> Baseline: rilis 0.3.0 (`09bf78c`), dibandingkan dengan `/Users/a2238/Documents/ytm-rs`.

## Kondisi saat ini (hasil audit)

| Area | Keadaan sekarang | Bukti |
|---|---|---|
| Ukuran kode | `MainActivity.kt` monolit 6.398 baris; screen, player, lyrics, settings, queue semua di satu file | `wc -l android/.../MainActivity.kt` |
| Test/CI | Test hanya unit Rust di `ytm-core` (bawaan upstream). Tidak ada test Android, tidak ada CI | tidak ada `.github/workflows`, tidak ada direktori test Android |
| Release | APK release unsigned, minify mati | `android/app/build.gradle.kts:21` |
| Error handling | Banyak `catch (e: Exception) {}` senyap (±100 titik) — kegagalan jaringan/core tidak terlihat user maupun log | grep di `MainActivity.kt` |
| Downloads | Hasil unduhan `.ts` (gabungan segmen HLS), bukan file ter-tag `.m4a`/`.opus` | `Downloads.kt` |
| Equalizer | "Stand-in" EQ perangkat (`android.media.audiofx.Equalizer`), preset 5-band di-*stretch* ke jumlah band HP | `PlaybackService.kt:69` |
| Tema | 30 preset hanya palet warna dark-mode; light-mode selalu standar | `MainActivity.kt:333` |
| Lirik | Terjemahan hardcoded "Translation (ID)"; tidak ada offset timing, manajemen provider, custom source | `MainActivity.kt:3458` |
| Urutan ulang | Queue & playlist via tombol panah naik/turun, bukan drag | `MainActivity.kt:3227`, `:4495` |
| Speed-dial pins | Disimpan lokal, sinkron akun hanya *best-effort* | `MainActivity.kt:472` |
| Jam/Transfer | Bertukar JSON stringly-typed (`JSONObject`) antara core ↔ Kotlin, rapuh terhadap perubahan field | `JamTransfer.kt` (716 baris) |
| Stream | Jalur anonim visionOS/iOS saja; solver JS Android stub (`jsc_android.rs`) | `ytm-core/src/jsc_android.rs:2` |
| Teks UI | Bahasa Inggris, tapi masih ada sisa string Indonesia | `MainActivity.kt:3200` ("Bersihkan"), `:6068` |
| Cache | Tidak ada audio cache (`SimpleCache`); thumbnail cache in-memory tak terbatas | `PlaybackService.kt`, `MainActivity.kt:563` |

Prinsip urutan pengerjaan: **fondasi dulu** (test & refactor aman), lalu
**playback & downloads** (paling terasa pengguna), lalu **penyelesaian
fitur yang sudah setengah jalan**, terakhir poles UI/performa. Setiap fase
adalah satu rilis minor (0.4, 0.5, …) dan tidak boleh mengubah perilaku
yang sudah benar tanpa test pendamping.

Estimasi usaha memakai satuan **S** (≤1 hari), **M** (2–4 hari), **L** (1–2 minggu).

### Progress

- [x] Fase 0.1 (mulai): `SpeedDialPins`, palet tema, dan thumbnail cache
      diekstrak dari `MainActivity.kt` ke file sendiri — tanpa perubahan perilaku.
- [x] Fase 0.1 (file per screen selesai): `MainActivity.kt` 6.280 → 103 baris
      (Activity + enum Tab). Satu file per screen (`PlayerScreen`,
      `LyricsPage`, `SearchScreen`, `CollectionScreen`, `HomeScreen`,
      `LibraryScreen`, `SettingsScreen`, `QueuePage`, `CommentsPage`,
      `CreditsPage`, `RelatedPage`, `TrackRow`), `YtmPortApp.kt` untuk state/
      navigasi, `SharedUi.kt`, `TrackItem.kt`; `Features.kt` dipecah jadi
      `PlaylistDialogs.kt` + `SettingsSections.kt` (file lama dihapus).
      Import tiap file dipangkas ke yang dipakai. **Sisa Fase 0.1:** dekomposisi
      di dalam file besar yang tersisa — state holder untuk `YtmPortApp`
      (1.246 baris), dialog/sub-komponen untuk `PlayerScreen` (979) dan
      `LyricsPage` (822).
- [x] Fase 1.5 (sebagian): Settings › Equalizer menampilkan jumlah band perangkat.
- [x] Fase 1.6: toggle keep-pitch (default on = perilaku lama; off = record-style).
- [x] Fase 3.1: bahasa terjemahan lirik bisa dipilih dan diingat (default `id`).
- [x] Fase 6.5 (sebagian): sisa string UI Indonesia ("Bersihkan", subtitle SponsorBlock) diganti Inggris.
- [x] Fase 0.1 (logika murni bisa ditest): `EqMath.stretch/clamp` diekstrak dari `AudioFx`; `SpeedDialPins.toggled` dipisah dari Android prefs.
- [x] Fase 0.2 (sebagian): `AppLog` terpusat (file `cacheDir/logs`, cap 512 KB, mirroring logcat) + Settings › About › Share diagnostics; titik `catch {}` yang terdokumentasi diganti pencatatan. Sisa ±80 titik menyusul bertahap.
- [x] Fase 0.3: unit test Android pertama — `EqMathTest` (6) + `SpeedDialPinsTest` (5), semua lulus (`testDebugUnitTest`).
- [x] Fase 0.3 (Rust): `cargo test -p ytm-core` diperbaiki sampai hijau — **563 passed** (sebelumnya tidak kompilasi sama sekali di host: test upstream butuh dev-deps `egui`/`env_logger`/`zip`/rodio-playback/tokio test-util + target deps `cpal`/CoreML). Sekalian memperbaiki string `tr!` yang bocor sebagai kunci mentah ke UI (quality/cache/backend/lyrics) dan mode direktori vault 0700. Dua test link di-`#[ignore]` dengan alasan terdokumentasi (stub deeplink/themes_site Android).
- [x] Fase 0.4: CI `.github/workflows/build.yml` — job Rust (`cargo test`) dan job Android (`testDebugUnitTest` + `assembleDebug` + upload artefak). Belum terverifikasi di GitHub (perintahnya sama dengan yang dijalankan lokal).
- [x] Fase 0.5 (signing): `signingConfigs.release` membaca `android/keystore.properties` bila ada (fallback unsigned seperti sebelumnya); terverifikasi end-to-end dengan keystore throwaway (`apksigner verify` v2, file uji dihapus, keystore asli pengguna tidak disentuh). Minify/R8 **belum** — butuh keep-rules UniFFI/JNA yang diuji di device. `lint.checkReleaseBuilds=false` sementara karena lint-vital AGP 8.7.3 crash mem-parse build-tools 37.1; aktifkan lagi saat AGP naik.
- [x] Fase 3.2: lyrics timing offset — global + per-song/per-source (±5 dtk, langkah 0,1 dtk), dialog dari tombol timer di halaman lirik, berlaku juga di preview player. Aritmetika murni di `LyricsTiming` (+6 test).
- [x] Fase 3.3 (lite) + 3.4: provider lirik bisa disembunyikan dari pencarian manual (“Hide this source”, pref `disabled_lyric_providers`) dan dilewati `fetchLyricsFor` di halaman lirik maupun preview player; dialog yang sama kini “Lyrics timing & look” dengan skala teks (0,6–1,8×, pref `lyrics_scale`), weight (pref `lyrics_weight`), dan roman-only (pref `lyrics_roman_only`, mengganti baris dengan romanisasinya bila tersedia — Jepang). Sumber kustom (tambah server sendiri) belum: butuh ekspor `sources` core yang divalidasi; trim kata/baris & deco-scale belum.
- [x] Fase 1.1: audio cache `SimpleCache` (LRU, default 256 MB, pref `audio_cache_mb`) di `PlaybackService`, cache-key dari `?v=<id>` hanya pada URL proxy file `/s/` (manifest HLS sengaja tidak di-key per lagu agar URL segmen bertanda tangan tidak beku lintas sesi; parser token `/h/` di Rust kini tahan query seperti `/s/`). Toggle Settings berlaku mulai restart aplikasi (service membaca pref saat onCreate, pola sama dengan preset EQ).
- [x] Fase 1.2: sudah terpenuhi sebelum fase ini — `onPlayerError` menampilkan `proxyLastError()` + satu retry otomatis via jalur file (terverifikasi di kode).
- [x] Fase 1.3: sudah terpenuhi dalam mode gapless — satu timeline `setMediaItems` untuk sisa antrean membuat ExoPlayer me-*prefetch* berikutnya secara bawaan. Mode non-gapless tetap satu item (by design).
- [x] Fase 1.7: **resume on open** (padanan `resume_on_open` upstream; `pick_up_queue` upstream adalah sinkronisasi antrean server antar-perangkat Premium — bukan ini). Snapshot antrean+indeks+posisi disimpan terus (`QueueSaveCodec`, murni + 4 unit test), dipulihkan dan diputar dari posisi terakhir hanya bila toggle (default off) aktif.
- [x] Dekomposisi ringan: dialog “Search other lyrics” jadi `ManualLyricsDialog` (state lokal dialog + callback). `PlayerScreen`/`YtmPortApp` dinilai **tidak ringan** (20–40 state tertangkap per fungsi) — extraction parametriknya akan menghasilkan daftar parameter lebih buruk dari masalahnya; ditunda ke dekomposisi bertahap yang disengaja (state holder), bukan potong mekanis.
- [ ] Fase 1.4 (Android Auto browse via `MediaLibraryService`): metadata per lagu sudah lengkap (title/artist/album/artwork), tapi browse library butuh migrasi service — pekerjaan tersendiri, ditunda.
- [x] Fase 4 (parsial, toggle lokal): `show_comments`, `playlist_suggestions`, `hide_search_videos` dibaca langsung oleh layarnya dari prefs; `start_page` (tab pembuka) dari Appearance.
- [x] Fase 4 (drag reorder): handle ≡ + `detectDragGesturesAfterLongPress` hand-rolled di QueuePage (upcoming, commit via `onMove` saat lepas) dan baris playlist sendiri di CollectionScreen (commit via `moveInPlaylist` dengan before-setId yang benar); translasi item + zIndex, auto-scroll 80dp dari tepi dengan kompensasi offset, nonaktif saat find/filter aktif; tombol ↑/↓ dipertahankan sebagai fallback. Tanpa library reorderable (dependensi baru tidak sepadan). Belum diuji gesture-nya di device pada sesi ini — APK uji diserahkan ke pengguna.
- [x] Fase 7 (visualizer): bar spektrum via `audiofx.Visualizer` pada sesi audio player (`AudioSessionHolder` dari service), pref `visualizer` default off, FFT→band murni di `VisualizerBands` (+3 test). Skip-silence tetap opsional/ditunda.
- [x] Fase 4 (hidden + shuffle): `HiddenTracks` (state compose + prefs `hidden_tracks`) — baris lagu redup, menu long-press Hide/Unhide, advance antrean melewati lagu tersembunyi; section Home (termasuk Charts) bisa disembunyikan dari menu ⋮ di judulnya (prefs `hidden_home_sections`); keduanya dikelola di Settings › Hidden content. Shuffle-only-unplayed (`shuffle_unplayed_albums`, default off): kandidat acak dibatasi ke lagu yang belum diputar dalam antrean ini (visited direset saat antrean berganti lewat onSelectTrack). Belum: drag-reorder (gesture kustom), home videos (widescreen), ratings prefs (butuh lookup rating per baris).
- [x] Fase 6 (parsial): aksen bebas via input hex (#RRGGBB, tervalidasi + test), tombol **Test** koneksi proxy (TCP connect ke host:port hasil parse, + test parser), export/import settings file (JSON; kunci sensitif & snapshot antrean dikecualikan dua arah; nilai float dijaga tipenya).
- [x] Fase 6 (tema/background/cache): palet terang diturunkan dari palet gelap preset di `YtmPortTheme` (blend per-channel, +2 test; preset memang dark-skin, tidak ada data light di JSON); opsi background player — `bg_speed` (0 = statis, durasi pulse = 6000/speed), `bg_brightness` (alpha gambar), `bg_dim_bright` (luminansi rata-rata cover > 0,6 → alpha ×0,7 + scrim lebih kuat; luminansi disampel dari bitmap); kartu Cache di About (ukuran audio cache dari disk + clear-on-next-start via marker pref yang diproses service sebelum SimpleCache dibuka, thumbnail cache & log langsung dibersihkan); baris versi yang bisa disalin (app dari PackageManager + `getCoreVersion()`). Audit aksesibilitas: tidak ada IconButton tanpa contentDescription di layar utama yang diperiksa; skala font sistem sudah dihormati Compose (sp) termasuk teks lirik.
- [x] **Fase 2 selesai** (downloads core): ekspor UniFFI baru di `lib.rs` (`download_track` resolve→fetch→cover/lyrics→`downloads::save`, `downloadedTracks`, `deleteDownload`, `downloadIsIndexed`, `downloadTagKept`/`downloadClearKept`/`downloadRelist`/`downloadSetCleanup`) + `downloads::init` di `init_core` (folder `<files>/downloads`); binding Kotlin diregenerasi dari `.so` Android yang dibangun ulang. `Downloads.kt` ditulis ulang di atasnya: daftar = core indexed + legacy `.ts` (tetap bisa diputar/dihapus, tidak dikonversi), Settings › Downloads (format AAC/Opus/MP3, lirik synced/plain/off, folder per-list/per-artist, cleanup), **Keep downloaded** per playlist di `CollectionScreen` (sync otomatis saat dibuka + relist), Library › Downloads menampilkan folder/ukuran dengan share via FileProvider. Batasan yang masih terbuka: progres unduhan kasar (awal/selesai) dan tidak bisa cancel di tengah file (satu panggilan blocking di core); pengelompokan UI per list di Library masih berupa label folder di subtitle, bukan section; `download_liked` otomatis belum dihubungkan. Verifikasi offline hanya pada jalur kode (`localUri` dari file) — belum diuji di device.
- [x] **Fase 2 dituntaskan (0.5.0)**: unduhan core kini streaming per chunk (`download_track` + `downloadProgress`/`downloadCancel` UniFFI, guard atomik) dengan progres byte yang di-poll UI dan cancel di tengah file (tombol player jadi cancel saat berjalan; baris Download-all dapat Cancel); `download_liked` terhubung (saat like, saat start/sync Liked Songs, delete-on-unlike dengan cleanup hanya untuk file hasil like); `keep_downloaded_playlists` global (download playlist menyalakan keep); Library › Downloads dikelompokkan per folder (`Downloads.groupByFolder`). **Bug playback file lokal diperbaiki**: factory data-source ExoPlayer dulu HTTP-only sehingga `file://` gagal dibuka — kini `DefaultDataSource` merutekan skema lokal, MIME eksplisit per ekstensi (.ts legacy termasuk), file hilang → fallback streaming.
- [x] **Di luar scope lama, sekarang selesai (0.5.0)**: sign-in with Google (jendela WebView `GoogleSignInActivity`, panen cookie `SAPISID` saat mendarat di music.youtube.com, cookie device-bound `__Secure-*PSIDRTS` dibuang; dipakai ulang untuk sign-in Spotify/`sp_dc` transfer) dan Sing (model MDX diunduh on-demand dengan verifikasi SHA upstream, ONNX Runtime dibundel via Gradle `onnxruntime-android` karena .so unduhan tidak bisa di-dlopen dari filesDir; separasi in-process di `sing::android`, render WAV di background via MediaExtractor + overlap-add 25%, swap di posisi sama; dilewati di Jam dan level 100%). Belum terverifikasi di device (tidak ada emulator/device di mesin ini) — compile, unit test Kotlin (45+) dan `cargo test` (563) hijau.
- [x] **Perbaikan UI pasca-uji (0.5.0)**: mini-player jadi satu card solid (sebelumnya surface transparan menumpuk di atas background swipe-dismiss dan halaman di belakangnya, terbaca sebagai band tebal beda warna di tengah); tombol download di halaman lirik icon-first (persentase saja saat berjalan, ikon centang saja saat selesai); baris tombol Spotify (Sign in / Save cookie / Refresh) jadi `FlowRow` agar membungkus utuh ke baris berikut di layar sempit, bukan terjepit vertikal.

---

## Fase 0 — Fondasi: refactor aman, test, CI, rilis rapi

Tujuan: perubahan fase berikutnya bisa diverifikasi, bukan coba-coba di device.

1. **Pecah `MainActivity.kt` secara bertahap** (strangler, tanpa ubah perilaku):
   pindahkan per-screen ke file sendiri — `PlayerScreen`, `LyricsPage`,
   `CommentsPage`/`CreditsPage`/`RelatedPage`, `QueuePage`, `CollectionScreen`,
   `HomeScreen`, `SearchScreen`, `LibraryScreen`, `SettingsScreen`, plus state
   bersama (`YtmPortApp`, theme, cache thumbnail). Target akhir: satu file
   ≈ satu layar, maks. ±1.500 baris. **M**
2. **Kebijakan error terpusat** (gantikan `catch {}` senyap):
   - Buat helper `runCore { }` yang mengembalikan `Result` dan mencatat ke log
     aplikasi (file di `cacheDir/logs`, bisa dibagikan dari Settings › About).
   - Error yang berdampak ke user (gagal load, gagal simpan, transfer putus)
     tampil sebagai snackbar/status text yang sudah ada polanya; error
     best-effort (mis. report watchtime, scrobble) tetap senyap tapi tercatat di log.
   - Kumpulkan string status yang tersebar ke satu tempat. **M**
3. **Test Android minimal tapi bermakna**:
   - Unit test Kotlin untuk logika murni: `SpeedDialPins` (JSON round-trip),
     `Downloads.list()` (metadata rusak/hilang), mapping `CoreTrack.toItem()`,
     parsing prefs yang tersimpan.
   - Smoke UI test (Compose testing) untuk alur: buka Home → putar lagu →
     mini-player → buka Queue. **M**
4. **CI** (GitHub Actions): `cargo test -p ytm-core` (target host) +
   build Rust Android (`cargo-ndk`) + `gradle :app:assembleDebug` +
   lint Kotlin. Gagal PR = tidak bisa merge. **S**
5. **Rilis**: wiring signing config (keystore dari secret CI / file lokal yang
   di-gitignore), aktifkan minify+shrink dengan rule UniFFI/JNA yang aman,
   hasilkan AAB selain APK. Verifikasi update-menyilang versi bertanda tangan
   sama. **S** *(prasyarat: backup keystore di luar repo)*

Kriteria lulus fase 0: CI hijau di tiap PR; tidak ada perubahan perilaku
yang teramati; APK release ter-sign bisa di-*update* in-place.

## Fase 1 — Playback & audio (fitur inti, paling sering dipakai)

1. **Audio cache nyata**: pasang `SimpleCache` + `CacheDataSource` di
   `PlaybackService` (saat ini ExoPlayer mengambil stream langsung dari
   proxy core). Tambah batas ukuran (mis. 256 MB/1 GB/pilih) di Settings.
   Manfaat: skip/seek lagu yang sama instan, hemat kuota, seek mundur mulus.
   **M**
2. **Ketahanan stream**: pertahankan jalur proxy loopback yang sudah ada,
   tambahkan: tampilkan `proxy_last_error()` di snackbar saat gagal total
   (sekarang kegagalan hanya di log), retry resolve dengan URL baru saat 403
   sudah ada — verifikasi tidak regresi setelah cache aktif. Uji skenario
   IP berganti (wifi↔seluler) di device. **S–M**
3. **Gapless & antrean**: verifikasi gapless benar-benar tanpa celah pada
   format AAC/Opus (priming AAC adalah sumber celah tersembunyi); ukur dan
   catat hasilnya. Tambahkan **prefetch lagu berikutnya** (resolve stream
   lebih awal) agar skip instan — upstream men-*prefetch* secara bawaan. **M**
4. **MediaSession/Android Auto**: lengkapi metadata sesi (album, art dari
   cache), aksi like terdaftar sebagai custom command bila feasible, dan
   uji di Android Auto (emulator/desktop head unit) — playlist/album harus
   terbrowse, bukan hanya lagu yang sedang diputar. **M**
5. **EQ perangkat diperjelas**: tampilkan jumlah band & rentang frekuensi
   asli HP di Settings (sekarang preset 5-band di-*stretch* diam-diam),
   simpan gain per-preset (bukan hanya "Custom"), dan beri label jujur
   "EQ perangkat" di UI. Tidak mencoba meniru DSP 10-band desktop. **S**
6. **Speed/transpose**: dialog transpose sudah ada; tambahkan toggle
   **keep-pitch ala record** (pitch ikut speed) vs pitch tetap, memakai
   parameter `PlaybackParameters(speed, pitch)` yang sudah diteruskan.
   Ini menyelesaikan satu setting upstream (`keep_pitch`) di atas fitur
   yang sudah ada, bukan DSP baru. **S**
7. **Resume & pick-up queue**: simpan posisi+antrean terakhir (video id,
   urutan, posisi ms, mode repeat/shuffle) ke prefs; saat aplikasi dibuka
   lagi tawarkan/buka otomatis sesuai toggle baru di Settings.
   Memakai pola persist yang sudah ada (`smart_shuffle`, `speed`, dst.). **M**

Kriteria lulus fase 1: putus-jaringan tidak mematikan lagu yang sedang
berjalan dari cache; skip lagu berikutnya terasa instan; reopen aplikasi
memulihkan antrean bila toggle aktif; tidak ada regresi Jam (guest tetap
mengikuti host setelah cache aktif).

## Fase 2 — Downloads setara upstream (mengganti jalan pintas `.ts`)

Pekerjaan terbesar nilainya: `ytm-core/src/downloads.rs` upstream sudah
lengkap (tag, cover, lirik tertanam, format), yang kurang adalah pengawatan
UI-nya. Unduhan Android saat ini sengaja lewat HLS karena jalur file
ditolak 403 di sebagian jaringan (catatan di `Downloads.kt`).

1. **Beralih ke core downloader**: ekspos API unduh core (satu lagu, satu
   koleksi) lewat UniFFI dengan callback progres; hasil akhir file
   `.m4a` (AAC) atau `.opus` ter-tag cover+lirik sesuai pilihan format.
   **L**
2. **UI unduhan**: pilihan format (AAC/Opus/MP3 bila core mendukung), toggle
   lirik tertanam (plain/synced/tanpa), progres per-lagu saat "Download all",
   aksi pause/cancel per antrean bila core mendukung. **M**
3. **Library › Downloads**: kelompokkan per album/playlist (folder per-list),
   tampilkan ukuran, aksi bagikan/hapus; metadata tampil dari tag file,
   bukan hanya sidecar JSON. **M**
4. **Migrasi file lama**: file `.ts` lama tetap bisa diputar dari daftar;
   sediakan konversi sekali jalan ke format baru atau tandai "legacy" —
   jangan hapus diam-diam. **S–M**
5. **Keep-downloaded playlists**: toggle per-playlist "selalu unduh lagu
   baru" + pembersihan lagu yang dikeluarkan dari playlist (opsi cleanup),
   memakai antrean core yang sudah ada. **M**
6. Verifikasi offline: mode pesawat → antrean dari Library › Downloads,
   lagu hasil unduhan di daftar lain (badge), dan tidak ada panggilan
   jaringan untuk file lokal. **S**

Kriteria lulus fase 2: unduhan dapat diputar pemutar eksternal dengan
tag/cover benar; putus jaringan di tengah unduhan bisa dilanjutkan/
diulang tanpa file korup; file `.ts` lama tidak hilang.

## Fase 3 — Lirik: menyelesaikan yang sudah 80%

Karaoke kata-per-kata, multi-source, pencarian manual, lirik kustom,
romanisasi, terjemahan, Romaji/Furigana JP sudah ada dan bagus. Yang kurang
adalah kontrolnya:

1. **Bahasa terjemahan bisa dipilih** (ganti hardcoded "ID"): daftar dari
   `content_languages()` core, tersimpan, dipakai `lyrics_extras()`; label
   tombol mengikuti pilihan. **S**
2. **Timing offset**: slider offset global (±5 dtk) + offset per-lagu,
   tersimpan di core (pola `lyric_song_offsets` upstream), diterapkan ke
   semua sumber tersinkron. **M**
3. **Manajemen sumber**: dialog daftar provider Better Lyrics dari
   `sources.rs` core — aktif/nonaktif per sumber, sumber kustom (tambah
   alamat URL), dan pilihan "ikutkan sumber kustom di unduhan".
   Terjemahan/romanisasi yang berasal dari extras tetap. **M–L**
4. **Preferensi tampilan lirik** (bertahap, urut nilai): *roman-only*,
   *skip translation untuk bahasa tertentu*, skala teks lirik, weight
   font; trim kata/baris tersinkron hanya bila ada sumber yang membutuhkannya.
   Masing-masing satu toggle + persist, mengikuti pola romaji/furigana 0.3.0. **M**
5. **Cache extras**: pastikan romanisasi/terjemahan/furigana ter-cache per
   (lagu, sumber, bahasa) dan tidak ter-refetch saat berganti toggle;
   uji ganti-ganti sumber tidak menghapus offset per-lagu. **S**

Kriteria lulus fase 3: lagu yang liriknya meleset bisa dikoreksi per-lagu
dan koreksinya bertahan setelah aplikasi ditutup; sumber yang dinonaktifkan
tidak pernah muncul; tidak ada lagi string "ID" hardcoded.

## Fase 4 — Library, playlist, pencarian, Home: paritas setting

Fitur-fiturnya sudah ada; yang kurang adalah setting & kelengkapan interaksi:

1. **Speed-dial otoritatif**: pins mengikuti akun secara konsisten (perbaiki
   jalur "best-effort" di `MainActivity.kt:472` — retry saat jaringan pulih,
   tampilkan status sinkron), bukan hanya lokal. **M**
2. **Drag untuk urutan ulang**: ganti tombol panah queue/playlist dengan
   drag-handle (sentuh-tahan) di samping tombol yang sudah ada sebagai
   fallback aksesibilitas. Queue: lokal; playlist: tetap lewat
   `moveInPlaylist`. **M**
3. **Setting konten**:
   - `hide_search_videos`, `home_videos` (+ widescreen) — saring hasil
     pencarian/Home yang sudah ada.
   - `hidden_home_sections` & `hidden_tracks` (sembunyikan shelf/lagu dari Home).
   - `start_page` (Home/Search/Library/Jam) saat aplikasi dibuka.
   - Toggle `comments` (tampilkan/sembunyikan halaman komentar) dan
     toggle `playlist_suggestions` (dialog suggested-songs yang sudah ada). **M**
4. **Rating prefs**: tombol like/dislike di player bisa disembunyikan,
   *dim disliked* di daftar, *skip disliked* saat autoplay/radio,
   konfirmasi saat unlike. **S–M**
5. **Interaksi baris**: `double_click_to_play` → padanan sentuh: ketuk dua
   kali baris tidak langsung memutar (memutar = ketuk biasa), opsi ini
   mengubah perilaku ketukan; `shuffle_unplayed_albums` di menu album.
   **S**
6. **Artist page**: sudah lengkap (releases/video/playlist/similar);
   verifikasi muse lazily-loaded tidak hilang saat scroll cepat dan
   shelf kosong tidak menampilkan judul hantu. **S** (bugfix bila ditemukan)

Kriteria lulus fase 4: semua toggle baru bertahan setelah restart dan
berlaku konsisten di Home/Search/Library/Queue; drag tidak merusak
`setVideoId` playlist milik sendiri.

## Fase 5 — Jam & Transfer Spotify: pengerasan (bukan fitur baru)

1. **Model bertipe**: ganti JSON stringly-typed core→Kotlin dengan record
   UniFFI (`CoreJamState`, `CoreTransferJob`, `CoreTransferDoubt`, dst.)
   agar field hilang = error kompilasi, bukan `optString("")` senyap.
   **L** *(sentuh `ytm-core/src/lib.rs` + `JamTransfer.kt`)*
2. **Status & pemulihan Jam**: tampilkan status koneksi jujur (menghubungkan/
   tersambung/terputus + retry otomatis dengan backoff), dan tab Jam saat
   room berakhir mengarahkan playback kembali ke kendali lokal secara eksplisit.
   **M**
3. **Transfer**: uji skenario putus di tengah (kill aplikasi saat doubt
   menunggu) — resume dari `transfer_resumable()` harus akurat; pesan
   galat per-lagu terlihat, bukan hanya status akhir. **M**
4. Kurangi polling membabi buta: naikkan interval saat tab tidak terlihat/
   layar mati (poll sekarang 1,2–1,5 dtk), tetap responsif saat terlihat. **S**

Kriteria lulus fase 5: dua device/emulator guest mengikuti host termasuk
seek & pause; transfer yang dihentikan paksa bisa dilanjutkan ke playlist
yang sama tanpa duplikat.

## Fase 6 — Tampilan, tema, settings: poles terakhir

1. **Aksen warna bebas**: color-picker (hex + swatches) menggantikan
   7 warna preset; "pilih aksen = hapus tema" dipertahankan. **S**
2. **Tema light-mode**: turunkan palet preset terang (atau terang netral
   dengan aksen preset) agar memilih tema tidak lagi terabaikan di light mode. **M**
3. **Background player**: opsi kecepatan kecerahan animasi cover,
   peredup cover terang (*dim bright covers*), dan mode statis —
   hanya mengontrol animasi yang sudah ada, bukan shader preset penuh. **M**
4. **Settings**:
   - Uji koneksi proxy (tombol *Test*) sebelum menyimpan; pesan galat
     spesifik (scheme/host/port) sesuai upstream.
   - Export/import settings file (JSON) — memakai daftar kunci yang sama
     dengan `settings_file.rs` upstream sebisa mungkin; tidak pernah berisi
     cookie/token.
   - "Clear cache" (thumbnail + audio cache Fase 1) dengan ukuran terpakai.
   - Clear/group: About menampilkan versi core & aplikasi, salin versi. **M**
5. **Konsistensi bahasa UI**: bereskan sisa string Indonesia (":3200",
   ":6068") dan semua string status hardcoded ke katalog satu tempat —
   persiapan i18n (di luar scope, tapi murah dikerjakan sekarang). **S**
6. **Aksesibilitas**: label untuk tombol ikon yang belum punya, target sentuh
   ≥48dp pada kontrol queue/playlist, hormati skala font sistem untuk teks
   lirik. **S–M**

Kriteria lulus fase 6: tidak ada teks UI campuran bahasa; tema terpilih
terlihat sama di dark maupun light; export→import settings di perangkat
baru menghasilkan Settings identik (selain sesi login).

## Fase 7 — Visualizer & sentuhan terakhir (opsional, setelah fase 1–6)

1. **Visualizer bar** dasar memakai `android.media.audiofx.Visualizer`
   pada sesi audio player — bukan porting DSP spectrum upstream.
   Toggle di Settings, hanya berjalan saat Now Playing tampil. **M**
2. **Skip silence**: deteksi hening di akhir lagu melalui encoder core
   yang sudah ada (`stream.rs`) bila biaya CPU terbukti aman; bila tidak,
   fitur ini pindah ke "Di luar scope". **L** *(opsional)*

---

## Urutan rilis yang disarankan

| Rilis | Isi | Catatan |
|---|---|---|
| 0.4.0 | Fase 0 (fondasi) + Fase 1 poin 5–6 (EQ label, keep-pitch) | Tanpa fitur baru yang terlihat besar; rilis aman |
| 0.5.0 | Fase 1 (cache, prefetch, resume) + Fase 3 poin 1–2 (bahasa terjemahan, offset) | Perbaikan paling terasa sehari-hari |
| 0.6.0 | Fase 2 (downloads) | Pekerjaan terbesar; beri waktu migrasi data |
| 0.7.0 | Fase 3 poin 3–4 + Fase 4 | Paritas setting konten |
| 0.8.0 | Fase 5 (Jam/Transfer bertipe) | Risiko regresi tertinggi — uji dua device |
| 0.9.0 | Fase 6 + Fase 7 (opsional) | Poles; siap menuju 1.0 |

## Verifikasi setiap fase (checklist rilis)

- [ ] `cargo test -p ytm-core` hijau; `cargo ndk … build --release` bersih.
- [ ] `gradle :app:lintDebug :app:assembleRelease` hijau (CI).
- [ ] Uji manual device: putar penuh satu lagu, skip, seek, antrean panjang,
      mode pesawat (lagu ter-cache/terunduh), rotasi layar, reopen aplikasi.
- [ ] Uji regresi area yang disentuh fase itu (lirik ↔ downloads ↔ Jam
      paling sering bersinggungan lewat file cache yang sama).
- [ ] `README.md` (bagian "Port status") dan `CHANGELOG.md` diperbarui
      dalam commit yang sama.

## Risiko & catatan

- **Downloads (Fase 2)** adalah satu-satunya fase yang menyentuh data
  pengguna; migrasi wajib non-destruktif dan diuji dengan file `.ts` lama.
- **Refactor monolit (Fase 0)** harus per-file-screen per commit agar
  *bisect* tetap mungkin; jangan digabung dengan perubahan perilaku.
- **Jam bertipe (Fase 5)** mengubah permukaan UniFFI — bindings Kotlin
  harus diregenerasi dan kedua sisi diuji bersama dalam satu rilis.
- Coverage upstream berubah cepat; sebelum Fase 3–4, diff ulang
  `settings_file.rs` dan `locales/en-US/settings.ftl` upstream.

## Di luar scope rencana ini

Fitur yang belum ada sama sekali dan **tidak** dikerjakan di sini:
Last.fm, Discord, casting AirPlay/Chromecast, music-video/canvas,
posting komentar, i18n penuh, solver JS/PO-token (jalur Premium penuh),
DSP desktop (crossfade/normalisasi/reverb/multiband limiter),
server Jam/site upstream, dan seluruh set desktop-only (tray, hotkey,
window chrome, auto-update/Nightly).
