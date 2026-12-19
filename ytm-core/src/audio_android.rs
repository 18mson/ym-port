use std::sync::atomic::{AtomicBool, AtomicU32, AtomicU64, Ordering};
use std::sync::Arc;
use std::time::Duration;

pub use crate::stream::TrackDecoder;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum State {
    Stopped,
    Playing,
    Paused,
}

pub struct Status {
    pub wanted_gen: AtomicU64,
    pub preview_seq: AtomicU64,
    pub staged_gen: AtomicU64,
    pub speed: Arc<AtomicU32>,
}

impl Default for Status {
    fn default() -> Self {
        Self {
            wanted_gen: AtomicU64::new(0),
            preview_seq: AtomicU64::new(0),
            staged_gen: AtomicU64::new(0),
            speed: Arc::new(AtomicU32::new(1.0f32.to_bits())),
        }
    }
}

impl Status {
    pub fn duration(&self) -> Option<Duration> {
        None
    }

    pub fn position(&self) -> Duration {
        Duration::ZERO
    }

    pub fn speed(&self) -> f32 {
        f32::from_bits(self.speed.load(Ordering::Relaxed))
    }

    pub fn speed_arc(&self) -> Arc<AtomicU32> {
        self.speed.clone()
    }
}

pub enum AudioCmd {
    Play,
    Pause,
    Stop,
    Seek(Duration),
    SetVolume(f32),
    SetSpeed(f32),
    Preview {
        seq: u64,
        decoder: TrackDecoder,
        shared: Arc<crate::stream::Shared>,
    },
    Start {
        generation: u64,
        decoder: TrackDecoder,
        shared: Arc<crate::stream::Shared>,
        at: Duration,
    },
    QueueNext {
        after: u64,
        generation: u64,
        tempo: Box<tempo::Tempo>,
        song_ms: Arc<AtomicU64>,
        shared: Arc<crate::stream::Shared>,
        fallback_duration_ms: u64,
    },
    ClearNext,
}

#[derive(Clone)]
pub struct AudioHandle {
    pub status: Arc<Status>,
    pub paused: Arc<AtomicBool>,
}

impl AudioHandle {
    pub fn new() -> Self {
        Self {
            status: Arc::new(Status::default()),
            paused: Arc::new(AtomicBool::new(false)),
        }
    }

    pub fn send(&self, _cmd: AudioCmd) {}
}

pub mod tempo {
    use std::sync::atomic::{AtomicU32, AtomicU64};
    use std::sync::Arc;
    use std::time::Duration;

    pub struct Tempo;

    impl Tempo {
        pub fn new<S>(_decoder: S, _speed: Arc<AtomicU32>, _offset: Duration, _song_ms: Arc<AtomicU64>) -> Self {
            Self
        }
    }
}
