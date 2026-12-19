pub fn be32(b: &[u8], off: usize) -> Option<u32> {
    let s = b.get(off..off + 4)?;
    Some(u32::from_be_bytes([s[0], s[1], s[2], s[3]]))
}

pub fn be64(b: &[u8], off: usize) -> Option<u64> {
    let s = b.get(off..off + 8)?;
    Some(u64::from_be_bytes([s[0], s[1], s[2], s[3], s[4], s[5], s[6], s[7]]))
}

pub fn boxes(data: &[u8]) -> impl Iterator<Item = (&[u8], &[u8])> {
    let mut pos = 0;
    std::iter::from_fn(move || {
        if pos + 8 > data.len() {
            return None;
        }
        let size32 = be32(data, pos)? as usize;
        let kind = data.get(pos + 4..pos + 8)?;
        let (hdr, size) = if size32 == 1 && pos + 16 <= data.len() {
            (16, be64(data, pos + 8)? as usize)
        } else if size32 == 0 {
            (8, data.len() - pos)
        } else {
            (8, size32)
        };
        if size < hdr || pos + size > data.len() {
            return None;
        }
        let body = &data[pos + hdr..pos + size];
        pos += size;
        Some((kind, body))
    })
}

pub fn find<'a>(mut data: &'a [u8], path: &[&str]) -> Option<&'a [u8]> {
    for &step in path {
        data = boxes(data).find(|(k, _)| *k == step.as_bytes())?.1;
    }
    Some(data)
}
