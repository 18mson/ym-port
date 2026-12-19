#[macro_export]
macro_rules! tr {
    ($key:expr) => {
        $key
    };
    ($key:expr, $($rest:tt)*) => {
        String::from($key)
    };
}

pub mod airplay;
pub mod art;
#[path = "audio_android.rs"]
pub mod audio;
pub mod audio_cache;
pub mod backend;
pub mod cache;
pub mod canvas;
pub mod chromecast;
pub mod downloads;
pub mod heatmap;
pub mod hls;
pub mod hook;
pub mod innertube;
#[cfg(not(target_os = "android"))]
pub mod jsc;
#[cfg(target_os = "android")]
#[path = "jsc_android.rs"]
pub mod jsc;
pub mod link;
pub mod locale;
pub mod lyrics;
pub mod lyrics_cache;
pub mod m4a;
pub mod model;
pub mod mp3;
pub mod opus;
pub mod playlist_export;
pub mod proxy;
pub mod quality;
pub mod recognize;
pub mod sing;
pub mod sources;
pub mod sponsorblock;
pub mod stream;
pub mod transfer;
pub mod translate;
pub mod vault;
pub mod video;
pub mod webmusic;
pub mod ytm;
pub mod ytmapi;

pub fn unix_ms() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis() as u64
}

pub fn unix_secs() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs()
}

uniffi::setup_scaffolding!();

pub mod open {
    pub fn url(_u: impl AsRef<std::ffi::OsStr>) -> std::io::Result<()> {
        Ok(())
    }
}

pub mod turnstile {
    pub fn obtain(_profile: &std::path::Path) -> anyhow::Result<Option<String>> {
        Ok(None)
    }
}

pub mod deeplink {
    pub fn parse(_s: &str) -> Option<String> {
        None
    }
}

pub mod themes_site {
    pub fn theme_link(_s: &str) -> Option<String> {
        None
    }
}

pub mod ytdlp {
    use std::path::Path;

    pub type Cancel<'a> = &'a (dyn Fn() -> bool + Send + Sync);

    #[derive(Clone, Copy, PartialEq, Eq)]
    pub enum Format {
        SafariHls,
        Opus,
        File,
    }

    #[derive(Debug)]
    pub struct Cancelled;

    impl std::fmt::Display for Cancelled {
        fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
            f.write_str("cancelled")
        }
    }

    impl std::error::Error for Cancelled {}

    pub fn available() -> bool {
        false
    }

    pub fn remove_leftover_cookies(_data_dir: &Path) {}

    pub struct Found {
        pub url: String,
        pub size: u64,
        pub duration_ms: u64,
        pub user_agent: String,
        pub opus: bool,
        pub replaced: Vec<String>,
        pub itag: Option<u32>,
        pub bitrate: Option<u64>,
    }

    pub async fn resolve(
        _http: &reqwest::Client,
        _data_dir: &Path,
        _cookie: &str,
        _video_id: &str,
        _format: Format,
        _cancel: Cancel<'_>,
    ) -> anyhow::Result<Found> {
        anyhow::bail!("yt-dlp is not available on Android")
    }
}

pub mod login {
    pub fn forget(_profile: &std::path::Path) {}
}

pub mod discord {
    #[derive(Clone, Debug)]
    pub struct Badge {
        pub name: String,
        pub url: String,
    }
}

pub mod theme {
    pub const RED: crate::art::Color32 = crate::art::Color32::from_rgb(255, 0, 51);
}

static DATA_DIR: std::sync::OnceLock<std::path::PathBuf> = std::sync::OnceLock::new();
static CACHE_DIR: std::sync::OnceLock<std::path::PathBuf> = std::sync::OnceLock::new();

pub fn data_dir() -> std::path::PathBuf {
    DATA_DIR
        .get()
        .cloned()
        .unwrap_or_else(|| std::path::PathBuf::from("."))
}

pub fn cache_dir() -> std::path::PathBuf {
    CACHE_DIR
        .get()
        .cloned()
        .unwrap_or_else(data_dir)
}

#[derive(uniffi::Record)]
pub struct CoreTrack {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub duration: String,
    pub thumb_url: String,
    pub album: String,
    /// First artist's channel id, for subscribe/artist pages.
    pub artist_id: String,
    /// The album's browse id, when the listing named one.
    pub album_id: String,
}

/// A page of tracks plus the failure reason, when there was one: an empty
/// `tracks` with a non-empty `error` means the request failed, not that
/// YouTube Music simply had nothing.
#[derive(uniffi::Record)]
pub struct TrackPage {
    pub tracks: Vec<CoreTrack>,
    pub error: String,
    /// Token for the next page, empty when there is none.
    pub continuation: String,
}

#[derive(uniffi::Record)]
pub struct CoreLyricPart {
    pub text: String,
    pub start_ms: i64,
    pub end_ms: i64,
}

#[derive(uniffi::Record)]
pub struct CoreLyricLine {
    pub text: String,
    pub start_ms: i64,
    pub end_ms: i64,
    pub instrumental: bool,
    pub parts: Vec<CoreLyricPart>,
}

/// One lyrics source for a song (Better Lyrics, Unison, BiniLyrics, LRCLib,
/// Legato, Portato, NetEase, YouTube Music, …), best first.
#[derive(uniffi::Record)]
pub struct CoreLyricSource {
    pub provider: String,
    pub provider_key: String,
    /// "word", "line" or "none" (untimed).
    pub sync: String,
    pub language: String,
    pub lines: Vec<CoreLyricLine>,
}

