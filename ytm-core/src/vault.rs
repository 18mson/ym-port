use std::path::Path;

pub fn get(_name: &str, _data_dir: &Path) -> Option<Vec<u8>> {
    None
}

pub fn set(_name: &str, _data_dir: &Path, _value: &[u8]) -> anyhow::Result<()> {
    Ok(())
}

pub fn delete(_name: &str, _data_dir: &Path) {}
