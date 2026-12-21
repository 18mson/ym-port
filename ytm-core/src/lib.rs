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
pub mod jam;
#[cfg(not(target_os = "android"))]
pub mod jsc;
#[cfg(target_os = "android")]
#[path = "jsc_android.rs"]
pub mod jsc;
pub mod link;
pub mod listenbrainz;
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
#[cfg(test)]
pub mod scrobble_tests;
pub mod scrobble_store;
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
    /// Marked explicit (the "E" badge).
    pub explicit: bool,
    /// This row's playlist entry id (`setVideoId`), for remove/move in an owned
    /// playlist; empty outside one.
    pub set_id: String,
    /// The delete-upload entity id when this is one of the account's uploads.
    pub upload_entity: String,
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
    /// Saved podcast shows (only when podcasts are turned on).
    pub podcasts: Vec<CoreCard>,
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
    /// Whether the signed-in account has liked this comment.
    pub liked: bool,
    /// `comment/perform_comment_action` action tokens (empty signed out).
    pub like_action: String,
    pub unlike_action: String,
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
    /// Per line, a JSON array of `[surface, reading]` furigana segments covering the
    /// line (reading empty away from kanji); empty where a line has none.
    pub furigana: Vec<String>,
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
        explicit: t.explicit,
        set_id: String::new(),
        upload_entity: ytm::upload_entity(&t.id).unwrap_or_default(),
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
        home_from_result(ytm::home(&api, None, auth, ytm::home_videos()).await)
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
        home_from_result(ytm::home_more(&api, &token, auth, ytm::home_videos()).await)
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
        // A playlist keeps its rows as they are (duplicates included, each with
        // its own `set_ids` entry) so an owned playlist can be edited row by row;
        // albums and artists are deduped as before.
        let found: anyhow::Result<(Vec<model::Track>, Vec<Option<String>>)> = match kind.trim() {
            "album" => ytm::album(&api, &id).await.map(|c| (c.tracks, Vec::new())),
            "artist" => ytm::artist(&api, &id, auth).await.map(|p| (p.top, Vec::new())),
            _ => ytm::playlist(&api, &id, auth, None).await.map(|c| (c.tracks, c.set_ids)),
        };
        match found {
            Ok((tracks, set_ids)) => {
                let with_ids: Vec<CoreTrack> = tracks
                    .iter()
                    .enumerate()
                    .map(|(i, t)| {
                        let mut core = track_to_core(t);
                        core.set_id = set_ids.get(i).and_then(|s| s.clone()).unwrap_or_default();
                        core
                    })
                    .collect();
                let tracks = if set_ids.is_empty() { dedupe(with_ids) } else { with_ids };
                TrackPage { tracks, error: String::new(), continuation: String::new() }
            }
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
                podcasts: Vec::new(),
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
        let podcasts = if ytm::podcasts() { to_cards(ytm::saved_podcasts(&api).await) } else { Vec::new() };
        CoreLibrary { playlists, albums, artists, history, uploads, podcasts, error: String::new() }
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
#[uniffi::export(callback_interface)]
pub trait CoreLyricsListener: Send + Sync {
    fn on_lyrics(&self, set: CoreLyricsSet);
}

#[uniffi::export]
pub fn get_lyrics_set(
    video_id: String,
    title: String,
    artist: String,
    album: String,
    duration_secs: i64,
) -> CoreLyricsSet {
    get_lyrics_set_inner(video_id, title, artist, album, duration_secs, None)
}

/// Same as [`get_lyrics_set`], but delivers partial `CoreLyricsSet` updates to
/// `listener` as each provider completes so the UI can show lyrics immediately.
#[uniffi::export]
pub fn get_lyrics_set_streaming(
    video_id: String,
    title: String,
    artist: String,
    album: String,
    duration_secs: i64,
    listener: Box<dyn CoreLyricsListener>,
) -> CoreLyricsSet {
    get_lyrics_set_inner(video_id, title, artist, album, duration_secs, Some(listener))
}

fn get_lyrics_set_inner(
    video_id: String,
    title: String,
    artist: String,
    album: String,
    duration_secs: i64,
    listener: Option<Box<dyn CoreLyricsListener>>,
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
        let res = match listener {
            Some(cb) => {
                client
                    .fetch_streaming(&query, ytm::lyrics(&api, &video_id), |partial| {
                        let sources = lyrics_sources_to_core(partial.clone());
                        if !sources.is_empty() {
                            cb.on_lyrics(CoreLyricsSet { sources, error: String::new() });
                        }
                    })
                    .await
            }
            None => client.fetch(&query, ytm::lyrics(&api, &video_id)).await,
        };
        match res {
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
                furigana: extras
                    .furigana
                    .into_iter()
                    .map(|o| o.map(|segs| serde_json::to_string(&segs).unwrap_or_default()).unwrap_or_default())
                    .collect(),
                error: String::new(),
            },
            None => CoreLyricsExtras { roman: Vec::new(), trans: Vec::new(), furigana: Vec::new(), error: "no extras".into() },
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
                        liked: false,
                        like_action: String::new(),
                        unlike_action: String::new(),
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

/// The current comments format: view models whose parts (the comment itself,
/// its toolbar state and the like/unlike commands) live as entities in the
/// response's `entityBatchUpdate` mutations, keyed from the view model —
/// the same resolution `ui/comments.rs` does on the desktop. Appended only
/// when the legacy renderer found nothing.
fn find_comments_vm(v: &serde_json::Value) -> Vec<CoreComment> {
    fn collect<'a>(x: &'a serde_json::Value, out: &mut Vec<&'a serde_json::Value>) {
        match x {
            serde_json::Value::Object(m) => {
                if let Some(arr) = m.get("mutations").and_then(|x| x.as_array()) {
                    out.extend(arr.iter());
                }
                for child in m.values() {
                    collect(child, out);
                }
            }
            serde_json::Value::Array(a) => a.iter().for_each(|c| collect(c, out)),
            _ => {}
        }
    }
    fn go(x: &serde_json::Value, muts: &[&serde_json::Value], out: &mut Vec<CoreComment>) {
        match x {
            serde_json::Value::Object(m) => {
                if let Some(vm) = m.get("commentViewModel") {
                    if let Some(body) = vm_to_comment(vm, muts) {
                        if !body.text.trim().is_empty() && !out.iter().any(|c| c.id == body.id && !body.id.is_empty()) {
                            out.push(body);
                        }
                    }
                    // A thread's replies nest under it; they are found by the
                    // same walk, so keep descending either way.
                }
                for child in m.values() {
                    go(child, muts, out);
                }
            }
            serde_json::Value::Array(a) => a.iter().for_each(|c| go(c, muts, out)),
            _ => {}
        }
    }
    let mut muts: Vec<&serde_json::Value> = Vec::new();
    collect(v, &mut muts);
    let mut out = Vec::new();
    go(v, &muts, &mut out);
    out
}

fn vm_to_comment(vm: &serde_json::Value, muts: &[&serde_json::Value]) -> Option<CoreComment> {
    if vm["commentKey"].is_null() && !vm["commentViewModel"].is_null() {
        return vm_to_comment(&vm["commentViewModel"], muts);
    }
    let text = |x: &serde_json::Value| x.as_str().unwrap_or_default().to_owned();
    let by_key = |k: &serde_json::Value| -> Option<&serde_json::Value> {
        let key = k.as_str()?;
        muts.iter().find(|m| m["entityKey"] == key).map(|m| &m["payload"])
    };
    let entity = by_key(&vm["commentKey"]).map(|p| &p["commentEntityPayload"]).filter(|e| !e.is_null());
    let e = entity.unwrap_or(vm);
    let state = by_key(&vm["toolbarStateKey"]).map(|t| &t["engagementToolbarStateEntityPayload"]);
    let liked = state.is_some_and(|t| t["likeState"] == "TOOLBAR_LIKE_STATE_LIKED");
    let surface = by_key(&vm["toolbarSurfaceKey"]).map(|p| &p["engagementToolbarSurfaceEntityPayload"]);
    let action = |k: &str| {
        surface
            .and_then(|p| p[k]["innertubeCommand"]["performCommentActionEndpoint"]["action"].as_str())
            .unwrap_or_default()
            .to_owned()
    };
    let likes = if liked {
        text(&e["toolbar"]["likeCountLiked"])
    } else {
        text(&e["toolbar"]["likeCountNotliked"])
    };
    let body = text(&e["properties"]["content"]["content"]);
    if body.trim().is_empty() && e["properties"]["content"]["content"].is_null() {
        return None;
    }
    Some(CoreComment {
        id: text(&vm["commentId"]),
        author: text(&e["author"]["displayName"]),
        text: body,
        likes,
        time_text: text(&e["properties"]["publishedTime"]),
        liked,
        like_action: action("likeCommand"),
        unlike_action: action("unlikeCommand"),
    })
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
    if items.is_empty() {
        items = find_comments_vm(v);
    }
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
        // Split on '?' too, like /s/ below: a trailing query must not break
        // the token (the Android player currently sends none here — see
        // withCacheKey in YtmPortApp.kt for why).
        let hls_token = rest.split(|c| c == '/' || c == '?').next().unwrap_or_default().to_owned();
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

// ---------------------------------------------------------------------------
// Playlist managing, search extras, explore, channels, links, export, proxy,
// content language, restricted mode and ListenBrainz — the parts of the
// desktop backend (`backend.rs::Req`) the first Android cut did not surface.

#[derive(uniffi::Record)]
pub struct CoreIdResult {
    pub id: String,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreSuggestion {
    pub text: String,
    /// Removes a past search from the account's history; empty for plain terms.
    pub forget: String,
}

#[derive(uniffi::Record)]
pub struct CoreSuggestions {
    pub items: Vec<CoreSuggestion>,
    pub cards: Vec<CoreCard>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreScopedSearch {
    pub tracks: Vec<CoreTrack>,
    pub episodes: Vec<CoreTrack>,
    pub cards: Vec<CoreCard>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreCharts {
    pub top: Vec<CoreTrack>,
    pub playlists: Vec<CoreCard>,
    pub artist_ids: Vec<String>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreCards {
    pub cards: Vec<CoreCard>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreChannel {
    pub name: String,
    pub handle: String,
    pub has_channel: bool,
    /// Empty for the Google account's own channel.
    pub page_id: String,
}

#[derive(uniffi::Record)]
pub struct CoreChannels {
    pub channels: Vec<CoreChannel>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreResolved {
    /// "song", "album", "playlist" or "artist".
    pub kind: String,
    pub id: String,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreExport {
    pub text: String,
    pub filename: String,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreScrobbleStatus {
    pub user: String,
    pub server: String,
}

/// Create a playlist, optionally seeded with one song. Returns its id.
#[uniffi::export]
pub fn create_playlist(title: String, first_video_id: String) -> CoreIdResult {
    let title = title.trim().to_owned();
    let first = first_video_id.trim().to_owned();
    if title.is_empty() {
        return CoreIdResult { id: String::new(), error: "playlist title is empty".into() };
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let made = if first.is_empty() {
            ytm::create_playlist(&api, &title, None).await
        } else {
            ytm::create_playlist_with(&api, &title, &[first]).await
        };
        match made {
            Ok(id) => CoreIdResult { id, error: String::new() },
            Err(e) => CoreIdResult { id: String::new(), error: format!("{e:#}") },
        }
    })
}

/// Rename/redescribe an owned playlist. `privacy` is "public"/"private", or
/// empty to leave it unchanged.
#[uniffi::export]
pub fn edit_playlist(id: String, title: String, description: String, privacy: String) -> String {
    let (id, title, description) = (id.trim().to_owned(), title, description);
    let privacy = privacy.trim().to_owned();
    let privacy = (!privacy.is_empty()).then_some(privacy);
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::edit_playlist(&api, &id, &title, &description, privacy.as_deref()).await)
    })
}

#[uniffi::export]
pub fn delete_playlist(id: String) -> String {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::delete_playlist(&api, &id).await)
    })
}

/// Add songs to a playlist. `duplicates` is "ask" (the desktop default),
/// "skip" or "add"; returns "duplicates" when "ask" found some already there.
#[uniffi::export]
pub fn add_to_playlist(playlist_id: String, video_ids: Vec<String>, duplicates: String) -> String {
    let playlist_id = playlist_id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let mode = match duplicates.trim() {
            "skip" => ytm::Duplicates::Skip,
            "add" => ytm::Duplicates::Add,
            _ => ytm::Duplicates::Ask,
        };
        match ytm::add_videos(&api, &playlist_id, &video_ids, mode).await {
            Ok(true) => String::new(),
            Ok(false) => "duplicates".into(),
            Err(e) => format!("{e:#}"),
        }
    })
}

/// Ids of the signed-in account's playlists that already contain a song.
#[uniffi::export]
pub fn playlists_containing(video_id: String) -> Vec<String> {
    let video_id = video_id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        ytm::playlists_with(&api, &video_id).await.unwrap_or_default().into_iter().collect()
    })
}