#[derive(uniffi::Record)]
pub struct CoreLyricsSet {
    pub sources: Vec<CoreLyricSource>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreCard {
    /// Browse id for album/playlist/artist cards, video id for song cards.
    pub id: String,
    pub title: String,
    pub subtitle: String,
    pub thumb_url: String,
    /// "album", "playlist", "artist" or "song".
    pub kind: String,
}

#[derive(uniffi::Record)]
pub struct CoreShelf {
    pub title: String,
    /// "songs" (playable rows in `tracks`) or "cards" (in `cards`).
    pub kind: String,
    pub tracks: Vec<CoreTrack>,
    pub cards: Vec<CoreCard>,
}

#[derive(uniffi::Record)]
pub struct CoreHome {
    pub shelves: Vec<CoreShelf>,
    pub error: String,
    /// Token for the next page of home shelves, empty when there is none.
    pub continuation: String,
}

#[derive(uniffi::Record)]
pub struct CoreLibrary {
    pub playlists: Vec<CoreCard>,
    pub albums: Vec<CoreCard>,
    pub artists: Vec<CoreCard>,
    pub history: Vec<CoreTrack>,
    pub uploads: Vec<CoreTrack>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreArtistInfo {
    pub subscribed: bool,
    pub channel_id: String,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreSegment {
    pub start: f64,
    pub end: f64,
    pub video_duration: f64,
}

#[derive(uniffi::Record)]
pub struct CoreSegments {
    pub segments: Vec<CoreSegment>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreHeatmap {
    pub points: Vec<f32>,
    pub secs: f32,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreCredit {
    pub role: String,
    pub names: String,
}

#[derive(uniffi::Record)]
pub struct CoreCredits {
    pub items: Vec<CoreCredit>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreComment {
    pub id: String,
    pub author: String,
    pub text: String,
    pub likes: String,
    pub time_text: String,
}

#[derive(uniffi::Record)]
pub struct CoreCommentPage {
    pub items: Vec<CoreComment>,
    pub continuation: String,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreLyricsExtras {
    pub roman: Vec<String>,
    pub trans: Vec<String>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreMood {
    pub group: String,
    pub title: String,
    pub params: String,
    pub color: i64,
}

#[derive(uniffi::Record)]
pub struct CoreAccount {
    /// Signed-in account/channel name, empty when signed out.
    pub label: String,
    pub error: String,
}

/// A playable stream URL for one track, resolved for direct playback by the
/// platform player (ExoPlayer on Android). `error` is empty on success and
/// holds the reason on failure (with `url` empty), so callers can show it
/// instead of silently doing nothing when a tap produces no sound.
#[derive(uniffi::Record)]
pub struct CoreStream {
    pub url: String,
    pub mime_type: String,
    pub user_agent: String,
    pub itag: u32,
    pub bitrate: u64,
    pub error: String,
}

fn format_duration(secs: Option<u32>) -> String {
    match secs {
        Some(s) if s > 0 => format!("{}:{:02}", s / 60, s % 60),
        _ => String::new(),
    }
}

fn track_to_core(t: &model::Track) -> CoreTrack {
    let artist = t.artists.iter().map(|a| a.name.as_str()).collect::<Vec<_>>().join(", ");
    CoreTrack {
        id: t.id.clone(),
        title: t.title.clone(),
        artist,
        duration: format_duration(t.duration),
        thumb_url: model::pick_thumb(&t.thumbs, 226).map(|th| model::sized(&th.url, 226)).unwrap_or_default(),
        album: t.album.as_ref().map(|l| l.name.clone()).unwrap_or_default(),
        artist_id: t.first_artist_id().map(str::to_owned).unwrap_or_default(),
        album_id: t.album.as_ref().and_then(|l| l.id.clone()).unwrap_or_default(),
    }
}

fn dedupe(tracks: Vec<CoreTrack>) -> Vec<CoreTrack> {
    let mut seen = std::collections::HashSet::new();
    tracks.into_iter().filter(|t| seen.insert(t.id.clone())).collect()
}

fn runtime() -> &'static tokio::runtime::Runtime {
    static RT: std::sync::OnceLock<tokio::runtime::Runtime> = std::sync::OnceLock::new();
    RT.get_or_init(|| tokio::runtime::Runtime::new().expect("tokio runtime"))
}

fn card_to_core(c: &model::Card) -> CoreCard {
    let (id, kind) = match &c.target {
        model::Target::Song(t) => (t.id.clone(), "song".to_owned()),
        model::Target::Album(id) => (id.clone(), "album".to_owned()),
        model::Target::Playlist(id) => (id.clone(), "playlist".to_owned()),
        model::Target::Artist(id) => (id.clone(), "artist".to_owned()),
    };
    CoreCard {
        id,
        title: c.title.clone(),
        subtitle: c.subtitle.clone(),
        thumb_url: model::pick_thumb(&c.thumbs, 226).map(|th| model::sized(&th.url, 226)).unwrap_or_default(),
        kind,
    }
}

fn shelves_to_core(shelves: Vec<model::Shelf>) -> Vec<CoreShelf> {
    shelves
        .into_iter()
        .map(|shelf| match shelf.kind {
            model::ShelfKind::Songs { tracks, .. } => CoreShelf {
                title: shelf.title,
                kind: "songs".into(),
                tracks: dedupe(tracks.iter().map(track_to_core).collect()),
                cards: Vec::new(),
            },
            model::ShelfKind::Cards(cards) => CoreShelf {
                title: shelf.title,
                kind: "cards".into(),
                tracks: Vec::new(),
                cards: cards.iter().map(card_to_core).collect(),
            },
        })
        .filter(|s| !s.tracks.is_empty() || !s.cards.is_empty())
        .collect()
}

fn home_from_result(r: anyhow::Result<ytm::HomePage>) -> CoreHome {
    match r {
        Ok(page) => CoreHome {
            shelves: shelves_to_core(page.shelves),
            error: String::new(),
            continuation: page.continuation.unwrap_or_default(),
        },
        Err(e) => CoreHome { shelves: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
    }
}

/// Home as shelves, as parsed by `ytm::home`: song-row shelves and card
/// shelves (albums, playlists/mixes, artists). Signed-out home is mostly
/// cards, so returning only song shelves would leave Home empty.
#[uniffi::export]
pub fn fetch_home() -> CoreHome {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        home_from_result(ytm::home(&api, None, auth, false).await)
    })
}

/// The next page of home shelves, by the token `fetch_home` returned.
#[uniffi::export]
pub fn fetch_home_more(token: String) -> CoreHome {
    let token = token.trim().to_owned();
    if token.is_empty() {
        return CoreHome { shelves: Vec::new(), error: String::new(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        home_from_result(ytm::home_more(&api, &token, auth, false).await)
    })
}

/// Tracks behind a home/library card: an album, a playlist (incl. mixes),
/// or an artist's top songs.
#[uniffi::export]
pub fn fetch_collection_tracks(id: String, kind: String) -> TrackPage {
    let id = id.trim().to_owned();
    if id.is_empty() {
        return TrackPage { tracks: Vec::new(), error: "no collection selected".into(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        let found = match kind.trim() {
            "album" => ytm::album(&api, &id).await.map(|c| c.tracks),
            "artist" => ytm::artist(&api, &id, auth).await.map(|p| p.top),
            _ => ytm::playlist(&api, &id, auth, None).await.map(|c| c.tracks),
        };
        match found {
            Ok(tracks) => TrackPage { tracks: dedupe(tracks.iter().map(track_to_core).collect()), error: String::new(), continuation: String::new() },
            Err(e) => TrackPage { tracks: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

fn page_from_search(r: anyhow::Result<ytm::SearchPage>) -> TrackPage {
    match r {
        Ok(page) => TrackPage {
            tracks: dedupe(page.tracks.iter().map(track_to_core).collect()),
            error: String::new(),
            continuation: page.continuation.unwrap_or_default(),
        },
        Err(e) => TrackPage { tracks: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
    }
}

#[uniffi::export]
pub fn search_tracks(query: String, videos: bool) -> TrackPage {
    if query.trim().is_empty() {
        return TrackPage { tracks: Vec::new(), error: String::new(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        let found = if videos {
            ytm::search_videos_page(&api, &query, auth).await
        } else {
            ytm::search_songs_page(&api, &query, auth).await
        };
        page_from_search(found)
    })
}

/// The next page of a song/video search, by the token the previous page returned.
#[uniffi::export]
pub fn search_tracks_more(token: String) -> TrackPage {
    let token = token.trim().to_owned();
    if token.is_empty() {
        return TrackPage { tracks: Vec::new(), error: String::new(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        page_from_search(ytm::search_more(&api, &token, auth).await)
    })
}

/// Radio seeded from a track: songs to queue and play next, desktop-style.
#[uniffi::export]
pub fn fetch_radio(video_id: String) -> TrackPage {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return TrackPage { tracks: Vec::new(), error: "no track selected".into(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::radio(&api, &video_id, None, auth, 25).await {
            Ok(tracks) => TrackPage { tracks: dedupe(tracks.iter().map(track_to_core).collect()), error: String::new(), continuation: String::new() },
            Err(e) => TrackPage { tracks: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

/// A song's Related shelves (songs, playlists, artists), as `ytm::related` parses them.
#[uniffi::export]
pub fn fetch_related(video_id: String) -> CoreHome {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return CoreHome { shelves: Vec::new(), error: "no track selected".into(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::related(&api, &video_id, auth).await {
            Ok(shelves) => CoreHome { shelves: shelves_to_core(shelves), error: String::new(), continuation: String::new() },
            Err(e) => CoreHome { shelves: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

/// The signed-in account's library lists: saved playlists, albums and
/// subscribed artists as cards, plus history and uploads as tracks. Parts
/// that fail stay empty; `error` is only set when signed out.
#[uniffi::export]
pub fn fetch_library() -> CoreLibrary {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        if api.account().is_none() {
            return CoreLibrary {
                playlists: Vec::new(),
                albums: Vec::new(),
                artists: Vec::new(),
                history: Vec::new(),
                uploads: Vec::new(),
                error: "Sign-in required".into(),
            };
        }
        let to_cards = |r: anyhow::Result<Vec<model::Card>>| -> Vec<CoreCard> {
            match r {
                Ok(cards) => cards.iter().map(card_to_core).collect(),
                Err(e) => {
                    log::warn!("library list: {e:#}");
                    Vec::new()
                }
            }
        };
        let to_tracks = |r: anyhow::Result<Vec<model::Track>>| -> Vec<CoreTrack> {
            match r {
                Ok(tracks) => dedupe(tracks.iter().map(track_to_core).collect()),
                Err(e) => {
                    log::warn!("library tracks: {e:#}");
                    Vec::new()
                }
            }
        };
        let playlists = to_cards(ytm::saved_playlists(&api).await);
        let albums = to_cards(ytm::saved_albums(&api).await);
        let artists = to_cards(ytm::subscribed_artists(&api).await);
        let history = to_tracks(ytm::history(&api).await);
        let uploads = to_tracks(ytm::uploads(&api).await);
        CoreLibrary { playlists, albums, artists, history, uploads, error: String::new() }
    })
}

/// The account's rating of a song: "like", "dislike", "none", or "error: …"
/// (signed out counts as "none" here only when YouTube answers anonymously;
/// the UI disables rating buttons when signed out).
#[uniffi::export]
pub fn song_rating(video_id: String) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return "none".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        match ytm::song_rating(&api, &video_id).await {
            Ok(Some(ytm::SongRating::Like)) => "like".into(),
            Ok(Some(ytm::SongRating::Dislike)) => "dislike".into(),
            Ok(_) => "none".into(),
            Err(e) => format!("error: {e:#}"),
        }
    })
}

fn write_result(r: anyhow::Result<()>) -> String {
    match r {
        Ok(()) => String::new(),
        Err(e) => format!("{e:#}"),
    }
}

/// Like (`like=true`) or un-like (`like=false`) a song for the account.
/// Returns "" on success, the failure reason otherwise.
#[uniffi::export]
pub fn set_like(video_id: String, like: bool) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return "no track selected".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::set_like(&api, &video_id, like).await)
    })
}

#[uniffi::export]
pub fn set_dislike(video_id: String) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return "no track selected".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::dislike(&api, &video_id).await)
    })
}

/// Whether a song is saved to the library: 1 yes, 0 no, -1 unknown
/// (signed out, or no signed-in listing has shown it yet).
#[uniffi::export]
pub fn song_in_library(video_id: String) -> i64 {
    match ytm::in_library(video_id.trim()) {
        Some(true) => 1,
        Some(false) => 0,
        None => -1,
    }
}

/// Save a song to the library (Library › Songs), or remove it.
#[uniffi::export]
pub fn save_song_to_library(video_id: String, save: bool) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return "no track selected".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::save_song(&api, &video_id, save).await)
    })
}

/// Save an album or playlist to the library, or remove it. Albums are saved
/// by their playlist id, looked up from the album exactly as the desktop does.
#[uniffi::export]
pub fn save_collection_to_library(id: String, kind: String, save: bool) -> String {
    let id = id.trim().to_owned();
    if id.is_empty() {
        return "no collection selected".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let playlist_id = if kind.trim() == "album" {
            match ytm::album_playlist_id(&id) {
                Some(p) => p,
                None => match ytm::album_playlist(&api, &id).await {
                    Ok(p) => p,
                    Err(e) => return format!("{e:#}"),
                },
            }
        } else {
            id.clone()
        };
        write_result(ytm::save_collection(&api, &playlist_id, save).await)
    })
}

/// An artist's subscription state and the channel id subscribe/unsubscribe takes.
#[uniffi::export]
pub fn artist_info(id: String) -> CoreArtistInfo {
    let id = id.trim().to_owned();
    if id.is_empty() {
        return CoreArtistInfo { subscribed: false, channel_id: String::new(), error: "no artist selected".into() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::artist(&api, &id, auth).await {
            Ok(page) => CoreArtistInfo {
                subscribed: page.subscribed,
                channel_id: page.channel_id.unwrap_or(id),
                error: String::new(),
            },
            Err(e) => CoreArtistInfo { subscribed: false, channel_id: id, error: format!("{e:#}") },
        }
    })
}

#[uniffi::export]
pub fn set_subscribe(channel_id: String, on: bool) -> String {
    let channel_id = channel_id.trim().to_owned();
    if channel_id.is_empty() {
        return "no artist selected".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::set_subscribed(&api, &channel_id, on).await)
    })
}

/// Every lyrics source for a track, timed where the source provides timing
/// (word/line sync), mirroring the desktop backend's `fetch_lyrics`: the
/// multi-provider client (Better Lyrics stream, Unison, LRCLib, …) with
/// YouTube Music's own plain lyrics as the last fallback source.
#[uniffi::export]
pub fn get_lyrics_set(
    video_id: String,
    title: String,
    artist: String,
    album: String,
    duration_secs: i64,
) -> CoreLyricsSet {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return CoreLyricsSet { sources: Vec::new(), error: "no track selected".into() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let track = model::Track {
            id: video_id.clone(),
            title: title.clone(),
            artists: if artist.is_empty() {
                Vec::new()
            } else {
                vec![model::Link { name: artist.clone(), id: None }]
            },
            album: (!album.trim().is_empty()).then(|| model::Link { name: album.clone(), id: None }),
            duration: (duration_secs > 0).then_some(duration_secs as u32),
            ..Default::default()
        };
        let (bare_song, main_artist) = ytm::lyrics_names(&track);
        let artist_line = track.artist_line();
        let query = lyrics::Query {
            video_id: &track.id,
            song: &track.title,
            artist: &artist_line,
            album: track.album.as_ref().map(|a| a.name.as_str()),
            duration: track.duration,
            bare_song: &bare_song,
            main_artist: &main_artist,
        };
        let client = lyrics::Client::new(proxy::http(), &data_dir());
        if let Some(custom) = client.load_custom(&video_id) {
            let sources = lyrics_sources_to_core(custom);
            if !sources.is_empty() {
                return CoreLyricsSet { sources, error: String::new() };
            }
        }
        match client.fetch(&query, ytm::lyrics(&api, &video_id)).await {
            Ok(set) => {
                let sources = lyrics_sources_to_core(set);
                let error = if sources.is_empty() {
                    "No lyrics for this song".to_owned()
                } else {
                    String::new()
                };
                CoreLyricsSet { sources, error }
            }
            Err(e) => CoreLyricsSet { sources: Vec::new(), error: format!("{e:#}") },
        }
    })
}

async fn account_label(api: &ytmapi::Api) -> String {
    if api.account().is_none() {
        return String::new();
    }
    match ytm::account(api).await {
        Ok((Some(name), _)) => name,
        Ok(_) => "Signed in".into(),
        Err(_) => "Signed in".into(),
    }
}

#[uniffi::export]
pub fn account_status() -> CoreAccount {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        CoreAccount { label: account_label(&api).await, error: String::new() }
    })
}

/// Sign in with a full browser `Cookie:` header copied from music.youtube.com
/// (it must contain SAPISID). The session is validated with YouTube and then
/// saved by the API in the data dir, like a desktop sign-in.
#[uniffi::export]
pub fn sign_in_with_cookie(cookie: String) -> CoreAccount {
    let cookie = cookie.trim().to_owned();
    if cookie.is_empty() {
        return CoreAccount { label: String::new(), error: "Cookie is empty".into() };
    }
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        match api.session_from_cookie(&cookie).await {
            Ok(session) => {
                if !api.sign_in(session) {
                    return CoreAccount { label: String::new(), error: "couldn't save the sign-in on this device".into() };
                }
                CoreAccount { label: account_label(&api).await, error: String::new() }
            }
            Err(e) => CoreAccount {
                label: String::new(),
                error: format!("{e:#}\nPaste the full Cookie header from a signed-in music.youtube.com tab; it must contain SAPISID."),
            },
        }
    })
}

#[uniffi::export]
pub fn sign_out() -> CoreAccount {
    let api = ytmapi::Api::new(&data_dir());
    api.sign_out();
    CoreAccount { label: String::new(), error: String::new() }
}

fn lyrics_sources_to_core(set: lyrics::LyricsSet) -> Vec<CoreLyricSource> {
    set.sources
        .into_iter()
        .filter(|l| lyrics::usable(l))
        .map(|l| CoreLyricSource {
            provider: l.provider.name().to_owned(),
            provider_key: l.provider.key().to_owned(),
            sync: match l.sync {
                lyrics::Sync::Word => "word".into(),
                lyrics::Sync::Line => "line".into(),
                lyrics::Sync::None => "none".into(),
            },
            language: l.language.unwrap_or_default(),
            lines: l
                .lines
                .into_iter()
                .map(|line| {
                    let end_ms = line.end() as i64;
                    let start_ms = line.start as i64;
                    CoreLyricLine {
                        text: line.text,
                        start_ms,
                        end_ms,
                        instrumental: line.instrumental,
                        parts: line
                            .parts
                            .into_iter()
                            .map(|p| CoreLyricPart {
                                text: p.text,
                                start_ms: p.start as i64,
                                end_ms: (p.start + p.dur) as i64,
                            })
                            .collect(),
                    }
                })
                .collect(),
        })
        .collect()
}

/// Manual lyrics search by user-supplied metadata, as the desktop's
/// `ManualLyricsSearch` does: every source that matches those details,
/// best first, for the user to pick from.
#[uniffi::export]
pub fn manual_lyrics_search(
    video_id: String,
    title: String,
    artist: String,
    album: String,
    duration_secs: i64,
) -> CoreLyricsSet {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return CoreLyricsSet { sources: Vec::new(), error: "no track selected".into() };
    }
    runtime().block_on(async move {
        let client = lyrics::Client::new(proxy::http(), &data_dir());
        let album_ref = (!album.trim().is_empty()).then_some(album.as_str());
        match client
            .search_manual(&video_id, &title, &artist, album_ref, (duration_secs > 0).then_some(duration_secs as u32))
            .await
        {
            Ok(set) => {
                let sources = lyrics_sources_to_core(set);
                let error = if sources.is_empty() {
                    "No lyrics found for those details".to_owned()
                } else {
                    String::new()
                };
                CoreLyricsSet { sources, error }
            }
            Err(e) => CoreLyricsSet { sources: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// Save one found source as this song's custom lyrics (what `load_custom`
/// then serves first), by re-running the manual search and picking `provider_key`.
#[uniffi::export]
pub fn save_custom_lyrics(
    video_id: String,
    title: String,
    artist: String,
    album: String,
    duration_secs: i64,
    provider_key: String,
) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return "no track selected".into();
    }
    runtime().block_on(async move {
        let client = lyrics::Client::new(proxy::http(), &data_dir());
        let album_ref = (!album.trim().is_empty()).then_some(album.as_str());
        let set = match client
            .search_manual(&video_id, &title, &artist, album_ref, (duration_secs > 0).then_some(duration_secs as u32))
            .await
        {
            Ok(s) => s,
            Err(e) => return format!("{e:#}"),
        };
        let Some(found) = set.sources.into_iter().find(|l| l.provider.key() == provider_key) else {
            return "that lyrics source is no longer available".into();
        };
        let keep = lyrics::LyricsSet { sources: vec![found], incomplete: false };
        if let Err(e) = client.save_custom(&video_id, &keep) {
            return format!("{e:#}");
        }
        crate::downloads::save_lyrics(&video_id, &keep);
        String::new()
    })
}

/// Romanization/translation extras for a source's lines, index-aligned with
/// `lines` (empty string where an entry has none). `target` is a language
/// code like "id" or "en".
#[uniffi::export]
pub fn lyrics_extras(
    video_id: String,
    source_key: String,
    lines: Vec<String>,
    target: String,
    translate: bool,
) -> CoreLyricsExtras {
    runtime().block_on(async move {
        let client = translate::Client::new(proxy::http(), &data_dir());
        let key = format!("{video_id}_{source_key}");
        match client.extras(&key, &lines, None, &target, translate).await {
            Some(extras) => CoreLyricsExtras {
                roman: extras.roman.into_iter().map(|o| o.unwrap_or_default()).collect(),
                trans: extras.trans.into_iter().map(|o| o.unwrap_or_default()).collect(),
                error: String::new(),
            },
            None => CoreLyricsExtras { roman: Vec::new(), trans: Vec::new(), error: "no extras".into() },
        }
    })
}

/// SponsorBlock segments to skip for a video (music videos mostly; songs have none).
#[uniffi::export]
pub fn sponsor_segments(video_id: String) -> CoreSegments {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return CoreSegments { segments: Vec::new(), error: "no track selected".into() };
    }
    runtime().block_on(async move {
        match crate::sponsorblock::segments(&proxy::http(), &video_id).await {
            Ok(segs) => CoreSegments {
                segments: segs
                    .into_iter()
                    .map(|s| CoreSegment { start: s.start, end: s.end, video_duration: s.video_duration })
                    .collect(),
                error: String::new(),
            },
            Err(e) => CoreSegments { segments: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// YouTube's "most replayed" graph for a video, for drawing over the seek bar.
#[uniffi::export]
pub fn heatmap(video_id: String) -> CoreHeatmap {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return CoreHeatmap { points: Vec::new(), secs: 0.0, error: "no track selected".into() };
    }
    runtime().block_on(async move {
        match crate::heatmap::fetch(&proxy::http(), &video_id).await {
            Ok(Some(h)) => CoreHeatmap { points: h.points, secs: h.secs, error: String::new() },
            Ok(None) => CoreHeatmap { points: Vec::new(), secs: 0.0, error: String::new() },
            Err(e) => CoreHeatmap { points: Vec::new(), secs: 0.0, error: format!("{e:#}") },
        }
    })
}

/// A song's credits ("View song credits"), as role + names rows.
#[uniffi::export]
pub fn fetch_credits(video_id: String) -> CoreCredits {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return CoreCredits { items: Vec::new(), error: "no track selected".into() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        match ytm::credits(&api, &video_id).await {
            Ok(items) => CoreCredits {
                items: items
                    .into_iter()
                    .map(|c| CoreCredit { role: c.role, names: c.names.join(", ") })
                    .collect(),
                error: String::new(),
            },
            Err(e) => CoreCredits { items: Vec::new(), error: format!("{e:#}") },
        }
    })
}

fn json_texts(v: &serde_json::Value) -> String {
    match v {
        serde_json::Value::String(s) => s.clone(),
        serde_json::Value::Array(a) => a.iter().map(json_texts).collect(),
        serde_json::Value::Object(_) => {
            v.get("simpleText")
                .and_then(|s| s.as_str())
                .map(str::to_owned)
                .or_else(|| v.get("runs").map(json_texts))
                .unwrap_or_default()
        }
        _ => String::new(),
    }
}

fn find_comments(v: &serde_json::Value, out: &mut Vec<CoreComment>) {
    match v {
        serde_json::Value::Object(map) => {
            if let Some(c) = map.get("commentRenderer") {
                let text = c.get("contentText").map(json_texts).unwrap_or_default();
                if !text.trim().is_empty() {
                    out.push(CoreComment {
                        id: c.get("commentId").and_then(|x| x.as_str()).unwrap_or_default().to_owned(),
                        author: c.get("authorText").map(json_texts).unwrap_or_default(),
                        text,
                        likes: c.get("likeCount").map(json_texts).unwrap_or_default(),
                        time_text: c.get("publishedTimeText").map(json_texts).unwrap_or_default(),
                    });
                }
                // Replies nest under this thread; its own renderer is parsed above.
                return;
            }
            for child in map.values() {
                find_comments(child, out);
            }
        }
        serde_json::Value::Array(a) => {
            for child in a {
                find_comments(child, out);
            }
        }
        _ => {}
    }
}

fn find_continuation(v: &serde_json::Value) -> Option<String> {
    match v {
        serde_json::Value::Object(map) => {
            if let Some(tok) = map
                .get("continuationCommand")
                .and_then(|c| c.get("token"))
                .and_then(|t| t.as_str())
            {
                return Some(tok.to_owned());
            }
            for child in map.values() {
                if let Some(t) = find_continuation(child) {
                    return Some(t);
                }
            }
            None
        }
        serde_json::Value::Array(a) => a.iter().find_map(find_continuation),
        _ => None,
    }
}

fn comments_page_from(v: &serde_json::Value) -> CoreCommentPage {
    let mut items = Vec::new();
    find_comments(v, &mut items);
    CoreCommentPage {
        items,
        continuation: find_continuation(v).unwrap_or_default(),
        error: String::new(),
    }
}

/// First page of a song's comments, read-only.
#[uniffi::export]
pub fn fetch_comments(video_id: String) -> CoreCommentPage {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return CoreCommentPage { items: Vec::new(), continuation: String::new(), error: "no track selected".into() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::comments(&api, &video_id, auth).await {
            Ok(Some(v)) => comments_page_from(&v),
            Ok(None) => CoreCommentPage { items: Vec::new(), continuation: String::new(), error: "Comments are turned off for this song".into() },
            Err(e) => CoreCommentPage { items: Vec::new(), continuation: String::new(), error: format!("{e:#}") },
        }
    })
}

/// The next page of comments, by the token the previous page returned.
#[uniffi::export]
pub fn fetch_comments_more(token: String) -> CoreCommentPage {
    let token = token.trim().to_owned();
    if token.is_empty() {
        return CoreCommentPage { items: Vec::new(), continuation: String::new(), error: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match api.call("next", serde_json::json!({ "continuation": token }), auth).await {
            Ok(v) => comments_page_from(&v),
            Err(e) => CoreCommentPage { items: Vec::new(), continuation: String::new(), error: format!("{e:#}") },
        }
    })
}

/// Moods & genres groups for Search's "Jelajahi Suasana", flattened with their group title.
#[uniffi::export]
pub fn fetch_moods() -> Vec<CoreMood> {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::moods(&api, auth).await {
            Ok(groups) => groups
                .into_iter()
                .flat_map(|g| {
                    let group = g.title.clone();
                    g.moods
                        .into_iter()
                        .map(move |m| CoreMood {
                            group: group.clone(),
                            title: m.title,
                            params: m.params,
                            color: m.color as i64,
                        })
                        .collect::<Vec<_>>()
                })
                .collect(),
            Err(e) => {
                log::warn!("moods: {e:#}");
                Vec::new()
            }
        }
    })
}

/// One mood's page: shelves of playlists, as home shelves.
#[uniffi::export]
pub fn fetch_mood(params: String) -> CoreHome {
    let params = params.trim().to_owned();
    if params.is_empty() {
        return CoreHome { shelves: Vec::new(), error: "no mood selected".into(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::mood(&api, &params, auth).await {
            Ok(page) => CoreHome { shelves: shelves_to_core(page.shelves), error: String::new(), continuation: String::new() },
            Err(e) => CoreHome { shelves: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

/// One track by video id (a pasted/deep link): its listing rows resolved to a `Track`.
#[uniffi::export]
pub fn fetch_track(video_id: String) -> TrackPage {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() {
        return TrackPage { tracks: Vec::new(), error: "no track selected".into(), continuation: String::new() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::song(&api, &video_id, auth).await {
            Ok(Some(t)) => TrackPage { tracks: vec![track_to_core(&t)], error: String::new(), continuation: String::new() },
            Ok(None) => TrackPage { tracks: Vec::new(), error: "track not found".into(), continuation: String::new() },
            Err(e) => TrackPage { tracks: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

fn sts_player_id(iframe: &str) -> Option<String> {
    iframe.match_indices("player").find_map(|(i, _)| {
        let rest = iframe[i + 6..].trim_start_matches(['\\', '/']);
        let id = rest.get(..8)?;
        (id.bytes().all(|b| b.is_ascii_hexdigit()) && rest[8..].starts_with(['\\', '/'])).then(|| id.to_owned())
    })
}

fn sts_signature_timestamp(base: &str) -> Option<u32> {
    ["signatureTimestamp", "sts"].iter().find_map(|key| {
        base.match_indices(key).find_map(|(i, _)| {
            let rest = base[i + key.len()..].trim_start().strip_prefix(':')?.trim_start();
            let digits: String = rest.chars().take_while(char::is_ascii_digit).collect();
            (digits.len() == 5).then(|| digits.parse().ok()).flatten()
        })
    })
}

async fn fetch_sts(http: &reqwest::Client) -> Option<u32> {
    static CACHE: std::sync::OnceLock<std::sync::Mutex<Option<(u32, std::time::Instant)>>> = std::sync::OnceLock::new();
    let slot = CACHE.get_or_init(|| std::sync::Mutex::new(None));
    if let Some((sts, at)) = *slot.lock().unwrap_or_else(|e| e.into_inner()) {
        if at.elapsed() < std::time::Duration::from_secs(3600) {
            return Some(sts);
        }
    }
    let iframe = http.get("https://www.youtube.com/iframe_api").send().await.ok()?.error_for_status().ok()?.text().await.ok()?;
    let id = sts_player_id(&iframe)?;
    let base = http
        .get(format!("https://www.youtube.com/s/player/{id}/player_ias.vflset/en_US/base.js"))
        .send()
        .await
        .ok()?
        .error_for_status()
        .ok()?
        .text()
        .await
        .ok()?;
    let sts = sts_signature_timestamp(&base)?;
    *slot.lock().unwrap_or_else(|e| e.into_inner()) = Some((sts, std::time::Instant::now()));
    Some(sts)
}

type WatchStore = std::collections::HashMap<String, (ytm::Watchtime, std::time::Instant, f64)>;

fn watch_store() -> &'static std::sync::Mutex<WatchStore> {
    static STORE: std::sync::OnceLock<std::sync::Mutex<WatchStore>> = std::sync::OnceLock::new();
    STORE.get_or_init(|| std::sync::Mutex::new(std::collections::HashMap::new()))
}

/// Start reporting a signed-in play (watch history): asks YouTube for the
/// stats URL with the current signature timestamp, best-effort. No-op when
/// signed out. Returns "" or a failure reason (callers may ignore it).
#[uniffi::export]
pub fn report_play_start(video_id: String) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return String::new();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        if api.account().is_none() {
            return String::new();
        }
        let sts = fetch_sts(&proxy::http()).await;
        match ytm::report_play(&api, &video_id, sts).await {
            Ok(w) => {
                watch_store()
                    .lock()
                    .unwrap_or_else(|e| e.into_inner())
                    .insert(video_id, (w, std::time::Instant::now(), 0.0));
                String::new()
            }
            Err(e) => format!("{e:#}"),
        }
    })
}

/// Report listening progress since the last report; `last=true` on track end
/// or switch flushes and forgets the session.
#[uniffi::export]
pub fn report_watchtime_now(video_id: String, position_secs: f64, last: bool) -> String {
    let video_id = video_id.trim().to_owned();
    runtime().block_on(async move {
        let entry = watch_store().lock().unwrap_or_else(|e| e.into_inner()).remove(&video_id);
        let Some((w, started, from)) = entry else {
            return String::new();
        };
        let api = ytmapi::Api::new(&data_dir());
        let result = ytm::report_watchtime(&api, &w, from, position_secs.max(from), started.elapsed().as_secs_f64(), last).await;
        if !last {
            watch_store()
                .lock()
                .unwrap_or_else(|e| e.into_inner())
                .insert(video_id, (w, started, position_secs.max(from)));
        }
        write_result(result)
    })
}


fn stream_failed(error: String) -> CoreStream {
    CoreStream {
        url: String::new(),
        mime_type: String::new(),
        user_agent: String::new(),
        itag: 0,
        bitrate: 0,
        error,
    }
}

fn stream_ok(s: innertube::Stream, user_agent: &str) -> CoreStream {
    CoreStream {
        mime_type: if s.opus { "audio/webm" } else { "audio/mp4" }.to_owned(),
        url: s.url,
        user_agent: user_agent.to_owned(),
        itag: s.itag,
        bitrate: s.bitrate.unwrap_or(0),
        error: String::new(),
    }
}

/// A reqwest client like `proxy::http`, but with the given hosts pinned to
/// their IPv4 address. googlevideo binds stream URLs to the egress IP that
/// resolved them; if the player call leaves over IPv4 and the media fetch
/// over IPv6 (DNS ordering can differ per host on Android), the fetch is
/// rejected with 403. Pinning both sides to IPv4 keeps them consistent.
/// HTTP/1.1 only: after IPv4 pinning, h2 fetches from Android still got
/// 403 from googlevideo edges that serve plain HTTP/1.1 fetches fine
/// (verified from the device itself with its system curl).
fn ipv4_client(hosts: &[&str]) -> reqwest::Client {
    use std::net::ToSocketAddrs;
    let mut b = reqwest::Client::builder()
        .connect_timeout(std::time::Duration::from_secs(15))
        .read_timeout(std::time::Duration::from_secs(30))
        .http1_only()
        .user_agent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36");
    for host in hosts {
        if let Ok(mut addrs) = format!("{host}:443").to_socket_addrs() {
            if let Some(v4) = addrs.find(|a| a.is_ipv4()) {
                b = b.resolve(host, v4);
            }
        }
    }
    b.build().unwrap_or_default()
}

/// Per-host cached client for upstream media fetches (hosts vary per video,
/// and a fresh client per range request would lose connection pooling).
fn stream_client_for(url: &str) -> reqwest::Client {
    static CLIENTS: std::sync::OnceLock<std::sync::Mutex<std::collections::HashMap<String, reqwest::Client>>> =
        std::sync::OnceLock::new();
    let host = url::Url::parse(url)
        .ok()
        .and_then(|u| u.host_str().map(str::to_owned))
        .unwrap_or_default();
    let cache = CLIENTS.get_or_init(|| std::sync::Mutex::new(std::collections::HashMap::new()));
    if let Some(c) = cache.lock().unwrap_or_else(|e| e.into_inner()).get(&host) {
        return c.clone();
    }
    let client = ipv4_client(&[&host]);
    cache
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .insert(host, client.clone());
    client
}

/// Resolve a track id to a stream, as [`resolve_stream_url`] does, but as a
/// plain async fn returning the `innertube` stream and the User-Agent it was
/// resolved with, for the loopback proxy below to fetch with.
async fn resolve_inner(video_id: &str, quality: &str) -> Result<(innertube::Stream, String), String> {
    let (primary, secondary) = match quality.trim() {
        "opus" => (innertube::Want::Opus, innertube::Want::Play),
        "best" => (innertube::Want::Play, innertube::Want::Aac),
        _ => (innertube::Want::Aac, innertube::Want::Play),
    };
    let api = ytmapi::Api::new(&data_dir());
    let http = ipv4_client(&["www.youtube.com"]);
    let vd = api
        .visitor_data(false)
        .await
        .map_err(|e| format!("couldn't get a visitor ID: {e:#}"))?;
    // visionOS in the preferred format, then one retry with a fresh visitor
    // ID (a stale/flagged one is the usual cause of a refusal), mirroring
    // `backend.rs::visionos_stream`.
    let mut errors: Vec<String> = Vec::new();
    match innertube::audio_stream(&http, video_id, &vd, primary).await {
        Ok(s) => return Ok((s, innertube::UA.to_owned())),
        Err(e) => errors.push(format!("{e:#}")),
    }
    if let Ok(fresh) = api.visitor_data(true).await {
        match innertube::audio_stream(&http, video_id, &fresh, primary).await {
            Ok(s) => return Ok((s, innertube::UA.to_owned())),
            Err(e) => errors.push(format!("{e:#}")),
        }
    }
    match innertube::audio_stream(&http, video_id, &vd, secondary).await {
        Ok(s) => return Ok((s, innertube::UA.to_owned())),
        Err(e) => errors.push(format!("{e:#}")),
    }
    match innertube::ios_producer_audio_stream(&http, video_id, &vd).await {
        Ok(s) => return Ok((s, innertube::IOS_PRODUCER_UA.to_owned())),
        Err(e) => errors.push(format!("iOS Producer: {e:#}")),
    }
    match innertube::android_vr_audio_stream(&http, video_id, &vd).await {
        Ok(s) => Ok((s, innertube::ANDROID_VR_UA.to_owned())),
        Err(e) => {
            errors.push(format!("AndroidVR: {e:#}"));
            Err(errors.join("; "))
        }
    }
}

/// Resolve a track id (a YouTube video id) to a direct audio stream URL.
///
/// Uses the anonymous InnerTube clients in `innertube` (visionOS first, iOS
/// Producer as fallback): they return plain, unciphered URLs that need
/// neither the JS signature/`n` solver (stubbed out on Android, see
/// `jsc_android.rs`) nor a PO token or sign-in. This is the same path the
/// desktop backend takes for everyone except signed-in Premium accounts
/// (`backend.rs::visionos_stream`).
///
/// `quality` is the caller's preference: "aac" (the default here: AAC-LC in
/// MP4, which every Android decoder handles), "opus" (Opus in WebM first) or
/// "best". Whichever is preferred, the others are tried as fallbacks before
/// giving up, ending with iOS Producer (what plays Made-for-Kids songs).
///
/// Note for Android playback: handing this URL to another HTTP stack than
/// the one that resolved it (ExoPlayer's) often ends in HTTP 403, because
/// googlevideo binds the URL to the egress IP/connection family that asked
/// for it and mobile egress IPs rotate between connections. Prefer
/// [`start_stream_proxy`], which resolves and fetches in this same process.
#[uniffi::export]
pub fn resolve_stream_url(video_id: String, quality: String) -> CoreStream {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return stream_failed("no track selected".into());
    }
    runtime().block_on(async move {
        match resolve_inner(&video_id, &quality).await {
            Ok((s, ua)) => stream_ok(s, &ua),
            Err(e) => stream_failed(e),
        }
    })
}

// ---- Loopback stream proxy ---------------------------------------------------
//
// ExoPlayer plays `http://127.0.0.1:<port>/s/<token>`; each request is
// resolved fresh here and fetched with the same reqwest client, moments
// apart, and a 403 from googlevideo (expired or IP-mismatched URL) is
// retried with a newly resolved URL instead of failing playback. Range
// requests are passed through, so seeking works.

static PROXY_PORT: std::sync::OnceLock<u16> = std::sync::OnceLock::new();

/// Resolved HLS audio for a token: segment URLs in play order, with each
/// segment's duration in seconds for the playlist we generate.
#[derive(Clone)]
struct HlsState {
    segments: Vec<String>,
    durations: Vec<f64>,
}

/// token -> (video_id, quality, last resolved upstream file URL with when, HLS state)
/// The resolved URL is reused across the player's range requests (each
/// would otherwise pay a fresh resolve); a 403 clears it and re-resolves.
type ProxyEntry = (String, String, Option<(String, bool, String, std::time::Instant)>, Option<HlsState>);

fn proxy_tokens() -> &'static std::sync::Mutex<std::collections::HashMap<String, ProxyEntry>> {
    static TOKENS: std::sync::OnceLock<std::sync::Mutex<std::collections::HashMap<String, ProxyEntry>>> =
        std::sync::OnceLock::new();
    TOKENS.get_or_init(|| std::sync::Mutex::new(std::collections::HashMap::new()))
}

fn lock_tokens() -> std::sync::MutexGuard<'static, std::collections::HashMap<String, ProxyEntry>> {
    proxy_tokens().lock().unwrap_or_else(|e| e.into_inner())
}

static LAST_PROXY_ERROR: std::sync::OnceLock<std::sync::Mutex<String>> = std::sync::OnceLock::new();

fn set_last_proxy_error(msg: &str) {
    let slot = LAST_PROXY_ERROR.get_or_init(|| std::sync::Mutex::new(String::new()));
    *slot.lock().unwrap_or_else(|e| e.into_inner()) = msg.to_owned();
}

/// The most recent proxy failure detail (resolve error, upstream status and
/// the URL's `ip=`), for the UI to show instead of a bare 502.
#[uniffi::export]
pub fn proxy_last_error() -> String {
    match LAST_PROXY_ERROR.get() {
        Some(slot) => slot.lock().unwrap_or_else(|e| e.into_inner()).clone(),
        None => String::new(),
    }
}

fn ensure_proxy() -> u16 {
    if let Some(p) = PROXY_PORT.get() {
        return *p;
    }
    // Serialize first-time startup so concurrent first calls bind only once.
    static INIT_LOCK: std::sync::OnceLock<std::sync::Mutex<()>> = std::sync::OnceLock::new();
    let _guard = INIT_LOCK
        .get_or_init(|| std::sync::Mutex::new(()))
        .lock()
        .unwrap_or_else(|e| e.into_inner());
    if let Some(p) = PROXY_PORT.get() {
        return *p;
    }
    // The listener must be created inside the Tokio runtime: registering a
    // std listener with `from_std` from a plain (Kotlin IO) thread fails
    // with "there is no reactor running". No expect()s either: any failure
    // must degrade to an empty URL (shown as an error), never a crash.
    let port = runtime().block_on(async {
        match tokio::net::TcpListener::bind("127.0.0.1:0").await {
            Ok(listener) => {
                let port = listener.local_addr().map(|a| a.port()).unwrap_or(0);
                tokio::spawn(async move {
                    loop {
                        match listener.accept().await {
                            Ok((socket, _)) => {
                                tokio::spawn(handle_proxy_conn(socket));
                            }
                            Err(_) => continue,
                        }
                    }
                });
                port
            }
            Err(e) => {
                log::error!("stream proxy: bind failed: {e}");
                0
            }
        }
    });
    if port != 0 {
        let _ = PROXY_PORT.set(port);
    }
    *PROXY_PORT.get().unwrap_or(&port)
}

/// Register a track with the loopback proxy and return its local URL for the
/// platform player. Resolution happens lazily on the first request, so this
/// returns immediately; failures surface as playback errors with the reason
/// in the proxy's response, not as a long wait before playback starts.
#[uniffi::export]
pub fn start_stream_proxy(video_id: String, quality: String) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return String::new();
    }
    let Some((port, token)) = register_proxy_token(video_id, quality) else {
        return String::new();
    };
    format!("http://127.0.0.1:{port}/s/{token}")
}

/// Register a track for HLS playback and return the proxy's playlist URL.
/// The player (told the URL is HLS) fetches the generated media playlist
/// and then each segment through `/hseg/…`, where the proxy resolves and
/// retries fresh segment URLs exactly like the file path. This is the
/// fallback for networks where visionOS file URLs are refused or cut off
/// (`innertube::hls_audio`, as in the desktop backend).
#[uniffi::export]
pub fn start_hls_proxy(video_id: String) -> String {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return String::new();
    }
    let Some((port, token)) = register_proxy_token(video_id, "aac".into()) else {
        return String::new();
    };
    format!("http://127.0.0.1:{port}/h/{token}")
}

fn register_proxy_token(video_id: String, quality: String) -> Option<(u16, String)> {
    let port = ensure_proxy();
    if port == 0 {
        return None;
    }
    // Counter + clock + pid: unique enough for a token, and unlike a UUID it
    // cannot panic when the platform RNG is unavailable.
    static COUNTER: std::sync::atomic::AtomicU64 = std::sync::atomic::AtomicU64::new(0);
    let n = COUNTER.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_nanos() as u64)
        .unwrap_or(0);
    let token = format!("{:x}{:x}{:x}", nanos, std::process::id(), n);
    lock_tokens().insert(token.clone(), (video_id, quality, None, None));
    Some((port, token))
}

async fn proxy_respond(socket: &mut tokio::net::TcpStream, status: u16, reason: &str, body: &[u8]) {
    proxy_respond_typed(socket, status, reason, "text/plain", body).await
}

async fn proxy_respond_typed(socket: &mut tokio::net::TcpStream, status: u16, reason: &str, content_type: &str, body: &[u8]) {
    use tokio::io::AsyncWriteExt;
    let head = format!(
        "HTTP/1.1 {status} {reason}\r\nContent-Type: {content_type}\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",
        body.len()
    );
    let _ = socket.write_all(head.as_bytes()).await;
    let _ = socket.write_all(body).await;
    let _ = socket.flush().await;
}

/// 502 carrying the failure detail in the reason phrase, so the player's
/// error text (and the UI) show the actual upstream problem, not just 502.
async fn bad_gateway(socket: &mut tokio::net::TcpStream, msg: &str) {
    let detail: String = msg
        .chars()
        .map(|c| if c.is_ascii() && !c.is_control() { c } else { ' ' })
        .take(110)
        .collect();
    proxy_respond(socket, 502, &format!("Bad Gateway: {detail}"), msg.as_bytes()).await;
}

/// Cap an upstream `Range` to 512 KiB: some networks refuse or cut visionOS
/// file URLs when a large range is asked for in one request (the desktop
/// backend fetches in 256 KiB blocks for the same reason; see `stream.rs`).
/// A shorter 206 response is valid HTTP, and the player simply asks for the
/// next chunk afterwards.
fn cap_range(range: &str) -> String {
    const CAP: u64 = 512 * 1024;
    let Some(rest) = range.strip_prefix("bytes=") else {
        return range.to_owned();
    };
    if rest.starts_with('-') {
        return range.to_owned();
    }
    let mut parts = rest.splitn(2, '-');
    let start: u64 = parts.next().and_then(|s| s.trim().parse().ok()).unwrap_or(0);
    let end: Option<u64> = parts.next().and_then(|s| s.trim().parse().ok());
    let capped_end = start + CAP - 1;
    match end {
        Some(e) if e <= capped_end => range.to_owned(),
        _ => format!("bytes={start}-{capped_end}"),
    }
}

async fn resolve_hls(video_id: &str) -> Result<HlsState, String> {
    let api = ytmapi::Api::new(&data_dir());
    let vd = api
        .visitor_data(false)
        .await
        .map_err(|e| format!("couldn't get a visitor ID: {e:#}"))?;
    let http = ipv4_client(&["www.youtube.com"]);
    let hls = innertube::hls_audio(&http, video_id, &vd)
        .await
        .map_err(|e| format!("{e:#}"))?;
    let starts: Vec<f64> = hls.segments.iter().map(|(at, _)| *at).collect();
    let segments: Vec<String> = hls.segments.iter().map(|(_, u)| u.clone()).collect();
    let total = hls.duration_ms as f64 / 1000.0;
    let durations = starts
        .iter()
        .enumerate()
        .map(|(i, at)| {
            let next = starts.get(i + 1).copied().unwrap_or(total);
            (next - at).max(0.1)
        })
        .collect();
    Ok(HlsState { segments, durations })
}

async fn hls_state_for(token: &str, video_id: &str) -> Result<HlsState, String> {
    if let Some(state) = lock_tokens().get(token).and_then(|e| e.3.clone()) {
        return Ok(state);
    }
    let state = resolve_hls(video_id).await?;
    if let Some(entry) = lock_tokens().get_mut(token) {
        entry.3 = Some(state.clone());
    }
    Ok(state)
}

async fn handle_hls_playlist(socket: &mut tokio::net::TcpStream, token: &str, host: &str) {
    let Some((video_id, ..)) = lock_tokens().get(token).cloned() else {
        proxy_respond(socket, 404, "Not Found", b"unknown stream token").await;
        return;
    };
    match hls_state_for(token, &video_id).await {
        Ok(state) => {
            let target = state
                .durations
                .iter()
                .cloned()
                .fold(0f64, f64::max)
                .ceil()
                .max(1.0) as u64;
            let mut body = format!(
                "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:{target}\n#EXT-X-MEDIA-SEQUENCE:0\n"
            );
            for (i, dur) in state.durations.iter().enumerate() {
                body += &format!("#EXTINF:{dur:.3},\nhttp://{host}/hseg/{token}/{i}\n");
            }
            body += "#EXT-X-ENDLIST\n";
            set_last_proxy_error("");
            proxy_respond_typed(socket, 200, "OK", "application/vnd.apple.mpegurl", body.as_bytes()).await;
        }
        Err(e) => {
            let detail = format!("hls resolve {video_id}: {e}");
            log::warn!("proxy {detail}");
            set_last_proxy_error(&detail);
            bad_gateway(socket, &detail).await;
        }
    }
}

async fn handle_hseg(socket: &mut tokio::net::TcpStream, token: &str, idx: usize) {
    use futures_util::StreamExt;
    use tokio::io::AsyncWriteExt;

    let mut last_err = String::from("no upstream attempt");
    for attempt in 0..3 {
        let Some((video_id, ..)) = lock_tokens().get(token).cloned() else {
            proxy_respond(socket, 404, "Not Found", b"unknown stream token").await;
            return;
        };
        let state = match hls_state_for(token, &video_id).await {
            Ok(s) => s,
            Err(e) => {
                log::warn!("proxy hseg resolve {video_id} attempt {attempt}: {e}");
                set_last_proxy_error(&format!("hls resolve {video_id}: {e}"));
                last_err = e;
                continue;
            }
        };
        let Some(url) = state.segments.get(idx) else {
            proxy_respond(socket, 404, "Not Found", b"segment index out of range").await;
            return;
        };
        let url = url.clone();
        let resp = match stream_client_for(&url)
            .get(&url)
            .header("User-Agent", innertube::UA)
            .send()
            .await
        {
            Ok(r) => r,
            Err(e) => {
                log::warn!("proxy hseg {video_id} seg {idx} attempt {attempt} send error: {e:#}");
                set_last_proxy_error(&format!("hls segment {video_id}: {e:#}"));
                last_err = format!("{e:#}");
                if let Some(entry) = lock_tokens().get_mut(token) {
                    entry.3 = None;
                }
                continue;
            }
        };
        if resp.status().as_u16() == 403 {
            log::warn!("proxy hseg {video_id} seg {idx} attempt {attempt}: upstream 403");
            last_err = format!("upstream HTTP 403 for hls segment of {video_id}");
            set_last_proxy_error(&last_err);
            if let Some(entry) = lock_tokens().get_mut(token) {
                entry.3 = None;
            }
            continue;
        }
        let status = resp.status();
        let reason = status.canonical_reason().unwrap_or("Status");
        let mut head = format!("HTTP/1.1 {} {}\r\n", status.as_u16(), reason);
        let mut has_ct = false;
        for (name, value) in resp.headers().iter() {
            let n = name.as_str();
            if ["content-type", "content-length"].iter().any(|h| n.eq_ignore_ascii_case(h)) {
                if n.eq_ignore_ascii_case("content-type") {
                    has_ct = true;
                }
                if let Ok(v) = value.to_str() {
                    head += &format!("{n}: {v}\r\n");
                }
            }
        }
        if !has_ct {
            head += "Content-Type: video/MP2T\r\n";
        }
        head += "Connection: close\r\n\r\n";
        if socket.write_all(head.as_bytes()).await.is_err() {
            return;
        }
        let mut body = resp.bytes_stream();
        while let Some(chunk) = body.next().await {
            match chunk {
                Ok(bytes) => {
                    if socket.write_all(&bytes).await.is_err() {
                        return;
                    }
                }
                Err(_) => break,
            }
        }
        let _ = socket.flush().await;
        set_last_proxy_error("");
        return;
    }
    bad_gateway(socket, &last_err).await;
}

async fn handle_proxy_conn(mut socket: tokio::net::TcpStream) {
    use futures_util::StreamExt;
    use tokio::io::{AsyncReadExt, AsyncWriteExt};

    // Request head, up to the blank line.
    let mut req: Vec<u8> = Vec::with_capacity(4096);
    let mut buf = [0u8; 4096];
    loop {
        match socket.read(&mut buf).await {
            Ok(0) | Err(_) => return,
            Ok(n) => {
                req.extend_from_slice(&buf[..n]);
                if req.windows(4).any(|w| w == b"\r\n\r\n") || req.len() > 65536 {
                    break;
                }
            }
        }
    }
    let text = String::from_utf8_lossy(&req);
    let mut lines = text.lines();
    let first = lines.next().unwrap_or_default();
    let mut parts = first.split_whitespace();
    let method = parts.next().unwrap_or("GET").to_owned();
    let path = parts.next().unwrap_or_default();
    let headers: Vec<(String, String)> = lines
        .filter_map(|l| l.split_once(':').map(|(k, v)| (k.trim().to_string(), v.trim().to_string())))
        .collect();
    let range: Option<String> = headers
        .iter()
        .find(|(k, _)| k.eq_ignore_ascii_case("range"))
        .map(|(_, v)| v.clone());
    let host: String = headers
        .iter()
        .find(|(k, _)| k.eq_ignore_ascii_case("host"))
        .map(|(_, v)| v.clone())
        .unwrap_or_else(|| format!("127.0.0.1:{}", PROXY_PORT.get().copied().unwrap_or(0)));

    // HLS routes: playlist and segments (see `start_hls_proxy`).
    if let Some(rest) = path.strip_prefix("/hseg/") {
        let mut it = rest.split('/');
        let seg_token = it.next().unwrap_or_default().to_owned();
        let idx: usize = it.next().and_then(|s| s.parse().ok()).unwrap_or(usize::MAX);
        handle_hseg(&mut socket, &seg_token, idx).await;
        return;
    }
    if let Some(rest) = path.strip_prefix("/h/") {
        let hls_token = rest.split('/').next().unwrap_or_default().to_owned();
        handle_hls_playlist(&mut socket, &hls_token, &host).await;
        return;
    }

    let token = path
        .strip_prefix("/s/")
        .unwrap_or_default()
        .split(|c| c == '/' || c == '?')
        .next()
        .unwrap_or_default()
        .to_owned();
    let Some((video_id, quality, mut cached_upstream, _)) =
        lock_tokens().get(&token).cloned()
    else {
        proxy_respond(&mut socket, 404, "Not Found", b"unknown stream token").await;
        return;
    };

    let mut last_err = String::from("no upstream attempt");
    for _attempt in 0..3 {
        // Reuse the last resolved URL for two minutes (a player's many range
        // requests shouldn't each pay a resolve); a 403 below clears it.
        let (url, opus, ua) = match &cached_upstream {
            Some((u, op, ua, at)) if at.elapsed() < std::time::Duration::from_secs(120) => {
                (u.clone(), *op, ua.clone())
            }
            _ => match resolve_inner(&video_id, &quality).await {
                Ok((s, ua)) => {
                    let fresh = (s.url.clone(), s.opus, ua.clone(), std::time::Instant::now());
                    cached_upstream = Some(fresh.clone());
                    if let Some(entry) = lock_tokens().get_mut(&token) {
                        entry.2 = Some(fresh);
                    }
                    (s.url, s.opus, ua)
                }
                Err(e) => {
                    log::warn!("proxy resolve {video_id} attempt {_attempt}: {e}");
                    set_last_proxy_error(&format!("resolve {video_id}: {e}"));
                    last_err = e;
                    continue;
                }
            },
        };
        let ip_param = url
            .split("ip=")
            .nth(1)
            .and_then(|s| s.split('&').next())
            .unwrap_or("?");
        log::info!("proxy fetch {video_id} attempt {_attempt}: ip={ip_param}");
        let mut upstream = stream_client_for(&url).get(&url).header("User-Agent", &ua);
        if let Some(r) = &range {
            upstream = upstream.header("Range", cap_range(r));
        }
        let resp = match upstream.send().await {
            Ok(r) => r,
            Err(e) => {
                log::warn!("proxy fetch {video_id} attempt {_attempt} (ip={ip_param}) send error: {e:#}");
                set_last_proxy_error(&format!("fetch {video_id} (ip={ip_param}): {e:#}"));
                last_err = format!("{e:#}");
                continue;
            }
        };
        log::info!("proxy fetch {video_id} attempt {_attempt} (ip={ip_param}): upstream {}", resp.status());
        set_last_proxy_error("");
        if resp.status().as_u16() == 403 {
            // Expired or IP-mismatched URL: forget it, resolve a fresh one
            // and retry, like `stream.rs` does for its downloads.
            last_err = format!("upstream HTTP 403 for {video_id} (ip={ip_param})");
            set_last_proxy_error(&last_err);
            cached_upstream = None;
            if let Some(entry) = lock_tokens().get_mut(&token) {
                entry.2 = None;
            }
            continue;
        }
        let status = resp.status();
        let reason = status.canonical_reason().unwrap_or("Status");
        let mut head = format!("HTTP/1.1 {} {}\r\n", status.as_u16(), reason);
        for (name, value) in resp.headers().iter() {
            let n = name.as_str();
            if ["content-type", "content-length", "content-range", "accept-ranges"]
                .iter()
                .any(|h| n.eq_ignore_ascii_case(h))
            {
                if let Ok(v) = value.to_str() {
                    head += &format!("{n}: {v}\r\n");
                }
            }
        }
        if !head.to_lowercase().contains("content-type:") {
            head += &format!(
                "Content-Type: {}\r\n",
                if opus { "audio/webm" } else { "audio/mp4" }
            );
        }
        head += "Connection: close\r\n\r\n";
        if socket.write_all(head.as_bytes()).await.is_err() {
            return;
        }
        if method != "HEAD" {
            let mut body = resp.bytes_stream();
            while let Some(chunk) = body.next().await {
                match chunk {
                    Ok(bytes) => {
                        if socket.write_all(&bytes).await.is_err() {
                            return;
                        }
                    }
                    Err(_) => break,
                }
            }
        }
        let _ = socket.flush().await;
        return;
    }
    log::warn!("stream proxy: {video_id}: {last_err}");
    // The reason shows up in the player's error (response message), so the
    // user can report the actual upstream failure instead of a bare 502.
    let reason_detail: String = last_err
        .chars()
        .map(|c| if c.is_ascii() && !c.is_control() { c } else { ' ' })
        .take(110)
        .collect();
    proxy_respond(
        &mut socket,
        502,
        &format!("Bad Gateway: {reason_detail}"),
        last_err.as_bytes(),
    )
    .await;
}

#[uniffi::export]
pub fn get_core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

#[cfg(target_os = "android")]
#[link(name = "log")]
unsafe extern "C" {
    fn __android_log_write(priority: i32, tag: *const std::ffi::c_char, text: *const std::ffi::c_char) -> i32;
}

#[cfg(target_os = "android")]
struct AndroidLog;

#[cfg(target_os = "android")]
impl log::Log for AndroidLog {
    fn enabled(&self, metadata: &log::Metadata) -> bool {
        metadata.level() <= log::Level::Info
    }

    fn log(&self, record: &log::Record) {
        if !self.enabled(record.metadata()) {
            return;
        }
        let priority = match record.level() {
            log::Level::Error => 6,
            log::Level::Warn => 5,
            log::Level::Info => 4,
            log::Level::Debug => 3,
            log::Level::Trace => 2,
        };
        let msg = format!("[{}] {}", record.target(), record.args()).replace('\0', " ");
        let cmsg = match std::ffi::CString::new(msg) {
            Ok(m) => m,
            Err(_) => return,
        };
        let tag = std::ffi::CString::new("ymport-rust").unwrap_or_default();
        unsafe {
            __android_log_write(priority, tag.as_ptr(), cmsg.as_ptr());
        }
    }

    fn flush(&self) {}
}

#[cfg(target_os = "android")]
static ANDROID_LOG: AndroidLog = AndroidLog;

#[uniffi::export]
pub fn init_core(config_dir: String, cache_dir: String) -> bool {
    #[cfg(target_os = "android")]
    {
        let _ = log::set_logger(&ANDROID_LOG);
        log::set_max_level(log::LevelFilter::Info);
    }
    let _ = DATA_DIR.set(std::path::PathBuf::from(config_dir));
    let _ = CACHE_DIR.set(std::path::PathBuf::from(cache_dir));
    true
}
