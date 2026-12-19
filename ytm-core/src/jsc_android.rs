#[cfg(target_os = "android")]
mod android_stub {
    #[derive(Clone)]
    pub struct Solver;

    pub struct Player {
        pub sts: u32,
    }

    impl Solver {
        pub fn new(_data_dir: &std::path::Path) -> Self {
            Self
        }

        pub fn start() -> Self {
            Self
        }

        pub async fn solve(&self, _player: &Player, _n: Option<String>, _s: Option<String>) -> anyhow::Result<(Option<String>, Option<String>)> {
            anyhow::bail!("JS solver not yet wired on Android")
        }

        pub async fn player(&self, _http: &reqwest::Client) -> anyhow::Result<Player> {
            anyhow::bail!("JS player not yet wired on Android")
        }

        pub fn ready(&self) -> bool {
            false
        }

        pub async fn warm(&self, _http: &reqwest::Client) -> anyhow::Result<()> {
            Ok(())
        }
    }
}

#[cfg(target_os = "android")]
pub use android_stub::{Player, Solver};