/// Remove rows from an owned playlist, by parallel `set_ids`/`video_ids` lists.
#[uniffi::export]
pub fn remove_from_playlist(playlist_id: String, set_ids: Vec<String>, video_ids: Vec<String>) -> String {
    let playlist_id = playlist_id.trim().to_owned();
    let items: Vec<(String, String)> = set_ids.into_iter().zip(video_ids).collect();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::remove_videos(&api, &playlist_id, &items).await)
    })
}

/// Move a playlist row (`set_id`) to just before `before_set_id`, or to the
/// end when that is empty.
#[uniffi::export]
pub fn move_in_playlist(playlist_id: String, set_id: String, before_set_id: String) -> String {
    let (playlist_id, set_id, before) = (playlist_id.trim().to_owned(), set_id.trim().to_owned(), before_set_id.trim().to_owned());
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::move_video(&api, &playlist_id, &set_id, (!before.is_empty()).then_some(before.as_str())).await)
    })
}

/// Search-box suggestions: terms (past searches first when signed in) and the
/// songs/artists/albums they most likely mean, as the desktop shows them.
#[uniffi::export]
pub fn fetch_suggestions(query: String) -> CoreSuggestions {
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::suggestions(&api, &query, auth).await {
            Ok((terms, cards)) => CoreSuggestions {
                items: terms
                    .into_iter()
                    .map(|s| CoreSuggestion { text: s.text, forget: s.forget.unwrap_or_default() })
                    .collect(),
                cards: cards.iter().map(card_to_core).collect(),
                error: String::new(),
            },
            Err(e) => CoreSuggestions { items: Vec::new(), cards: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// Remove one past search from the account's search history.
#[uniffi::export]
pub fn forget_suggestion(token: String) -> String {
    let token = token.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::forget_search(&api, &token).await)
    })
}

