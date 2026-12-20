//! Sing on Android: the desktop separates in a worker child process that loads a
//! downloaded ONNX Runtime; Android can't spawn that (and the linker won't dlopen a
//! library from the app's files folder), so the app bundles ONNX Runtime in the APK
//! and this loads it in-process, lazily, once per model. One segment at a time, held
//! behind a mutex: segments arrive from the one preparation thread the app runs them
//! on, and a second caller simply waits its turn.

use std::path::PathBuf;
use std::sync::{LazyLock, Mutex, OnceLock};

use anyhow::Context;

use super::client::Ep;
use super::worker::Mdx;
use super::{Model, install};

/// Where `libonnxruntime.so` is: the app's native library dir when the library was
/// extracted there, else empty (a bare soname, which the loader finds in the app's
/// own library path — the app loads it with `System.loadLibrary` first either way).
static LIB_DIR: OnceLock<PathBuf> = OnceLock::new();

struct Loaded {
    model_id: &'static str,
    mdx: Mdx,
}

static LOADED: LazyLock<Mutex<Option<Loaded>>> = LazyLock::new(|| Mutex::new(None));

/// Point Sing at its bundled ONNX Runtime. Called once at app start; a later call
/// with the same folder is a no-op.
pub fn init(lib_dir: &str) -> bool {
    let dir = PathBuf::from(lib_dir);
    match LIB_DIR.set(dir.clone()) {
        Ok(()) => true,
        Err(existing) => existing == dir,
    }
}

fn lib_path() -> PathBuf {
    match LIB_DIR.get() {
        Some(dir) if !dir.as_os_str().is_empty() => dir.join(install::RUNTIME_LIB),
        _ => PathBuf::from(install::RUNTIME_LIB),
    }
}

/// The model `m`'s session, loaded (and its files verified) when it isn't yet.
fn session(m: &'static Model) -> anyhow::Result<std::sync::MutexGuard<'static, Option<Loaded>>> {
    let mut guard = LOADED.lock().unwrap_or_else(|e| e.into_inner());
    let ready = guard.as_ref().is_some_and(|l| l.model_id == m.id);
    if !ready {
        // Off the audio path (a preparation thread calls this): checking some 60 MB
        // of file hash here is the same first-use check the worker engine does.
        install::verify(m)?;
        let model_file = install::model_path(&super::dir(), m);
        let threads = std::thread::available_parallelism().map(|n| n.get()).unwrap_or(2).clamp(1, 4);
        let mdx = Mdx::load_from(&lib_path(), &model_file, m, Ep::Cpu, threads)
            .with_context(|| format!("load ONNX Runtime for {}", m.id))?;
        *guard = Some(Loaded { model_id: m.id, mdx });
    }
    Ok(guard)
}

/// Separate one segment: the vocal of `l`/`r` at `rate` Hz, at the same rate. The
/// same computation (and resampling) as the worker process's `separate`.
pub fn separate_segment(rate: u32, l: &[f32], r: &[f32]) -> anyhow::Result<(Vec<f32>, Vec<f32>)> {
    if LIB_DIR.get().is_none() {
        anyhow::bail!("sing: not initialised (no bundled ONNX Runtime path)");
    }
    let model = super::current_model();
    let mut guard = session(model)?;
    let loaded = guard.as_mut().expect("session just loaded");
    super::worker::separate(&mut loaded.mdx, rate, l, r)
}

/// Drop the loaded session (model removed, or Sing uninstalled): the next segment
/// loads the model again.
pub fn unload() {
    *LOADED.lock().unwrap_or_else(|e| e.into_inner()) = None;
}

/// Whether a session is loaded (for status/diagnostics).
pub fn loaded_model() -> Option<String> {
    LOADED.lock().unwrap_or_else(|e| e.into_inner()).as_ref().map(|l| l.model_id.to_owned())
}
