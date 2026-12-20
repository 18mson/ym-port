//! Secrets on Android: there is no OS credential store to call from here, so
//! (like upstream's no-keyring fallback) they live in files only this app can
//! read, under the data dir's `vault/` folder. The previous stub silently
//! dropped every secret, which broke the custom proxy URL and every other
//! `vault`-backed setting.

use std::path::{Path, PathBuf};

fn file(data_dir: &Path, name: &str) -> PathBuf {
    let safe: String = name
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() || c == '-' || c == '_' { c } else { '_' })
        .collect();
    data_dir.join("vault").join(safe)
}

pub fn get(name: &str, data_dir: &Path) -> Option<Vec<u8>> {
    std::fs::read(file(data_dir, name)).ok()
}

pub fn set(name: &str, data_dir: &Path, value: &[u8]) -> anyhow::Result<()> {
    let path = file(data_dir, name);
    if let Some(dir) = path.parent() {
        std::fs::create_dir_all(dir)?;
        // The folder holding the secrets is owner-only too, not just the files.
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let _ = std::fs::set_permissions(dir, std::fs::Permissions::from_mode(0o700));
        }
    }
    // Write-then-rename so a crash mid-write never leaves a torn secret.
    let tmp = path.with_extension("tmp");
    std::fs::write(&tmp, value)?;
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        let _ = std::fs::set_permissions(&tmp, std::fs::Permissions::from_mode(0o600));
    }
    std::fs::rename(&tmp, &path)?;
    Ok(())
}

pub fn delete(name: &str, data_dir: &Path) {
    let _ = std::fs::remove_file(file(data_dir, name));
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn round_trips_and_deletes() {
        let dir = std::env::temp_dir().join(format!("ymport-vault-test-{}", std::process::id()));
        assert!(get("proxy", &dir).is_none());
        set("proxy", &dir, b"socks5://h:1").unwrap();
        assert_eq!(get("proxy", &dir).as_deref(), Some(&b"socks5://h:1"[..]));
        // Names with spaces (upstream's "spotify sp_dc") must still work.
        set("spotify sp_dc", &dir, b"x").unwrap();
        assert_eq!(get("spotify sp_dc", &dir).as_deref(), Some(&b"x"[..]));
        delete("proxy", &dir);
        assert!(get("proxy", &dir).is_none());
        let _ = std::fs::remove_dir_all(dir);
    }
}