/// Search only your library (`scope` "library") or your uploads ("uploads").
#[uniffi::export]
pub fn search_in_scope(query: String, scope: String) -> CoreScopedSearch {
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let scope = if scope.trim() == "uploads" { ytm::Scope::Uploads } else { ytm::Scope::Library };
        match ytm::search_in(&api, &query, scope).await {
            Ok(r) => CoreScopedSearch {
                tracks: dedupe(r.tracks.iter().map(track_to_core).collect()),
                episodes: dedupe(r.episodes.iter().map(track_to_core).collect()),
                cards: r.cards.iter().map(card_to_core).collect(),
                error: String::new(),
            },
            Err(e) => CoreScopedSearch { tracks: Vec::new(), episodes: Vec::new(), cards: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// The charts page: most-played songs and chart playlists for the content
/// language's country (Settings › Song info on the desktop).
#[uniffi::export]
pub fn fetch_charts() -> CoreCharts {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        match ytm::charts(&api).await {
            Ok(c) => CoreCharts {
                top: dedupe(c.top.iter().map(track_to_core).collect()),
                playlists: c.playlists.iter().map(card_to_core).collect(),
                artist_ids: c.artists,
                error: String::new(),
            },
            Err(e) => CoreCharts { top: Vec::new(), playlists: Vec::new(), artist_ids: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// New album releases.
#[uniffi::export]
pub fn fetch_new_albums() -> CoreCards {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::new_albums(&api, auth).await {
            Ok(cards) => CoreCards { cards: cards.iter().map(card_to_core).collect(), error: String::new() },
            Err(e) => CoreCards { cards: Vec::new(), error: format!("{e:#}") },
        }
    })
}

#[uniffi::export]
pub fn podcasts_enabled() -> bool {
    ytm::podcasts()
}

/// Turn podcasts (shows and episodes in the library) on or off; persisted
/// here because this library builds a fresh `Api` per call.
#[uniffi::export]
pub fn set_podcasts_enabled(on: bool) {
    ytm::set_podcasts(on);
    let _ = std::fs::write(data_dir().join("podcasts"), if on { "1" } else { "0" });
}

/// Whether music-video sections are included in the Home feed.
#[uniffi::export]
pub fn set_home_videos(on: bool) {
    ytm::set_home_videos(on);
    let _ = std::fs::write(data_dir().join("home_videos"), if on { "1" } else { "0" });
}

/// The account's channels for the switcher (Settings › Account on the desktop).
#[uniffi::export]
pub fn fetch_channels() -> CoreChannels {
    runtime().block_on(async {
        let api = ytmapi::Api::new(&data_dir());
        match ytm::channels(&api).await {
            Ok(list) => CoreChannels {
                channels: list
                    .into_iter()
                    .map(|c| CoreChannel {
                        name: c.name,
                        handle: c.handle.unwrap_or_default(),
                        has_channel: c.has_channel,
                        page_id: c.page_id.unwrap_or_default(),
                    })
                    .collect(),
                error: String::new(),
            },
            Err(e) => CoreChannels { channels: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// Act as another of the account's channels (`page_id` empty = the account's own).
#[uniffi::export]
pub fn switch_channel(page_id: String) -> String {
    let page_id = page_id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let epoch = api.epoch();
        match api.switch_channel((!page_id.is_empty()).then_some(page_id), epoch) {
            Ok(_) => String::new(),
            Err(e) => format!("{e:#}"),
        }
    })
}

/// Forget a song's manually picked lyrics, back to the automatic sources.
#[uniffi::export]
pub fn clear_custom_lyrics(video_id: String) -> String {
    let video_id = video_id.trim().to_owned();
    runtime().block_on(async move {
        let client = lyrics::Client::new(proxy::http(), &data_dir());
        match client.clear_custom(&video_id) {
            Ok(()) => {
                client.invalidate_recent(&video_id);
                downloads::save_lyrics(&video_id, &lyrics::LyricsSet::default());
                String::new()
            }
            Err(e) => format!("{e:#}"),
        }
    })
}

/// What a pasted/opened link points at: a song, album, playlist or artist.
/// Parses locally first (like a desktop paste); only unknown forms ask YouTube.
#[uniffi::export]
pub fn resolve_link(url: String) -> CoreResolved {
    use link::Link;
    let url = url.trim().to_owned();
    let from_target = |t: model::Target| match t {
        model::Target::Song(track) => CoreResolved { kind: "song".into(), id: track.id, error: String::new() },
        model::Target::Album(id) => CoreResolved { kind: "album".into(), id, error: String::new() },
        model::Target::Playlist(id) => CoreResolved { kind: "playlist".into(), id, error: String::new() },
        model::Target::Artist(id) => CoreResolved { kind: "artist".into(), id, error: String::new() },
    };
    match link::parse(&url) {
        Some(Link::Song { id, .. }) => CoreResolved { kind: "song".into(), id, error: String::new() },
        Some(Link::Page(target)) => from_target(target),
        _ => runtime().block_on(async move {
            let api = ytmapi::Api::new(&data_dir());
            match ytm::resolve(&api, &url).await {
                Ok(Some(target)) => from_target(target),
                Ok(None) => CoreResolved { kind: String::new(), id: String::new(), error: "link not recognised".into() },
                Err(e) => CoreResolved { kind: String::new(), id: String::new(), error: format!("{e:#}") },
            }
        }),
    }
}

/// A playlist's metadata as CSV or JSON text (the desktop writes it to a file
/// picked by the user; Android shares/saves the text instead).
#[uniffi::export]
pub fn export_playlist(id: String, title: String, format: String) -> CoreExport {
    let id = id.trim().to_owned();
    let fmt = if format.trim() == "json" { playlist_export::Format::Json } else { playlist_export::Format::Csv };
    let ext = fmt.extension();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        let epoch = api.epoch();
        let run = async {
            let playlist = playlist_export::fetch(&api, &id, auth, epoch).await?;
            let text = fmt.render(&playlist)?;
            let name = downloads::safe_name(&playlist.title, 80);
            let name = if name.is_empty() { "playlist" } else { &name };
            anyhow::Ok(format!("{name}.{ext}\n{text}"))
        };
        match run.await {
            Ok(body) => {
                let (filename, text) = body.split_once('\n').unwrap_or(("playlist.csv", &body));
                CoreExport { text: text.to_owned(), filename: filename.to_owned(), error: String::new() }
            }
            Err(e) => CoreExport { text: String::new(), filename: format!("playlist.{ext}"), error: format!("{e:#}") },
        }
    })
}

/// One downloaded song as listed in Library › Downloads.
#[derive(uniffi::Record)]
pub struct CoreDownloadedTrack {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub duration_secs: i64,
    pub thumb_url: String,
    pub path: String,
}

/// Outcome of a [download_track] call: the saved file's path, or the error.
#[derive(uniffi::Record)]
pub struct CoreDownloadResult {
    pub ok: bool,
    pub path: String,
    pub error: String,
}

/// Progress of the one download in flight ([download_track] fetches one file at a
/// time): bytes fetched of the current file so far, and whether one is running.
/// Polled by the UI while the blocking download call runs on another thread.
#[derive(uniffi::Record)]
pub struct CoreDownloadProgress {
    pub done: i64,
    pub total: i64,
    pub active: bool,
}

static DL_CANCEL: std::sync::atomic::AtomicBool = std::sync::atomic::AtomicBool::new(false);
static DL_DONE: std::sync::atomic::AtomicU64 = std::sync::atomic::AtomicU64::new(0);
static DL_TOTAL: std::sync::atomic::AtomicU64 = std::sync::atomic::AtomicU64::new(0);
static DL_ACTIVE: std::sync::atomic::AtomicBool = std::sync::atomic::AtomicBool::new(false);

/// Ask the download in flight to stop (checked between chunks; the partial song is
/// discarded, nothing is saved). No-op when nothing is downloading.
#[uniffi::export]
pub fn download_cancel() {
    DL_CANCEL.store(true, std::sync::atomic::Ordering::Relaxed);
}

/// Clears the in-flight progress when the download that set it ends, however it ends
/// (the `return`s inside `download_track`'s async block exit the function directly).
struct DownloadGuard;
impl DownloadGuard {
    fn new() -> Self {
        DL_CANCEL.store(false, std::sync::atomic::Ordering::Relaxed);
        DL_DONE.store(0, std::sync::atomic::Ordering::Relaxed);
        DL_TOTAL.store(0, std::sync::atomic::Ordering::Relaxed);
        DL_ACTIVE.store(true, std::sync::atomic::Ordering::Relaxed);
        DownloadGuard
    }
}
impl Drop for DownloadGuard {
    fn drop(&mut self) {
        DL_ACTIVE.store(false, std::sync::atomic::Ordering::Relaxed);
    }
}

/// The download in flight's progress (see [CoreDownloadProgress]).
#[uniffi::export]
pub fn download_progress() -> CoreDownloadProgress {
    CoreDownloadProgress {
        done: DL_DONE.load(std::sync::atomic::Ordering::Relaxed) as i64,
        total: DL_TOTAL.load(std::sync::atomic::Ordering::Relaxed) as i64,
        active: DL_ACTIVE.load(std::sync::atomic::Ordering::Relaxed),
    }
}

/// Download one song with the restored upstream downloader: resolve the
/// best stream for the chosen format (AAC/Opus, MP3 converted from Opus),
/// fetch it in-process (same egress the resolver saw, so no 403), embed
/// cover art and — unless lyrics mode is "off" — the fetched lyrics, and
/// save it tagged into the downloads folder (in its list's own folder when
/// `per_list` and a list is given). Idempotent: an already-downloaded song
/// returns its existing path. Blocking; call off the main thread.
#[allow(clippy::too_many_arguments)]
#[uniffi::export]
pub fn download_track(
    video_id: String,
    title: String,
    artist: String,
    artist_id: String,
    album: String,
    album_id: String,
    duration_secs: i64,
    thumb_url: String,
    format: String,
    lyrics_mode: String,
    per_list: bool,
    per_artist: bool,
    opus_only: bool,
    list_id: String,
    list_title: String,
    list_album: bool,
) -> CoreDownloadResult {
    let video_id = video_id.trim().to_owned();
    if video_id.is_empty() || video_id == "demo" {
        return CoreDownloadResult { ok: false, path: String::new(), error: "no track selected".into() };
    }
    let fail = |error: String| CoreDownloadResult { ok: false, path: String::new(), error };
    // The user's current choices, as the desktop keeps them as settings.
    downloads::set_format(downloads::FileFormat::from_key(&format));
    downloads::set_file_lyrics(downloads::FileLyrics::from_key(&lyrics_mode));
    downloads::set_per_list(per_list);
    downloads::set_per_artist(per_artist);
    downloads::set_opus_only(opus_only);
    // Already downloaded (index entry with its file there): take that file.
    if downloads::indexed(&video_id) {
        if let Some(p) = downloads::path(&video_id) {
            return CoreDownloadResult { ok: true, path: p.to_string_lossy().into_owned(), error: String::new() };
        }
    }
    let track = model::Track {
        id: video_id.clone(),
        title: title.clone(),
        artists: if artist.trim().is_empty() {
            Vec::new()
        } else {
            vec![model::Link { name: artist.clone(), id: (!artist_id.trim().is_empty()).then(|| artist_id.clone()) }]
        },
        album: (!album.trim().is_empty()).then(|| model::Link {
            name: album.clone(),
            id: (!album_id.trim().is_empty()).then(|| album_id.clone()),
        }),
        duration: (duration_secs > 0).then_some(duration_secs as u32),
        thumbs: if thumb_url.trim().is_empty() {
            Vec::new()
        } else {
            vec![model::Thumb { url: thumb_url.clone(), width: 0, height: 0 }]
        },
        ..Default::default()
    };
    let want_mp3 = format.trim() == "mp3";
    let quality = if format.trim() == "opus" || want_mp3 { "opus" } else { "aac" };
    let _dl_guard = DownloadGuard::new();
    runtime().block_on(async move {
        // Resolve + fetch, one retry with a fresh resolution on failure
        // (an expired/IP-mismatched URL is the usual cause).
        let mut last_err = String::new();
        let mut fetched: Option<(Vec<u8>, innertube::Stream)> = None;
        for _attempt in 0..2 {
            let (stream, ua) = match resolve_inner(&video_id, quality).await {
                Ok(v) => v,
                Err(e) => {
                    last_err = e;
                    continue;
                }
            };
            if opus_only && format.trim() == "opus" && !stream.opus {
                return fail("This song has no Opus stream, and downloads are set to skip those.".into());
            }
            let resp = proxy::http().get(&stream.url).header("User-Agent", &ua).send().await;
            match resp {
                Ok(r) if r.status().is_success() => {
                    // Streamed chunk by chunk (the whole file was held only after
                    // this anyway): progress for the UI, and a cancel that lands
                    // between chunks, discarding the partial song.
                    DL_TOTAL.store(r.content_length().unwrap_or(0), std::sync::atomic::Ordering::Relaxed);
                    DL_DONE.store(0, std::sync::atomic::Ordering::Relaxed);
                    let mut resp = r;
                    let mut buf: Vec<u8> = Vec::new();
                    let mut cancelled = false;
                    let mut chunk_err: Option<String> = None;
                    loop {
                        if DL_CANCEL.load(std::sync::atomic::Ordering::Relaxed) {
                            cancelled = true;
                            break;
                        }
                        match resp.chunk().await {
                            Ok(Some(chunk)) => {
                                DL_DONE.fetch_add(chunk.len() as u64, std::sync::atomic::Ordering::Relaxed);
                                buf.extend_from_slice(&chunk);
                            }
                            Ok(None) => break,
                            Err(e) => {
                                chunk_err = Some(format!("{e:#}"));
                                break;
                            }
                        }
                    }
                    if cancelled {
                        return fail("Download cancelled".into());
                    }
                    match chunk_err {
                        Some(e) => last_err = e,
                        None => {
                            fetched = Some((buf, stream));
                            break;
                        }
                    }
                }
                Ok(r) => last_err = format!("download failed: HTTP {}", r.status()),
                Err(e) => last_err = format!("{e:#}"),
            }
        }
        let Some((mut audio, stream)) = fetched else {
            return fail(format!("Download failed: {last_err}"));
        };
        if want_mp3 {
            match tokio::task::spawn_blocking(move || crate::mp3::encode_mp3(audio)).await {
                Ok(Ok(mp3)) => audio = mp3,
                Ok(Err(e)) => return fail(format!("MP3 conversion failed: {e:#}")),
                Err(e) => return fail(format!("MP3 conversion failed: {e}")),
            }
        }
        // Cover art, best effort (a tagged file without a cover still plays).
        let cover = match model::pick(&track.thumbs, 120).map(|u| model::sized(u, 1200)) {
            Some(url) => {
                let resp = proxy::http().get(&url).send().await.ok();
                match resp {
                    Some(r) if r.status().is_success() => r.bytes().await.ok().map(|b| b.to_vec()),
                    _ => None,
                }
            }
            None => None,
        };
        // Lyrics for the file tag, unless off: fetch the same set the lyrics
        // page shows and hand it to the downloader's sidecar store.
        if lyrics_mode.trim() != "off" {
            let api = ytmapi::Api::new(&data_dir());
            let (bare_song, main_artist) = ytm::lyrics_names(&track);
            let query = lyrics::Query {
                video_id: &track.id,
                song: &track.title,
                artist: &track.artist_line(),
                album: track.album.as_ref().map(|a| a.name.as_str()),
                duration: track.duration,
                bare_song: &bare_song,
                main_artist: &main_artist,
            };
            let client = lyrics::Client::new(proxy::http(), &data_dir());
            let set = if let Some(custom) = client.load_custom(&video_id) {
                Some(custom)
            } else {
                client.fetch(&query, ytm::lyrics(&api, &video_id)).await.ok()
            };
            if let Some(set) = set {
                if !set.sources.is_empty() {
                    downloads::save_lyrics(&video_id, &set);
                }
            }
        }
        let duration_ms = if stream.duration_ms > 0 {
            stream.duration_ms
        } else {
            (duration_secs.max(0) as u64) * 1000
        };
        let folder = if per_list && !list_id.trim().is_empty() {
            Some(downloads::ListFolder::of(
                list_id.trim(),
                &list_title,
                list_album,
                std::slice::from_ref(&track),
                per_artist,
            ))
        } else {
            None
        };
        let id = video_id.clone();
        match tokio::task::spawn_blocking(move || {
            downloads::save(&track, &audio, duration_ms, stream.loudness_db, cover, None, folder.as_ref())
        })
        .await
        {
            Ok(Ok(path)) => {
                log::info!("downloaded {id} to {}", path.display());
                CoreDownloadResult { ok: true, path: path.to_string_lossy().into_owned(), error: String::new() }
            }
            Ok(Err(e)) => fail(format!("{e:#}")),
            Err(e) => fail(format!("{e}")),
        }
    })
}

/// Every downloaded song in the core index whose file is present.
#[uniffi::export]
pub fn downloaded_tracks() -> Vec<CoreDownloadedTrack> {
    downloads::all()
        .into_iter()
        .filter_map(|t| {
            let path = downloads::path(&t.id)?;
            let thumb_url = model::pick_thumb(&t.thumbs, 0).map(|th| th.url.clone()).unwrap_or_default();
            Some(CoreDownloadedTrack {
                id: t.id.clone(),
                title: t.title.clone(),
                artist: t.artist_line(),
                album: t.album.as_ref().map(|a| a.name.clone()).unwrap_or_default(),
                duration_secs: t.duration.map(|d| d as i64).unwrap_or(-1),
                thumb_url,
                path: path.to_string_lossy().into_owned(),
            })
        })
        .collect()
}

/// Whether the core downloader has this song indexed (file present or not).
#[uniffi::export]
pub fn download_is_indexed(video_id: String) -> bool {
    downloads::indexed(video_id.trim())
}

/// Delete a downloaded song (file, lyrics and index entry). Returns "" on
/// success (or when it was not downloaded), else the error.
#[uniffi::export]
pub fn delete_download(video_id: String) -> String {
    match downloads::delete(video_id.trim()) {
        Ok(_) => String::new(),
        Err(e) => format!("{e:#}"),
    }
}

/// Turn kept-playlist cleanup on/off (songs a kept playlist no longer lists
/// are deleted only when this is on; see [download_relist]).
#[uniffi::export]
pub fn download_set_cleanup(on: bool) {
    downloads::set_cleanup(on);
}

/// Mark the just-saved file at `path` as downloaded *for* these kept
/// playlists (cleanup may later delete it when none lists it any more).
#[uniffi::export]
pub fn download_tag_kept(video_id: String, path: String, playlist_ids: Vec<String>) {
    downloads::tag_kept(video_id.trim(), std::path::Path::new(&path), &playlist_ids);
}

/// These songs are the listener's own downloads now: no kept playlist may
/// clean them up.
#[uniffi::export]
pub fn download_clear_kept(video_ids: Vec<String>) {
    downloads::clear_kept(&video_ids);
}

/// Reconcile kept playlists: `lists_json` is `[[listId, [songId, ...]], ...]`
/// for every kept playlist read whole. Returns the ids deleted by cleanup.
#[uniffi::export]
pub fn download_relist(kept_ids: Vec<String>, lists_json: String) -> Vec<String> {
    let lists: Vec<(String, Vec<String>)> = serde_json::from_str(&lists_json).unwrap_or_default();
    downloads::relist(&kept_ids, &lists).into_iter().map(|(id, _)| id).collect()
}

/// The proxy setting: "off", "system", or the custom address itself.
#[uniffi::export]
pub fn proxy_setting() -> String {
    match proxy::load(&data_dir()) {
        proxy::Setting::Off => "off".into(),
        proxy::Setting::System => "system".into(),
        proxy::Setting::Custom(u) => format!("custom:{u}"),
    }
}

/// Save a proxy setting (`mode` "off"/"system"/"custom" with `url`) and apply
/// it at once. Returns "" or the reason it was refused.
#[uniffi::export]
pub fn set_proxy(mode: String, url: String) -> String {
    let setting = match mode.trim() {
        "off" => proxy::Setting::Off,
        "custom" => proxy::Setting::Custom(url.trim().to_owned()),
        _ => proxy::Setting::System,
    };
    match proxy::save(&data_dir(), &setting) {
        Ok(()) => {
            proxy::set_active(setting);
            String::new()
        }
        Err(e) => format!("{e:#}"),
    }
}

/// YouTube Restricted Mode: leaves explicit songs (and more) out of answers.
#[uniffi::export]
pub fn set_restricted_mode(on: bool) {
    ytmapi::Api::new(&data_dir()).set_restricted(on);
}

#[uniffi::export]
pub fn restricted_mode() -> bool {
    std::fs::read_to_string(data_dir().join("restricted_mode")).map(|s| s.trim() == "1").unwrap_or(false)
}

/// The content language/country codes song titles and shelves come in.
#[uniffi::export]
pub fn content_locale() -> String {
    let l = ytmapi::Api::new(&data_dir()).locale();
    format!("{}\n{}", l.hl, l.gl)
}

/// Set the content language (and country), as Settings › Song info does. The
/// codes are validated against YouTube's own lists; unknown ones are ignored.
#[uniffi::export]
pub fn set_content_locale(hl: String, gl: String) -> String {
    if locale::language(hl.trim()).is_none() {
        return format!("unknown language code: {hl}");
    }
    if locale::country(gl.trim()).is_none() {
        return format!("unknown country code: {gl}");
    }
    ytmapi::Api::new(&data_dir()).set_locale(locale::Locale::from_codes(Some(hl.trim()), Some(gl.trim())));
    String::new()
}

/// The language codes YouTube offers, "code|label" per entry, for pickers.
#[uniffi::export]
pub fn content_languages() -> Vec<String> {
    locale::LANGUAGES.iter().map(|l| format!("{}|{}", l.0, locale::language_label(l))).collect()
}

/// The country codes YouTube offers, "code|name" per entry, for pickers.
#[uniffi::export]
pub fn content_countries() -> Vec<String> {
    locale::COUNTRIES.iter().map(|c| format!("{}|{}", c.0, c.1)).collect()
}

fn listenbrainz_listen(video_id: &str, title: &str, artist: &str, album: &str, duration_secs: i64, started_unix: i64) -> listenbrainz::Listen {
    listenbrainz::Listen {
        artist: artist.trim().to_owned(),
        track: title.trim().to_owned(),
        album: (!album.trim().is_empty()).then(|| album.trim().to_owned()),
        duration: (duration_secs > 0).then_some(duration_secs as u32),
        timestamp: if started_unix > 0 { started_unix } else { unix_secs() as i64 },
        video_id: video_id.trim().to_owned(),
    }
}

/// Connect ListenBrainz with a user token (and optional other server address).
/// Returns the account name, or "error: …".
#[uniffi::export]
pub fn listenbrainz_connect(token: String, server: String) -> String {
    runtime().block_on(async move {
        match listenbrainz::connect(&proxy::http(), &server, &token).await {
            Ok(name) => name,
            Err(e) => format!("error: {e:#}"),
        }
    })
}

#[uniffi::export]
pub fn listenbrainz_status() -> CoreScrobbleStatus {
    CoreScrobbleStatus {
        user: listenbrainz::user().unwrap_or_default(),
        server: listenbrainz::server().unwrap_or_default(),
    }
}

#[uniffi::export]
pub fn listenbrainz_disconnect() {
    listenbrainz::sign_out();
}

/// Tell ListenBrainz what started playing ("playing now").
#[uniffi::export]
pub fn scrobble_now_playing(video_id: String, title: String, artist: String, album: String, duration_secs: i64) {
    if listenbrainz::user().is_none() {
        return;
    }
    let listen = listenbrainz_listen(&video_id, &title, &artist, &album, duration_secs, 0);
    let fut = listenbrainz::now_playing(&proxy::http(), &listen);
    runtime().spawn(fut);
}

/// Submit a listen that reached the half-length / four-minute mark.
#[uniffi::export]
pub fn scrobble_listen(video_id: String, title: String, artist: String, album: String, duration_secs: i64, started_unix: i64) {
    if listenbrainz::user().is_none() {
        return;
    }
    let listen = listenbrainz_listen(&video_id, &title, &artist, &album, duration_secs, started_unix);
    let fut = listenbrainz::listen(&proxy::http(), listen);
    runtime().spawn(fut);
}

// ---------------------------------------------------------------------------
// Tier 1 leftovers from the desktop: playlist cover picture, uploads,
// comment likes, playlist sort orders, collaboration and Speed-dial pins.

#[derive(uniffi::Record)]
pub struct CoreSortOption {
    pub name: String,
    pub on: bool,
    pub manual: bool,
    /// The `browse/edit_playlist` actions JSON that saves this order.
    pub actions_json: String,
}

#[derive(uniffi::Record)]
pub struct CoreSortOptions {
    pub items: Vec<CoreSortOption>,
    pub error: String,
}

#[derive(uniffi::Record)]
pub struct CoreCollaboration {
    pub on: bool,
    pub allow_new: bool,
    pub invite_link: String,
    pub private: bool,
    pub collaborators: Vec<String>,
    pub error: String,
}

/// An owned playlist's sort orders (title, artist, recently added, …), as the
/// desktop's sort menu offers them.
#[uniffi::export]
pub fn fetch_playlist_sorts(id: String) -> CoreSortOptions {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::playlist(&api, &id, auth, None).await {
            Ok(c) => CoreSortOptions {
                items: c
                    .sorts
                    .into_iter()
                    .map(|s| CoreSortOption { name: s.name, on: s.on, manual: s.manual, actions_json: s.actions.to_string() })
                    .collect(),
                error: String::new(),
            },
            Err(e) => CoreSortOptions { items: Vec::new(), error: format!("{e:#}") },
        }
    })
}

/// Save one of a playlist's sort orders.
#[uniffi::export]
pub fn apply_playlist_sort(id: String, actions_json: String) -> String {
    let id = id.trim().to_owned();
    let actions: serde_json::Value = match serde_json::from_str(&actions_json) {
        Ok(v) => v,
        Err(e) => return format!("bad sort actions: {e}"),
    };
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::sort_playlist(&api, &id, actions).await)
    })
}

/// Set an owned playlist's cover picture from JPEG bytes (the desktop's
/// pencil on its artwork), as `backend.rs` does for `CoverChange::Set`.
#[uniffi::export]
pub fn set_playlist_cover(id: String, jpeg: Vec<u8>) -> String {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let session = match api.account() {
            Some(s) => s,
            None => return "sign in to change the picture".into(),
        };
        let run = async {
            let blob = session.upload_playlist_cover(&proxy::http(), &id, jpeg).await?;
            ytm::set_playlist_cover(&api, &id, &blob).await
        };
        write_result(run.await)
    })
}

#[uniffi::export]
pub fn remove_playlist_cover(id: String) -> String {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::remove_playlist_cover(&api, &id).await)
    })
}

/// Upload one audio file from `path` to the account's uploads.
#[uniffi::export]
pub fn upload_audio_file(path: String) -> String {
    let path = std::path::PathBuf::from(path.trim());
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let session = match api.account() {
            Some(s) => s,
            None => return "sign in to upload music".into(),
        };
        write_result(session.upload(&proxy::http(), &path).await)
    })
}

/// Delete one of the account's uploaded songs, by its entity id
/// (`CoreTrack.upload_entity`).
#[uniffi::export]
pub fn delete_upload(entity: String) -> String {
    let entity = entity.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::delete_upload(&api, &entity).await)
    })
}

/// Like or unlike a comment, by the action token its page carried
/// (`CoreComment.like_action` / `unlike_action`).
#[uniffi::export]
pub fn perform_comment_action(action: String) -> String {
    let action = action.trim().to_owned();
    if action.is_empty() {
        return "no comment action".into();
    }
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        write_result(api.call("comment/perform_comment_action", serde_json::json!({ "actions": [action] }), auth).await.map(|_| ()))
    })
}

/// An owned playlist's collaboration state and invite link.
#[uniffi::export]
pub fn fetch_collaboration(id: String) -> CoreCollaboration {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        match ytm::collaboration(&api, &id).await {
            Ok(c) => CoreCollaboration {
                on: c.on,
                allow_new: c.allow_new,
                invite_link: c.invite_link.unwrap_or_default(),
                private: c.private,
                collaborators: c.collaborators,
                error: String::new(),
            },
            Err(e) => CoreCollaboration {
                on: false,
                allow_new: false,
                invite_link: String::new(),
                private: false,
                collaborators: Vec::new(),
                error: format!("{e:#}"),
            },
        }
    })
}

/// Change collaboration: "on"/"off" (collaborate switch) or
/// "allow"/"disallow" (let new collaborators join).
#[uniffi::export]
pub fn set_collaboration(id: String, change: String) -> String {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let run = async {
            let c = ytm::collaboration(&api, &id).await?;
            let change = match change.trim() {
                "on" => ytm::CollabChange::Collaborate(true),
                "off" => ytm::CollabChange::Collaborate(false),
                "allow" => ytm::CollabChange::AllowNew(true),
                "disallow" => ytm::CollabChange::AllowNew(false),
                other => anyhow::bail!("unknown collaboration change: {other}"),
            };
            ytm::set_collaboration(&api, &c, change).await
        };
        write_result(run.await)
    })
}

fn speed_dial_target(kind: &str, id: &str) -> Option<model::Target> {
    let id = id.trim().to_owned();
    if id.is_empty() {
        return None;
    }
    Some(match kind.trim() {
        "album" => model::Target::Album(id),
        "playlist" => model::Target::Playlist(id),
        "artist" => model::Target::Artist(id),
        _ => model::Target::Song(model::Track { id, ..Default::default() }),
    })
}

/// Whether an item is pinned to the Speed dial (Listen again): 1 yes, 0 no,
/// -1 unknown (no Listen again card has carried its pin toggle this run).
#[uniffi::export]
pub fn speed_dial_state(kind: String, id: String) -> i64 {
    if kind.trim() == "song" {
        return match ytm::speed_dial_song(id.trim()) {
            Some(true) => 1,
            Some(false) => 0,
            None => -1,
        };
    }
    let Some(target) = speed_dial_target(&kind, &id) else { return -1 };
    match ytm::speed_dial(&target) {
        Some(true) => 1,
        Some(false) => 0,
        None => -1,
    }
}

/// Pin or unpin an item on the Speed dial, when YouTube Music offered the
/// toggle for it this run (Listen again cards).
#[uniffi::export]
pub fn set_speed_dial(kind: String, id: String, pinned: bool) -> String {
    let Some(target) = speed_dial_target(&kind, &id) else {
        return "no item selected".into();
    };
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        write_result(ytm::set_speed_dial(&api, &target, pinned).await)
    })
}

// ---------------------------------------------------------------------------
// Tier 2: Listen Together (Jam), Spotify transfer, playlist suggestions,
// artist releases and song recognition from microphone samples. The
// stateful desktop engines (jam's channels, transfer's Job) are exposed to
// Android as JSON snapshots the Kotlin side polls, since UniFFI has no
// streaming callbacks here.

#[derive(uniffi::Record)]
pub struct CoreRecognizeResult {
    pub found: bool,
    pub title: String,
    pub artist: String,
    /// The matched song's video id, when YouTube Music has it as a song.
    pub video_id: String,
    pub error: String,
}

/// Fill the fields a Kotlin-built track/room JSON may omit, so deserializing
/// the desktop's `model::Track`/`jam::RoomState`/`jam::Cmd` cannot fail on a
/// missing optional.
fn fill_track_defaults(v: &mut serde_json::Value) {
    match v {
        serde_json::Value::Object(map) => {
            if map.contains_key("title") && map.contains_key("id") {
                let defaults: &[(&str, serde_json::Value)] = &[
                    ("artists", serde_json::json!([])),
                    ("album", serde_json::Value::Null),
                    ("duration", serde_json::Value::Null),
                    ("thumbs", serde_json::json!([])),
                    ("track_nr", serde_json::Value::Null),
                    ("plays", serde_json::Value::Null),
                    ("music_video", serde_json::json!(false)),
                    ("video", serde_json::json!(false)),
                    ("explicit", serde_json::json!(false)),
                    ("stands_for", serde_json::Value::Null),
                ];
                for (k, val) in defaults {
                    map.entry(k.to_string()).or_insert_with(|| val.clone());
                }
            }
            if map.contains_key("url") && !map.contains_key("width") {
                map.insert("width".into(), 0.into());
                map.insert("height".into(), 0.into());
            }
            if map.contains_key("queue") || map.contains_key("vid") {
                let defaults: &[(&str, serde_json::Value)] = &[
                    ("queue", serde_json::json!([])),
                    ("index", 0.into()),
                    ("vid", String::new().into()),
                    ("pos", 0.into()),
                    ("playing", serde_json::json!(false)),
                ];
                for (k, val) in defaults {
                    map.entry(k.to_string()).or_insert_with(|| val.clone());
                }
            }
            for child in map.values_mut() {
                fill_track_defaults(child);
            }
        }
        serde_json::Value::Array(a) => a.iter_mut().for_each(fill_track_defaults),
        _ => {}
    }
}

struct JamUi {
    connected: bool,
    closed: String,
    notice: String,
    you: String,
    host: String,
    control: bool,
    queue_allowed: bool,
    members: Vec<jam::Member>,
    state: Option<(jam::RoomState, std::time::Instant)>,
    tick: Option<(jam::Tick, std::time::Instant)>,
    requests: Vec<serde_json::Value>,
    next_seq: u64,
}

impl JamUi {
    fn blank() -> Self {
        Self {
            connected: false,
            closed: String::new(),
            notice: String::new(),
            you: String::new(),
            host: String::new(),
            control: false,
            queue_allowed: true,
            members: Vec::new(),
            state: None,
            tick: None,
            requests: Vec::new(),
            next_seq: 1,
        }
    }

    fn effective_pos_ms(&self) -> Option<u64> {
        if let Some((tick, _)) = &self.tick {
            let pos = tick.position_at(std::time::Instant::now());
            return Some(pos.as_millis() as u64);
        }
        self.state.as_ref().map(|(s, at)| {
            let extra = if s.playing { at.elapsed().as_millis() as u64 } else { 0 };
            s.pos + extra
        })
    }
}

fn jam_slot() -> &'static std::sync::Mutex<Option<jam::Jam>> {
    static JAM: std::sync::OnceLock<std::sync::Mutex<Option<jam::Jam>>> = std::sync::OnceLock::new();
    JAM.get_or_init(|| std::sync::Mutex::new(None))
}

fn jam_ui() -> &'static std::sync::Mutex<JamUi> {
    static UI: std::sync::OnceLock<std::sync::Mutex<JamUi>> = std::sync::OnceLock::new();
    UI.get_or_init(|| std::sync::Mutex::new(JamUi::blank()))
}

/// Drain the room's events into the snapshot `jam_poll` serves.
fn jam_drain() {
    let guard = jam_slot().lock().unwrap_or_else(|e| e.into_inner());
    let Some(jam) = guard.as_ref() else { return };
    let mut ui = jam_ui().lock().unwrap_or_else(|e| e.into_inner());
    while let Some(event) = jam.try_recv() {
        match event {
            jam::Event::Welcome { you, host, control, queue, members } => {
                ui.connected = true;
                ui.closed.clear();
                ui.you = you;
                ui.host = host;
                ui.control = control;
                ui.queue_allowed = queue;
                ui.members = members;
                // The welcome's state/tick follow as their own events.
            }
            jam::Event::Members { host, members } => {
                ui.host = host;
                ui.members = members;
            }
            jam::Event::Control { on, queue } => {
                ui.control = on;
                ui.queue_allowed = queue;
            }
            jam::Event::State(s, at) => {
                ui.state = Some((s, at));
            }
            jam::Event::Tick(t, at) => {
                ui.tick = Some((t, at));
            }
            jam::Event::Req { from, name, cmd } => {
                let seq = ui.next_seq;
                ui.next_seq += 1;
                ui.requests.push(serde_json::json!({
                    "seq": seq,
                    "from": from,
                    "name": name,
                    "cmd": serde_json::to_value(cmd).unwrap_or_default(),
                }));
            }
            jam::Event::Notice(msg) => {
                ui.notice = msg;
            }
            jam::Event::Closed(msg) => {
                ui.connected = false;
                ui.closed = msg;
            }
            jam::Event::Reconnecting => {
                ui.notice = "Reconnecting…".into();
            }
        }
    }
}

fn jam_start_inner(create: bool, code: String, name: String) -> String {
    jam_leave_inner();
    let name = if name.trim().is_empty() { "Guest".to_owned() } else { name.trim().to_owned() };
    let handle = runtime().handle().clone();
    let jam = jam::Jam::start(&handle, code.clone(), create, name);
    *jam_slot().lock().unwrap_or_else(|e| e.into_inner()) = Some(jam);
    {
        let mut ui = jam_ui().lock().unwrap_or_else(|e| e.into_inner());
        *ui = JamUi::blank();
        ui.connected = true;
    }
    serde_json::json!({ "code": code, "url": jam::share_link(&code), "error": "" }).to_string()
}

fn jam_leave_inner() {
    let taken = jam_slot().lock().unwrap_or_else(|e| e.into_inner()).take();
    drop(taken);
    let mut ui = jam_ui().lock().unwrap_or_else(|e| e.into_inner());
    let closed = ui.closed.clone();
    *ui = JamUi::blank();
    ui.closed = closed;
}

/// Start a Listen Together room as its host. Returns JSON `{code,url,error}`.
#[uniffi::export]
pub fn jam_create_room(name: String) -> String {
    jam_start_inner(true, jam::new_code(), name)
}

/// Join a room by its code (the 6 characters, or the `JM…` long form).
#[uniffi::export]
pub fn jam_join_room(code: String, name: String) -> String {
    match jam::normalize_code(&code) {
        Some(code) => jam_start_inner(false, code, name),
        None => serde_json::json!({ "code": "", "url": "", "error": "That room code doesn't look right" }).to_string(),
    }
}

/// The room snapshot as JSON: membership, permissions, the host's queue and
/// playback (with the position already advanced to now), and — for the host —
/// the guests' pending requests (`cmd` is the desktop's `jam::Cmd` JSON).
#[uniffi::export]
pub fn jam_poll() -> String {
    jam_drain();
    let ui = jam_ui().lock().unwrap_or_else(|e| e.into_inner());
    let state = ui.state.as_ref().map(|(s, _)| {
        serde_json::json!({
            "queue": serde_json::to_value(&s.queue).unwrap_or_default(),
            "index": s.index,
            "vid": s.vid,
            "posMs": ui.effective_pos_ms().unwrap_or(s.pos),
            "playing": s.playing,
            "playNow": s.play_now,
            "guestWaiting": s.guest_waiting.limit(),
            "by": s.by,
        })
    });
    serde_json::json!({
        "connected": ui.connected,
        "closed": ui.closed,
        "notice": ui.notice,
        "you": ui.you,
        "host": ui.host,
        "isHost": !ui.you.is_empty() && ui.you == ui.host,
        "control": ui.control,
        "queueAllowed": ui.queue_allowed,
        "members": ui.members.iter().map(|m| serde_json::json!({ "id": m.id, "name": m.name })).collect::<Vec<_>>(),
        "state": state,
        "requests": ui.requests,
    })
    .to_string()
}

/// Host: publish the queue and playback (`jam::RoomState` JSON).
#[uniffi::export]
pub fn jam_send_state(state_json: String) -> String {
    let mut value: serde_json::Value = match serde_json::from_str(&state_json) {
        Ok(v) => v,
        Err(e) => return format!("bad room state: {e}"),
    };
    fill_track_defaults(&mut value);
    let state: jam::RoomState = match serde_json::from_value(value) {
        Ok(s) => s,
        Err(e) => return format!("bad room state: {e}"),
    };
    let guard = jam_slot().lock().unwrap_or_else(|e| e.into_inner());
    match guard.as_ref() {
        Some(jam) => {
            jam.send_state(&state);
            String::new()
        }
        None => "not in a room".into(),
    }
}

/// Host: publish only playback position/play state (the desktop's heartbeat).
#[uniffi::export]
pub fn jam_send_tick(vid: String, pos_ms: i64, playing: bool) {
    let guard = jam_slot().lock().unwrap_or_else(|e| e.into_inner());
    if let Some(jam) = guard.as_ref() {
        jam.send_tick(&jam::Tick { vid, pos: pos_ms.max(0) as u64, playing });
    }
}

/// Host: set what guests may do (control playback, add songs).
#[uniffi::export]
pub fn jam_set_control(on: bool, queue: bool) {
    let guard = jam_slot().lock().unwrap_or_else(|e| e.into_inner());
    if let Some(jam) = guard.as_ref() {
        jam.set_control(on, queue);
    }
}

/// Guest: ask the host to do something (`jam::Cmd` JSON, e.g.
/// `{"k":"add","track":{…}}`, `{"k":"skip"}`, `{"k":"seek","pos":123}`).
#[uniffi::export]
pub fn jam_request(cmd_json: String) -> String {
    let mut value: serde_json::Value = match serde_json::from_str(&cmd_json) {
        Ok(v) => v,
        Err(e) => return format!("bad request: {e}"),
    };
    fill_track_defaults(&mut value);
    let cmd: jam::Cmd = match serde_json::from_value(value) {
        Ok(c) => c,
        Err(e) => return format!("bad request: {e}"),
    };
    let guard = jam_slot().lock().unwrap_or_else(|e| e.into_inner());
    match guard.as_ref() {
        Some(jam) => {
            jam.request(cmd);
            String::new()
        }
        None => "not in a room".into(),
    }
}

/// Host: forget the requests already applied from `jam_poll`.
#[uniffi::export]
pub fn jam_clear_requests() {
    jam_ui().lock().unwrap_or_else(|e| e.into_inner()).requests.clear();
}

/// Leave the room (as host, this closes it for everyone).
#[uniffi::export]
pub fn jam_leave() {
    jam_leave_inner();
}

fn transfer_get() -> std::sync::Arc<transfer::Transfer> {
    static TRANSFER: std::sync::OnceLock<std::sync::Arc<transfer::Transfer>> = std::sync::OnceLock::new();
    TRANSFER
        .get_or_init(|| transfer::Transfer::new(&data_dir(), std::sync::Arc::new(|| {})))
        .clone()
}

fn transfer_rt() -> transfer::TransferRuntime {
    transfer::TransferRuntime::new(std::sync::Arc::new(ytmapi::Api::new(&data_dir())))
}

/// Save the Spotify `sp_dc` cookie (Settings › Connections on the desktop).
#[uniffi::export]
pub fn transfer_set_cookie(sp_dc: String) {
    let t = transfer_get();
    let sp_dc = sp_dc.trim().to_owned();
    let rt = transfer_rt();
    t.set_cookie((!sp_dc.is_empty()).then_some(sp_dc), &rt);
}

/// The Spotify account state as JSON (`state`, `name`, `library` entries).
#[uniffi::export]
pub fn transfer_account() -> String {
    let t = transfer_get();
    let account = t.account.lock().unwrap_or_else(|e| e.into_inner());
    let source_json = |s: &transfer::spotify::Source| match s {
        transfer::spotify::Source::Playlist(id) => format!("playlist:{id}"),
        transfer::spotify::Source::Liked => "liked".to_owned(),
    };
    let value = match &*account {
        transfer::Account::Unknown => serde_json::json!({ "state": "unknown" }),
        transfer::Account::SignedOut => serde_json::json!({ "state": "signedout" }),
        transfer::Account::Loading => serde_json::json!({ "state": "loading" }),
        transfer::Account::SignedIn { name, library } => serde_json::json!({
            "state": "signedin",
            "name": name,
            "library": library.iter().map(|e| serde_json::json!({
                "source": source_json(&e.source),
                "name": e.name,
                "count": e.count,
                "art": e.art,
            })).collect::<Vec<_>>(),
        }),
        transfer::Account::Failed(e) => serde_json::json!({ "state": "failed", "error": e }),
    };
    value.to_string()
}

/// Look up a pasted Spotify playlist link/URI (also works signed out).
#[uniffi::export]
pub fn transfer_lookup(link: String) {
    let t = transfer_get();
    let rt = transfer_rt();
    t.look_up(&rt, &link);
}

/// The lookup's outcome as JSON (`pending`, or `name`/`owner`/`count`/`art`,
/// or `error`).
#[uniffi::export]
pub fn transfer_lookup_status() -> String {
    let t = transfer_get();
    let lookup = t.lookup.lock().unwrap_or_else(|e| e.into_inner());
    let value = match &*lookup {
        None => serde_json::json!({ "pending": false }),
        Some((link, None)) => serde_json::json!({ "link": link, "pending": true }),
        Some((link, Some(Ok(entry)))) => serde_json::json!({
            "link": link, "pending": false, "name": entry.name, "owner": entry.owner,
            "count": entry.count, "art": entry.art,
        }),
        Some((link, Some(Err(e)))) => serde_json::json!({ "link": link, "pending": false, "error": e }),
    };
    value.to_string()
}

/// Start copying a Spotify playlist (or Liked Songs) to a new private
/// playlist or to Liked Music. `resume` picks a stopped transfer back up.
#[uniffi::export]
pub fn transfer_start(source_kind: String, source_value: String, dest_kind: String, dest_value: String, resume: bool) -> String {
    let source = match source_kind.trim() {
        "liked" => transfer::spotify::Source::Liked,
        _ => match transfer::spotify::Source::parse(&source_value) {
            Ok(s) => s,
            Err(e) => return format!("{e:#}"),
        },
    };
    let dest = match dest_kind.trim() {
        "liked" => transfer::Dest::Liked,
        _ => transfer::Dest::Playlist(dest_value.trim().to_owned()),
    };
    let t = transfer_get();
    let rt = transfer_rt();
    t.ensure_account(&rt);
    t.start(&rt, source, dest, resume, false);
    String::new()
}

fn track_json(t: &model::Track) -> serde_json::Value {
    serde_json::json!({
        "id": t.id,
        "title": t.title,
        "artist": t.artists.iter().map(|a| a.name.as_str()).collect::<Vec<_>>().join(", "),
        "duration": t.duration,
        "video": t.video,
    })
}

/// The running transfer's progress as JSON (phase, counts, doubts with their
/// candidates, summary), for the settings screen to poll.
#[uniffi::export]
pub fn transfer_status() -> String {
    let t = transfer_get();
    let resumable = t.resumable.lock().unwrap_or_else(|e| e.into_inner()).is_some();
    let guard = t.job.lock().unwrap_or_else(|e| e.into_inner());
    let Some(job) = guard.as_ref() else {
        return serde_json::json!({ "running": false, "resumable": resumable }).to_string();
    };
    let (phase, error) = match &job.phase {
        transfer::Phase::Reading => ("reading", String::new()),
        transfer::Phase::Searching => ("searching", String::new()),
        transfer::Phase::Checking => ("checking", String::new()),
        transfer::Phase::Review => ("review", String::new()),
        transfer::Phase::Saving => ("saving", String::new()),
        transfer::Phase::Done => ("done", String::new()),
        transfer::Phase::Failed(e) => ("failed", e.clone()),
    };
    let doubts: Vec<serde_json::Value> = job
        .doubts
        .iter()
        .enumerate()
        .map(|(pos, d)| {
            let spotify = job.tracks.get(d.index);
            serde_json::json!({
                "position": pos,
                "index": d.index,
                "spotifyTitle": spotify.map(|t| t.name.clone()).unwrap_or_default(),
                "spotifyArtists": spotify.map(|t| t.artists.join(", ")).unwrap_or_default(),
                "loading": d.loading,
                "decision": format!("{:?}", d.decision),
                "candidates": d.candidates.iter().enumerate().map(|(i, c)| {
                    let mut v = track_json(c);
                    v["pick"] = i.into();
                    v["isVideo"] = d.videos.get(i).copied().unwrap_or(false).into();
                    v
                }).collect::<Vec<_>>(),
            })
        })
        .collect();
    let summary = job.summary.as_ref().map(|s| {
        serde_json::json!({
            "added": s.added,
            "duplicates": s.duplicates,
            "already": s.already,
            "playlists": s.playlists,
            "elapsedSecs": s.elapsed.as_secs(),
        })
    });
    serde_json::json!({
        "running": job.phase.running(),
        "phase": phase,
        "error": error,
        "name": job.name,
        "read": job.read,
        "searched": job.searched(),
        "tracks": job.tracks.len(),
        "saving": job.saving,
        "paused": job.paused,
        "waiting": job.waiting,
        "doubts": doubts,
        "summary": summary,
        "resumable": resumable,
    })
    .to_string()
}

/// Review answer for one doubt: "keep" (the first match), "skip", or "pick"
/// candidate `pick`.
#[uniffi::export]
pub fn transfer_decide(doubt_position: i64, decision: String, pick: i64) {
    let t = transfer_get();
    let decision = match decision.trim() {
        "keep" => transfer::Decision::Keep,
        "skip" => transfer::Decision::Skip,
        _ => transfer::Decision::Pick(pick.max(0) as usize),
    };
    t.decide(doubt_position.max(0) as usize, decision);
}

/// Leave the review and save what was chosen.
#[uniffi::export]
pub fn transfer_finish_review() {
    transfer_get().finish_review();
}

#[uniffi::export]
pub fn transfer_set_paused(paused: bool) {
    transfer_get().set_paused(paused);
}

#[uniffi::export]
pub fn transfer_cancel() {
    transfer_get().cancel();
}

/// A stopped transfer that can be picked back up, as JSON (`present`, `name`,
/// `searched`, `total`).
#[uniffi::export]
pub fn transfer_resumable() -> String {
    let t = transfer_get();
    let guard = t.resumable.lock().unwrap_or_else(|e| e.into_inner());
    match guard.as_ref() {
        None => serde_json::json!({ "present": false }).to_string(),
        Some(r) => serde_json::json!({
            "present": true,
            "name": r.name,
            "searched": r.searched,
            "total": r.total,
            "sourceKey": r.source.key(),
            "dest": match &r.dest {
                transfer::Dest::Playlist(name) => format!("playlist:{name}"),
                transfer::Dest::Liked => "liked".to_owned(),
            },
        })
        .to_string(),
    }
}

/// A batch of an own playlist's suggested songs (the desktop's "Suggested"
/// section when editing a playlist). Empty `token` starts from the playlist's
/// own token; the result's continuation is the reload token for the next batch.
#[uniffi::export]
pub fn fetch_playlist_suggestions(id: String, token: String, refresh: bool) -> TrackPage {
    let id = id.trim().to_owned();
    let token = token.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let found = if token.is_empty() {
            let auth = api.account().is_some();
            match ytm::playlist(&api, &id, auth, None).await {
                Ok(c) => match c.suggestions_token {
                    Some(t) => ytm::playlist_suggestions(&api, &t, false).await,
                    None => Err(anyhow::anyhow!("no suggestions for this playlist")),
                },
                Err(e) => Err(e),
            }
        } else {
            ytm::playlist_suggestions(&api, &token, true).await
        };
        match found {
            Ok(s) => TrackPage {
                tracks: dedupe(s.tracks.iter().map(track_to_core).collect()),
                error: String::new(),
                continuation: s.next.unwrap_or_default(),
            },
            Err(e) => TrackPage { tracks: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

/// An artist's releases, videos and related shelves (below their top songs).
#[uniffi::export]
pub fn fetch_artist_detail(id: String) -> CoreHome {
    let id = id.trim().to_owned();
    runtime().block_on(async move {
        let api = ytmapi::Api::new(&data_dir());
        let auth = api.account().is_some();
        match ytm::artist(&api, &id, auth).await {
            Ok(page) => {
                let cards_shelf = |title: &str, cards: &[model::Card]| CoreShelf {
                    title: title.to_owned(),
                    kind: "cards".into(),
                    tracks: Vec::new(),
                    cards: cards.iter().map(card_to_core).filter(|c| c.kind != "song").collect(),
                };
                let mut shelves: Vec<CoreShelf> = page
                    .releases
                    .iter()
                    .map(|s| cards_shelf(&s.title, &s.cards))
                    .filter(|s| !s.cards.is_empty())
                    .collect();
                for (title, cards) in [
                    ("Music videos", &page.videos),
                    ("Playlists", &page.playlists),
                    ("Similar artists", &page.similar),
                    ("From your library", &page.library),
                ] {
                    if !cards.is_empty() {
                        shelves.push(cards_shelf(title, cards));
                    }
                }
                CoreHome { shelves, error: String::new(), continuation: String::new() }
            }
            Err(e) => CoreHome { shelves: Vec::new(), error: format!("{e:#}"), continuation: String::new() },
        }
    })
}

/// Identify a few seconds of microphone audio (mono samples at
/// `sample_rate` Hz) with the same Shazam fingerprinting the desktop uses,
/// then match it to a song in the account's catalogue.
#[uniffi::export]
pub fn recognize_audio(samples: Vec<f32>, sample_rate: i64) -> CoreRecognizeResult {
    runtime().block_on(async move {
        let rate = sample_rate.max(1) as u32;
        match recognize::identify_samples(&proxy::http(), samples, rate).await {
            Ok(Some((title, artist))) => {
                let api = ytmapi::Api::new(&data_dir());
                let video_id = match ytm::recognized_song(&api, &title, &artist).await {
                    Ok(Ok(t)) => t.id,
                    Ok(Err(Some(t))) => t.id,
                    _ => String::new(),
                };
                CoreRecognizeResult { found: true, title, artist, video_id, error: String::new() }
            }
            Ok(None) => CoreRecognizeResult {
                found: false,
                title: String::new(),
                artist: String::new(),
                video_id: String::new(),
                error: "No match found".into(),
            },
            Err(e) => CoreRecognizeResult {
                found: false,
                title: String::new(),
                artist: String::new(),
                video_id: String::new(),
                error: e,
            },
        }
    })
}

/// One Sing separation model the listener can download (see [sing_models]).
#[derive(uniffi::Record)]
pub struct CoreSingModel {
    pub id: String,
    pub name: String,
    pub description: String,
    pub size: i64,
}

/// Sing's state for the settings card: whether the chosen model is downloaded,
/// a download in flight, and why the last attempt failed.
#[derive(uniffi::Record)]
pub struct CoreSingStatus {
    pub supported: bool,
    pub installed: bool,
    pub downloading: bool,
    pub progress_done: i64,
    pub progress_total: i64,
    pub error: String,
    pub disk_bytes: i64,
    pub model_id: String,
    pub loaded_model: String,
}

fn sing_status() -> CoreSingStatus {
    let (done, total) = sing::install::progress();
    CoreSingStatus {
        supported: sing::supported(),
        installed: sing::install::installed(),
        downloading: sing::install::running(),
        progress_done: done as i64,
        progress_total: total as i64,
        error: sing::install::error().unwrap_or_default(),
        disk_bytes: sing::disk_size() as i64,
        model_id: sing::current_model().id.to_owned(),
        loaded_model: {
            #[cfg(target_os = "android")]
            {
                sing::android::loaded_model().unwrap_or_default()
            }
            #[cfg(not(target_os = "android"))]
            {
                String::new()
            }
        },
    }
}

/// The Sing models on offer, in the settings picker's order.
#[uniffi::export]
pub fn sing_models() -> Vec<CoreSingModel> {
    sing::MODELS
        .iter()
        .map(|m| CoreSingModel {
            id: m.id.to_owned(),
            name: match m.id {
                "kara_2" => "Lead vocal only".into(),
                _ => "All vocals".into(),
            },
            description: match m.id {
                "kara_2" => "Takes out the lead vocal, keeps backing vocals and harmonies.".into(),
                _ => "Takes out all vocals, backing ones too. Works on every song.".into(),
            },
            size: m.size as i64,
        })
        .collect()
}

/// Sing's state now (see [CoreSingStatus]).
#[uniffi::export]
pub fn sing_get_status() -> CoreSingStatus {
    sing_status()
}

/// Choose the Sing model by id (an unknown one is ignored). A loaded session for
/// another model is dropped, so the next segment reloads.
#[uniffi::export]
pub fn sing_set_model(id: String) {
    sing::set_model(&id);
    #[cfg(target_os = "android")]
    sing::android::unload();
}

/// Download (or repair) the chosen model's files. Blocking until done, cancelled
/// ([sing_cancel_download]) or failed — call off the main thread and poll
/// [sing_get_status] for progress. Returns the resulting status.
#[uniffi::export]
pub fn sing_download_model() -> CoreSingStatus {
    if sing::install::begin() {
        let http = proxy::http();
        runtime().block_on(async move {
            sing::install::run(http).await;
        });
    }
    sing_status()
}

/// Stop a Sing model download in flight.
#[uniffi::export]
pub fn sing_cancel_download() {
    sing::install::cancel();
}

/// Delete everything Sing downloaded (and unload its session).
#[uniffi::export]
pub fn sing_remove_download() -> CoreSingStatus {
    #[cfg(target_os = "android")]
    sing::android::unload();
    let _ = sing::uninstall();
    sing_status()
}

/// Point Android Sing at its bundled ONNX Runtime: the app's native library
/// directory, or "" to load by soname (the loader searches the app's library
/// path). The app calls this once at start, after loading the library itself.
#[uniffi::export]
pub fn sing_init(lib_dir: String) -> bool {
    #[cfg(target_os = "android")]
    {
        sing::android::init(&lib_dir)
    }
    #[cfg(not(target_os = "android"))]
    {
        let _ = lib_dir;
        true
    }
}

/// One separated segment: the vocal's left/right samples at the model's rate
/// conversion (the input rate), or the error that stopped it.
#[derive(uniffi::Record)]
pub struct CoreSingSegment {
    pub ok: bool,
    pub error: String,
    pub left: Vec<f32>,
    pub right: Vec<f32>,
}

/// Separate one segment of a song (Android in-process engine; see
/// `sing::android`). Blocking and CPU-heavy: call from the preparation thread,
/// never the audio/main thread.
#[uniffi::export]
pub fn sing_separate_segment(rate: i64, left: Vec<f32>, right: Vec<f32>) -> CoreSingSegment {
    #[cfg(target_os = "android")]
    {
        match sing::android::separate_segment(rate.max(1) as u32, &left, &right) {
            Ok((l, r)) => CoreSingSegment { ok: true, error: String::new(), left: l, right: r },
            Err(e) => CoreSingSegment { ok: false, error: format!("{e:#}"), left: Vec::new(), right: Vec::new() },
        }
    }
    #[cfg(not(target_os = "android"))]
    {
        let _ = (rate, left, right);
        CoreSingSegment { ok: false, error: "sing: in-process separation is Android-only here".into(), left: Vec::new(), right: Vec::new() }
    }
}

/// Drop Sing's loaded ONNX session, returning its memory.
#[uniffi::export]
pub fn sing_unload() {
    #[cfg(target_os = "android")]
    sing::android::unload();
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
    proxy::init(&data_dir());
    listenbrainz::init(&data_dir());
    // Downloads live in <files>/downloads (the same folder the pre-core
    // Android downloader used, so legacy .ts files sit alongside). The
    // per-call settings (format/lyrics/folders) are applied by
    // download_track, which owns the user's current choices.
    downloads::init(
        &data_dir(),
        &data_dir().join("downloads").to_string_lossy(),
        false,
        downloads::FileLyrics::Synced,
        downloads::FileFormat::Aac,
        false,
    );
    ytm::set_podcasts(std::fs::read_to_string(data_dir().join("podcasts")).map(|s| s.trim() == "1").unwrap_or(false));
    ytm::set_home_videos(std::fs::read_to_string(data_dir().join("home_videos")).map(|s| s.trim() == "1").unwrap_or(false));
    true
}
