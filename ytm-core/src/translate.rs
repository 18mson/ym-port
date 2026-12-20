//! Romanization and translation of lyric lines, the way the better-lyrics extension gets
//! them (translation.ts): Unison's translate endpoint first, which answers both at once,
//! then Google Translate's keyless `gtx` endpoint for whatever is still missing. Lyrics
//! that ship their own (Apple-style TTML) use those instead; see the renderer.
//! Results are cached on disk per song, source and target language, in `translations/`:
//! the least recently used go when the folder passes `CAP`, and any left unused for `TTL`.

use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU32, Ordering};
use std::time::{Duration, SystemTime};

use serde::{Deserialize, Serialize};
use serde_json::Value;

const UNISON_TRANSLATE: &str = "https://unison.betterlyrics.org/translate";
/// Same API under two client IDs. Google sometimes answers the first with a 429
/// "automated queries" page for a while; the Chrome dictionary extension's client
/// keeps working when it does.
const ENDPOINTS: [(&str, &str); 2] = [
    ("https://translate.googleapis.com/translate_a/single", "gtx"),
    ("https://clients5.google.com/translate_a/single", "dict-chrome-ex"),
];
const BATCH_SEPARATOR: &str = "\n\n;\n\n";

/// Per-line extras, index-aligned with the lines they were asked for.
#[derive(Clone, Debug, Default, Serialize, Deserialize)]
pub struct Extras {
    pub roman: Vec<Option<String>>,
    pub trans: Vec<Option<String>>,
    /// Furigana for Japanese lines: `(surface, reading)` segments covering the whole
    /// line, the reading empty except on runs of kanji. `None` where a line has no
    /// kanji or its reading could not be aligned with confidence.
    #[serde(default)]
    pub furigana: Vec<Option<Vec<(String, String)>>>,
    /// Fingerprint of the lines these were made from. The same song can be shown from a
    /// different source (a custom pick) with the same number of lines, and that source's
    /// translation must not be served in its place.
    #[serde(default)]
    pub lines_hash: u64,
}

/// The folder's size, past which the least recently used entries go.
const CAP: u64 = 25 * 1024 * 1024;
/// An entry unused this long goes (seconds).
const TTL: u64 = 28 * 24 * 60 * 60;
/// The folder is trimmed after this many writes, and when the app starts.
const SWEEP_EVERY: u32 = 25;

pub struct Client {
    http: reqwest::Client,
    dir: PathBuf,
    writes: AtomicU32,
}

impl Client {
    pub fn new(http: reqwest::Client, data_dir: &Path) -> Self {
        let dir = data_dir.join("translations");
        let startup = dir.clone();
        std::thread::spawn(move || sweep(&startup, SystemTime::now(), CAP));
        Self { http, dir, writes: AtomicU32::new(0) }
    }

    /// The kept extras in `file` if they were made from these lines, marking it as used.
    /// One unused for `TTL` is deleted instead.
    fn load(&self, file: &Path, hash: u64, len: usize, now: SystemTime) -> Option<Extras> {
        if expired(&std::fs::metadata(file).ok()?, now) {
            let _ = std::fs::remove_file(file);
            return None;
        }
        let e = serde_json::from_slice::<Extras>(&std::fs::read(file).ok()?).ok()?;
        if e.roman.len() != len || e.lines_hash != hash {
            return None;
        }
        crate::cache::touch(file);
        Some(e)
    }

    fn store(&self, file: &Path, e: &Extras, now: SystemTime) {
        if let Err(err) = crate::cache::write_atomic(file, &serde_json::to_vec(e).unwrap_or_default()) {
            log::warn!("translations: couldn't write {}: {err}", file.display());
        }
        if self.writes.fetch_add(1, Ordering::Relaxed) % SWEEP_EVERY == SWEEP_EVERY - 1 {
            sweep(&self.dir, now, CAP);
        }
    }

    /// Romanization (non-Latin lines only) and translation into `target` for `lines`.
    /// `cache_key` names the song and source; `lang` is the language the lyrics say they're in.
    pub async fn extras(&self, cache_key: &str, lines: &[String], lang: Option<&str>, target: &str, translate: bool) -> Option<Extras> {
        // A romanization-only result must not satisfy a later request for translations.
        let suffix = if translate { "" } else { "_roman_only" };
        let file = self.dir.join(format!("{}.json", safe_name(&format!("{cache_key}_{target}{suffix}"))));
        let hash = lines_hash(lines);
        if let Some(mut e) = self.load(&file, hash, lines.len(), SystemTime::now()) {
            // Entries cached before furigana existed get theirs from the romanization
            // they already carry, so nobody waits on a refetch for it.
            if e.furigana.len() != lines.len() {
                e.furigana = compute_furigana(lines, &e.roman, lang);
                self.store(&file, &e, SystemTime::now());
            }
            return Some(e);
        }
        // Distinct non-empty lines only; choruses repeat.
        let mut uniq: Vec<&str> = Vec::new();
        for l in lines.iter().map(|l| l.trim()).filter(|l| !l.is_empty() && *l != "♪") {
            if !uniq.contains(&l) {
                uniq.push(l);
            }
        }
        if uniq.is_empty() {
            return None;
        }
        let mut roman: Vec<Option<String>> = vec![None; uniq.len()];
        let mut trans: Vec<Option<String>> = vec![None; uniq.len()];
        let mut complete = true;

        match self.unison(&uniq, lang, target).await {
            Ok(rows) => {
                for (i, (t, r)) in rows.into_iter().enumerate() {
                    if let Some(t) = t.filter(|t| !t.eq_ignore_ascii_case(uniq[i])) {
                        trans[i] = Some(t);
                    }
                    if let Some(r) = r.filter(|r| non_latin(uniq[i]) && !r.eq_ignore_ascii_case(uniq[i])) {
                        roman[i] = Some(r);
                    }
                }
            }
            Err(e) => log::info!("unison translate: {e:#}"),
        }

        // Google for the rest.
        let need_roman: Vec<usize> = (0..uniq.len()).filter(|&i| roman[i].is_none() && non_latin(uniq[i])).collect();
        if !need_roman.is_empty() {
            let texts: Vec<&str> = need_roman.iter().map(|&i| uniq[i]).collect();
            let rl = romanization_language(lang, &texts);
            match self.romanize(&texts, &rl).await {
                Ok(out) => {
                    for (k, &i) in need_roman.iter().enumerate() {
                        roman[i] = out.get(k).cloned().flatten().filter(|r| !r.eq_ignore_ascii_case(uniq[i]));
                    }
                }
                Err(e) => {
                    complete = false;
                    log::warn!("romanization failed: {e:#}");
                }
            }
        }
        let need_trans: Vec<usize> = (0..uniq.len()).filter(|&i| trans[i].is_none()).collect();
        if translate && !need_trans.is_empty() && lang.is_none_or(|l| !same_lang(l, target) || need_trans.iter().any(|&i| non_latin(uniq[i]))) {
            // Non-Latin lines first, like the extension, so one language leads detection.
            let mut order = need_trans.clone();
            order.sort_by_key(|&i| !non_latin(uniq[i]));
            let texts: Vec<&str> = order.iter().map(|&i| uniq[i]).collect();
            match self.translate(&texts, target).await {
                Ok(out) => {
                    for (k, &i) in order.iter().enumerate() {
                        trans[i] = out.get(k).cloned().flatten().filter(|t| !t.eq_ignore_ascii_case(uniq[i]));
                    }
                }
                Err(e) => {
                    complete = false;
                    log::warn!("translation failed: {e:#}");
                }
            }
        }

        let pick = |table: &[Option<String>], l: &str| uniq.iter().position(|u| *u == l.trim()).and_then(|i| table[i].clone());
        let roman: Vec<Option<String>> = lines.iter().map(|l| pick(&roman, l)).collect();
        let furigana = compute_furigana(lines, &roman, lang);
        let e = Extras {
            trans: lines.iter().map(|l| pick(&trans, l)).collect(),
            roman,
            furigana,
            lines_hash: hash,
        };
        if complete {
            self.store(&file, &e, SystemTime::now());
        }
        Some(e)
    }

    /// Unison answers translation and romanization for every line in one request.
    async fn unison(&self, lines: &[&str], lang: Option<&str>, target: &str) -> anyhow::Result<Vec<(Option<String>, Option<String>)>> {
        let mut body = serde_json::json!({ "lines": lines, "to": target });
        if let Some(l) = lang {
            body["from"] = l.into();
        }
        let v: Value = self.http.post(UNISON_TRANSLATE).json(&body).timeout(Duration::from_secs(15)).send().await?.error_for_status()?.json().await?;
        let rows = v["lines"].as_array().ok_or_else(|| anyhow::anyhow!("{}", v["error"].as_str().unwrap_or("no lines")))?;
        anyhow::ensure!(rows.len() == lines.len(), "unison answered {} lines for {}", rows.len(), lines.len());
        Ok(rows
            .iter()
            .map(|r| {
                let t = r["translation"].as_str().filter(|_| r["needsTranslation"].as_bool().unwrap_or(true)).map(|s| s.trim().to_owned()).filter(|s| !s.is_empty());
                let ro = r["romanization"].as_str().map(|s| s.trim().to_owned()).filter(|s| !s.is_empty());
                (t, ro)
            })
            .collect())
    }

    async fn call(&self, query: &[(&str, &str)], text: &str) -> anyhow::Result<Value> {
        let mut last = None;
        for (url, client) in ENDPOINTS {
            let mut q = vec![("client", client)];
            q.extend_from_slice(query);
            let resp = self.http.post(url).query(&q).form(&[("q", text)]).timeout(Duration::from_secs(15)).send().await?;
            match resp.error_for_status() {
                Ok(r) => return Ok(r.json().await?),
                Err(e) => last = Some(e),
            }
        }
        Err(last.expect("at least one endpoint").into())
    }

    /// Romanization comes back as one run-on string, so lines are joined with a numeric
    /// separator that survives (`romanizeBatch`).
    async fn romanize(&self, lines: &[&str], lang: &str) -> anyhow::Result<Vec<Option<String>>> {
        let mut sep = "0000".to_owned();
        while lines.iter().any(|l| l.contains(&sep)) {
            sep.push('0');
        }
        let latn = format!("{lang}-Latn");
        let v = self.call(&[("sl", lang), ("tl", &latn), ("dt", "t"), ("dt", "rm")], &lines.join(&format!(" {sep} "))).await?;
        let mut full = String::new();
        for part in v[0].as_array().into_iter().flatten() {
            if let Some(r) = part[3].as_str().or_else(|| part[2].as_str()) {
                full.push_str(r);
            }
        }
        let out: Vec<Option<String>> = full.split(sep.as_str()).map(|s| Some(s.trim().to_owned()).filter(|s| !s.is_empty())).collect();
        anyhow::ensure!(out.len() == lines.len(), "romanization split into {} parts, expected {}", out.len(), lines.len());
        Ok(out)
    }

    /// `translateBatch`'s Google pass: lines joined with a separator Google keeps.
    async fn translate(&self, lines: &[&str], target: &str) -> anyhow::Result<Vec<Option<String>>> {
        let v = self.call(&[("sl", "auto"), ("tl", target), ("dt", "t")], &lines.join(BATCH_SEPARATOR)).await?;
        let text: String = v[0].as_array().into_iter().flatten().filter_map(|s| s[0].as_str()).collect();
        let mut out: Vec<String> = text.split(BATCH_SEPARATOR).map(str::to_owned).collect();
        if out.len() < lines.len() {
            let semi: Vec<String> = text.split(';').filter(|l| !l.trim().is_empty()).map(str::to_owned).collect();
            let nl: Vec<String> = text.lines().filter(|l| !l.trim().is_empty()).map(str::to_owned).collect();
            if semi.len() == lines.len() {
                out = semi;
            } else if nl.len() == lines.len() {
                out = nl;
            } else if out.len() == 1 && lines.len() > 1 {
                anyhow::bail!("translation failed to split: expected {}, got 1", lines.len());
            }
        }
        Ok((0..lines.len()).map(|i| out.get(i).map(|s| s.trim().to_owned()).filter(|s| !s.is_empty())).collect())
    }
}

/// Whether an entry last used at its modified time has gone unused for `TTL`.
fn expired(meta: &std::fs::Metadata, now: SystemTime) -> bool {
    meta.modified().ok().and_then(|m| now.duration_since(m).ok()).is_some_and(|age| age.as_secs() >= TTL)
}

/// Delete entries unused for `TTL`, then the least recently used until the folder is within `cap`.
fn sweep(dir: &Path, now: SystemTime, cap: u64) {
    let (evicted, total) = crate::cache::trim(dir, ".json", cap, |_, meta| expired(meta, now));
    if evicted > 0 {
        log::info!("translations: evicted {evicted} least recently used entries, {total} bytes left");
    }
}

fn safe_name(s: &str) -> String {
    s.chars().map(|c| if c.is_ascii_alphanumeric() || matches!(c, '-' | '_') { c } else { '_' }).collect()
}

/// A fingerprint of the exact lines extras were made from, so a cached set is only ever
/// reused for the same lyrics.
fn lines_hash(lines: &[String]) -> u64 {
    use std::hash::{Hash, Hasher};
    let mut h = std::collections::hash_map::DefaultHasher::new();
    lines.len().hash(&mut h);
    for l in lines {
        l.hash(&mut h);
    }
    h.finish()
}

fn same_lang(a: &str, b: &str) -> bool {
    let base = |s: &str| s.split(['-', '_']).next().unwrap_or_default().to_ascii_lowercase();
    base(a) == base(b)
}

/// Languages Google romanizes (`ROMANIZATION_LANGUAGES`).
const ROMANIZATION_LANGUAGES: &[&str] = &["ja", "ko", "zh", "ru", "hi", "ar", "th", "el", "he", "bn", "ta", "te", "ml", "kn", "gu", "pa", "si", "my", "ka", "km", "lo", "uk", "bg", "sr", "fa", "ur"];

/// `resolveRomanizationLanguage`: the lyrics' language if Google romanizes it, else
/// the script most lines are written in.
fn romanization_language(lang: Option<&str>, lines: &[&str]) -> String {
    if let Some(l) = lang.filter(|l| ROMANIZATION_LANGUAGES.iter().any(|r| same_lang(l, r))) {
        return l.to_owned();
    }
    let mut tally: Vec<(&str, usize)> = Vec::new();
    for l in lines {
        if let Some(d) = script_language(l) {
            match tally.iter_mut().find(|(k, _)| *k == d) {
                Some((_, n)) => *n += 1,
                None => tally.push((d, 1)),
            }
        }
    }
    tally.into_iter().max_by_key(|(_, n)| *n).map_or("auto".to_owned(), |(k, _)| k.to_owned())
}

/// `detectNonLatinLanguage`: the language a script points to, in the same order.
#[allow(clippy::single_range_in_vec_init)]
pub fn script_language(s: &str) -> Option<&'static str> {
    let has = |r: &[std::ops::RangeInclusive<u32>]| s.chars().any(|c| r.iter().any(|r| r.contains(&(c as u32))));
    let table: &[(&[std::ops::RangeInclusive<u32>], &str)] = &[
        (&[0x3040..=0x309F, 0x30A0..=0x30FF, 0x31F0..=0x31FF, 0xFF66..=0xFF9F], "ja"),
        (&[0xAC00..=0xD7AF, 0x1100..=0x11FF, 0x3130..=0x318F], "ko"),
        (&[0x4E00..=0x9FFF, 0x3400..=0x4DBF, 0xF900..=0xFAFF, 0x20000..=0x2A6DF], "zh"),
        (&[0x0400..=0x04FF, 0x0500..=0x052F], "ru"),
        (&[0x0900..=0x097F], "hi"),
        (&[0x0600..=0x06FF, 0x0750..=0x077F], "ar"),
        (&[0x0E00..=0x0E7F], "th"),
        (&[0x0370..=0x03FF], "el"),
        (&[0x0590..=0x05FF], "he"),
        (&[0x0980..=0x09FF], "bn"),
        (&[0x0B80..=0x0BFF], "ta"),
        (&[0x0C00..=0x0C7F], "te"),
        (&[0x0D00..=0x0D7F], "ml"),
        (&[0x0C80..=0x0CFF], "kn"),
        (&[0x0A80..=0x0AFF], "gu"),
        (&[0x0A00..=0x0A7F], "pa"),
        (&[0x0D80..=0x0DFF], "si"),
        (&[0x1000..=0x109F], "my"),
        (&[0x10A0..=0x10FF], "ka"),
        (&[0x1780..=0x17FF], "km"),
        (&[0x0E80..=0x0EFF], "lo"),
    ];
    table.iter().find(|(r, _)| has(r)).map(|(_, l)| *l)
}

/// Whether a line has letters outside the Latin script (kana, hangul, Cyrillic, ...).
pub fn non_latin(s: &str) -> bool {
    s.chars().any(|c| c.is_alphabetic() && !matches!(c as u32, 0..=0x024F | 0x1E00..=0x1EFF | 0x2C60..=0x2C7F | 0xA720..=0xA7FF | 0xFF21..=0xFF5A))
}

fn is_kanji(c: char) -> bool {
    matches!(c as u32, 0x4E00..=0x9FFF | 0x3400..=0x4DBF | 0xF900..=0xFAFF | 0x20000..=0x2A6DF)
}

fn is_kana(c: char) -> bool {
    matches!(c as u32, 0x3040..=0x309F | 0x30A0..=0x30FF | 0x31F0..=0x31FF | 0xFF66..=0xFF9F)
}

fn to_hiragana(c: char) -> char {
    match c as u32 {
        0x30A0..=0x30FF => char::from_u32(c as u32 - 0x60).unwrap_or(c),
        _ => c,
    }
}

/// Furigana for every line that is Japanese, aligned from its romanization.
fn compute_furigana(lines: &[String], roman: &[Option<String>], lang: Option<&str>) -> Vec<Option<Vec<(String, String)>>> {
    let declared = lang.is_some_and(|l| l.split(['-', '_']).next().is_some_and(|b| b.eq_ignore_ascii_case("ja")));
    lines
        .iter()
        .zip(roman.iter())
        .map(|(l, r)| {
            if !declared && script_language(l) != Some("ja") {
                return None;
            }
            r.as_deref().and_then(|r| align_furigana(l, r))
        })
        .collect()
}

/// One romaji mora: the longest table entry starting at `s`, as `(kana, romaji len)`.
fn romaji_mora(s: &[char]) -> Option<(&'static str, usize)> {
    const TABLE: &[(&str, &str)] = &[
        ("kya", "きゃ"), ("kyu", "きゅ"), ("kyo", "きょ"), ("sha", "しゃ"), ("shu", "しゅ"), ("syo", "しょ"), ("shi", "し"), ("si", "し"),
        ("cha", "ちゃ"), ("chu", "ちゅ"), ("cho", "ちょ"), ("chi", "ち"), ("ti", "ち"), ("tsu", "つ"), ("tu", "つ"), ("tsa", "つぁ"),
        ("nya", "にゃ"), ("nyu", "にゅ"), ("nyo", "にょ"), ("hya", "ひゃ"), ("hyu", "ひゅ"), ("hyo", "ひょ"), ("mya", "みゃ"), ("myu", "みゅ"),
        ("myo", "みょ"), ("rya", "りゃ"), ("ryu", "りゅ"), ("ryo", "りょ"), ("gya", "ぎゃ"), ("gyu", "ぎゅ"), ("gyo", "ぎょ"), ("ja", "じゃ"),
        ("ju", "じゅ"), ("jo", "じょ"), ("ji", "じ"), ("zi", "じ"), ("dya", "ぢゃ"), ("dyu", "ぢゅ"), ("dyo", "ぢょ"), ("di", "ぢ"), ("du", "づ"),
        ("bya", "びゃ"), ("byu", "びゅ"), ("byo", "びょ"), ("pya", "ぴゃ"), ("pyu", "ぴゅ"), ("pyo", "ぴょ"),
        ("ka", "か"), ("ki", "き"), ("ku", "く"), ("ke", "け"), ("ko", "こ"), ("ga", "が"), ("gi", "ぎ"), ("gu", "ぐ"), ("ge", "げ"), ("go", "ご"),
        ("sa", "さ"), ("su", "す"), ("se", "せ"), ("so", "そ"), ("za", "ざ"), ("zu", "ず"), ("ze", "ぜ"), ("zo", "ぞ"),
        ("ta", "た"), ("te", "て"), ("to", "と"), ("da", "だ"), ("de", "で"), ("do", "ど"), ("na", "な"), ("ni", "に"), ("nu", "ぬ"), ("ne", "ね"),
        ("no", "の"), ("ha", "は"), ("hi", "ひ"), ("fu", "ふ"), ("hu", "ふ"), ("he", "へ"), ("ho", "ほ"), ("ba", "ば"), ("bi", "び"), ("bu", "ぶ"),
        ("be", "べ"), ("bo", "ぼ"), ("pa", "ぱ"), ("pi", "ぴ"), ("pu", "ぷ"), ("pe", "ぺ"), ("po", "ぽ"), ("ma", "ま"), ("mi", "み"), ("mu", "む"),
        ("me", "め"), ("mo", "も"), ("ya", "や"), ("yu", "ゆ"), ("yo", "よ"), ("ra", "ら"), ("ri", "り"), ("ru", "る"), ("re", "れ"), ("ro", "ろ"),
        ("wa", "わ"), ("wo", "を"), ("a", "あ"), ("i", "い"), ("u", "う"), ("e", "え"), ("o", "お"),
    ];
    for len in (1..=3).rev() {
        if s.len() < len {
            continue;
        }
        let head: String = s[..len].iter().collect();
        if let Some((_, kana)) = TABLE.iter().find(|(r, _)| *r == head) {
            return Some((kana, len));
        }
    }
    None
}

/// Long vowels spelt the ways romanizations spell them (`ō`, `ou`) as plain vowels.
fn expand_long_vowels(word: &str) -> String {
    word.chars().flat_map(|c| match c {
        'ā' | 'â' => ['a', 'a'],
        'ī' | 'î' => ['i', 'i'],
        'ū' | 'û' => ['u', 'u'],
        'ē' | 'ê' => ['e', 'e'],
        'ō' | 'ô' => ['o', 'u'],
        _ => [c, '\0'],
    }).filter(|c| *c != '\0').collect()
}

/// A romanization back into the kana it was read from, for lining its reading up
/// against the kanji it belongs to. Words already Latin in the original line stay
/// out: they were never kana, and would only be eaten by a neighbouring kanji run.
fn romaji_to_kana(roman: &str, line: &str) -> String {
    let latin: std::collections::HashSet<String> = line
        .split(|c: char| !c.is_ascii_alphabetic())
        .filter(|w| w.len() >= 2)
        .map(|w| w.to_ascii_lowercase())
        .collect();
    let cleaned: String = roman.chars().map(|c| if c == '\'' || c == '’' { '\0' } else { c }).filter(|c| *c != '\0').collect();
    let mut out = String::new();
    for word in cleaned.split(|c: char| !(c.is_alphabetic())).filter(|w| !w.is_empty()) {
        let word = word.to_lowercase();
        if latin.contains(&word) {
            continue;
        }
        let expanded = expand_long_vowels(&word);
        let s: Vec<char> = expanded.chars().collect();
        let mut i = 0;
        while i < s.len() {
            // Doubled consonants and `tch` begin with the small っ.
            if s[i..].starts_with(&['t', 'c', 'h']) {
                out.push('っ');
                i += 1;
                continue;
            }
            if i + 1 < s.len() && s[i] == s[i + 1] && s[i].is_ascii_alphabetic() && !"aeioun".contains(s[i]) {
                out.push('っ');
                i += 1;
                continue;
            }
            // A nasal before a consonant (or at the end) is ん, not the start of a mora.
            if (s[i] == 'n' || s[i] == 'm') && (i + 1 == s.len() || !"aeiouy".contains(s[i + 1])) {
                out.push('ん');
                i += 1;
                continue;
            }
            match romaji_mora(&s[i..]) {
                Some((kana, len)) => {
                    out.push_str(kana);
                    i += len;
                }
                None => i += 1,
            }
        }
    }
    out
}

/// How well an original kana sits on a reading kana: exact, or a spelling the
/// reading of that kana is actually pronounced with (`は` as わ, the long mark ー
/// standing for whatever vowel a long vowel was romanized from).
fn kana_match(orig: char, read: char) -> Option<i32> {
    let orig = to_hiragana(orig);
    if orig == read {
        return Some(10);
    }
    let pair = (orig, read);
    if matches!(pair, ('は', 'わ') | ('へ', 'え') | ('を', 'お') | ('ぢ', 'じ') | ('づ', 'ず')) {
        return Some(9);
    }
    if orig == 'ー' && matches!(read, 'あ' | 'い' | 'う' | 'え' | 'お') {
        return Some(6);
    }
    if matches!(pair, ('ぁ', 'あ') | ('ぃ', 'い') | ('ぅ', 'う') | ('ぇ', 'え') | ('ぉ', 'お') | ('ゃ', 'や') | ('ゅ', 'ゆ') | ('ょ', 'よ') | ('っ', 'つ')) {
        return Some(6);
    }
    None
}

/// `(surface, reading)` segments covering `line`, the reading set on each run of
/// kanji and empty elsewhere. The line's romanization is turned back into kana and
/// lined up against the line (kana have to match, kanji take what falls between
/// them); a line-up that needs a kana skipped either way is not trusted.
fn align_furigana(line: &str, roman: &str) -> Option<Vec<(String, String)>> {
    let orig: Vec<char> = line.chars().collect();
    if !orig.iter().any(|c| is_kanji(*c)) {
        return None;
    }
    let read: Vec<char> = romaji_to_kana(roman, line).chars().collect();
    if read.is_empty() {
        return None;
    }
    #[derive(Clone, Copy, PartialEq)]
    enum Step {
        Kana,
        Kanji { run: usize, rd: usize },
        Other,
        SkipKana,
        SkipRead,
    }
    let (n, m) = (orig.len(), read.len());
    const NEG: i32 = i32::MIN / 4;
    let mut best = vec![vec![NEG; m + 1]; n + 1];
    let mut choice: Vec<Vec<Option<Step>>> = vec![vec![None; m + 1]; n + 1];
    best[n][m] = 0;
    for i in (0..=n).rev() {
        for j in (0..=m).rev() {
            if i == n && j == m {
                continue;
            }
            let (mut b, mut ch) = (NEG, None);
            let consider = |score: i32, step: Step, b: &mut i32, ch: &mut Option<Step>| {
                if score > *b {
                    *b = score;
                    *ch = Some(step);
                }
            };
            if j < m && best[i][j + 1] > NEG / 2 {
                consider(best[i][j + 1] - 8, Step::SkipRead, &mut b, &mut ch);
            }
            if i < n {
                let c = orig[i];
                if is_kana(c) {
                    if j < m {
                        if let Some(s) = kana_match(c, read[j]) {
                            if best[i + 1][j + 1] > NEG / 2 {
                                consider(best[i + 1][j + 1] + s, Step::Kana, &mut b, &mut ch);
                            }
                        }
                    }
                    if best[i + 1][j] > NEG / 2 {
                        consider(best[i + 1][j] - 8, Step::SkipKana, &mut b, &mut ch);
                    }
                } else if is_kanji(c) {
                    // Longest run first: a compound (今日) takes its whole reading
                    // rather than splitting it between its kanji.
                    let mut longest = 0;
                    while i + longest < n && is_kanji(orig[i + longest]) {
                        longest += 1;
                    }
                    for run in (1..=longest).rev() {
                        for rd in 1..=(m - j) {
                            if best[i + run][j + rd] > NEG / 2 {
                                consider(best[i + run][j + rd], Step::Kanji { run, rd }, &mut b, &mut ch);
                            }
                        }
                    }
                } else if best[i + 1][j] > NEG / 2 {
                    consider(best[i + 1][j], Step::Other, &mut b, &mut ch);
                }
            }
            best[i][j] = b;
            choice[i][j] = ch;
        }
    }
    if choice[0][0].is_none() {
        return None;
    }
    let mut segs: Vec<(String, String)> = Vec::new();
    let mut plain = String::new();
    let (mut i, mut j) = (0, 0);
    while i < n || j < m {
        match choice[i][j]? {
            Step::Kana => {
                plain.push(orig[i]);
                i += 1;
                j += 1;
            }
            Step::Other => {
                plain.push(orig[i]);
                i += 1;
            }
            Step::Kanji { run, rd } => {
                if !plain.is_empty() {
                    segs.push((std::mem::take(&mut plain), String::new()));
                }
                segs.push((orig[i..i + run].iter().collect(), read[j..j + rd].iter().collect()));
                i += run;
                j += rd;
            }
            // A reading that cannot be lined up cleanly keeps its kanji bare.
            Step::SkipKana | Step::SkipRead => return None,
        }
    }
    if !plain.is_empty() {
        segs.push((plain, String::new()));
    }
    Some(segs)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn client(name: &str) -> Client {
        let dir = std::env::temp_dir().join(format!("ytm-rs-translations-test-{name}"));
        let _ = std::fs::remove_dir_all(&dir);
        Client { http: reqwest::Client::new(), dir, writes: AtomicU32::new(0) }
    }

    fn extras(lines: &[String]) -> Extras {
        Extras { roman: vec![None; lines.len()], trans: lines.iter().map(|l| Some(format!("{l}!"))).collect(), furigana: vec![None; lines.len()], lines_hash: lines_hash(lines) }
    }

    fn used_at(path: &Path, secs_ago: u64) {
        let f = std::fs::File::options().write(true).open(path).unwrap();
        f.set_modified(SystemTime::now() - Duration::from_secs(secs_ago)).unwrap();
    }

    #[test]
    fn a_write_lands_whole_and_leaves_no_spare() {
        let c = client("atomic");
        let lines = vec!["la".to_owned()];
        let file = c.dir.join("song.json");
        c.store(&file, &extras(&lines), SystemTime::now());
        // A leftover of a write that never finished goes at the next sweep, once it's old.
        let spare = c.dir.join("old.json.123.4.tmp");
        std::fs::write(&spare, b"half").unwrap();
        used_at(&spare, 10 * 60);
        sweep(&c.dir, SystemTime::now(), CAP);
        let names: Vec<String> = std::fs::read_dir(&c.dir).unwrap().flatten().map(|e| e.file_name().to_string_lossy().into_owned()).collect();
        assert_eq!(names, ["song.json"]);
        assert_eq!(c.load(&file, lines_hash(&lines), 1, SystemTime::now()).unwrap().trans[0].as_deref(), Some("la!"));
        let _ = std::fs::remove_dir_all(&c.dir);
    }

    #[test]
    fn entries_unused_for_the_ttl_go() {
        let c = client("ttl");
        let lines = vec!["la".to_owned()];
        let (old, fresh) = (c.dir.join("old.json"), c.dir.join("fresh.json"));
        c.store(&old, &extras(&lines), SystemTime::now());
        c.store(&fresh, &extras(&lines), SystemTime::now());
        used_at(&old, TTL + 60);
        used_at(&fresh, TTL - 60);
        sweep(&c.dir, SystemTime::now(), CAP);
        assert!(!old.exists() && fresh.exists());
        // Met on a read before a sweep, an expired one is a miss and is deleted.
        used_at(&fresh, TTL + 60);
        assert!(c.load(&fresh, lines_hash(&lines), 1, SystemTime::now()).is_none());
        assert!(!fresh.exists());
        let _ = std::fs::remove_dir_all(&c.dir);
    }

    #[test]
    fn a_read_keeps_an_entry_from_being_evicted() {
        let c = client("lru");
        let lines = vec!["la".repeat(500)];
        let files: Vec<PathBuf> = ["a", "b", "c"].iter().map(|n| c.dir.join(format!("{n}.json"))).collect();
        for (i, f) in files.iter().enumerate() {
            c.store(f, &extras(&lines), SystemTime::now());
            // Used an hour apart: a first, c last.
            used_at(f, 3600 * (3 - i as u64));
        }
        // Reading a makes it the most recently used.
        assert!(c.load(&files[0], lines_hash(&lines), 1, SystemTime::now()).is_some());
        let one = std::fs::metadata(&files[0]).unwrap().len();
        // Room for two: b, now the least recently used, goes.
        sweep(&c.dir, SystemTime::now(), 2 * one);
        assert!(files[0].exists() && !files[1].exists() && files[2].exists());
        // Room for one: then c.
        sweep(&c.dir, SystemTime::now(), one);
        assert!(files[0].exists() && !files[2].exists());
        let _ = std::fs::remove_dir_all(&c.dir);
    }

    #[test]
    fn writes_trim_the_folder_every_so_often() {
        let c = client("every");
        let lines = vec!["la".to_owned()];
        let stale = c.dir.join("stale.json");
        c.store(&stale, &extras(&lines), SystemTime::now());
        used_at(&stale, TTL + 60);
        for i in 1..SWEEP_EVERY - 1 {
            c.store(&c.dir.join(format!("{i}.json")), &extras(&lines), SystemTime::now());
        }
        assert!(stale.exists());
        c.store(&c.dir.join("last.json"), &extras(&lines), SystemTime::now());
        assert!(!stale.exists());
        let _ = std::fs::remove_dir_all(&c.dir);
    }

    fn segs(line: &str, roman: &str) -> Vec<(String, String)> {
        align_furigana(line, roman).unwrap_or_default()
    }

    #[test]
    fn a_reading_lines_up_with_the_kanji_it_belongs_to() {
        assert_eq!(
            segs("夜に駆ける", "Yoru ni kakeru"),
            [("夜".to_string(), "よる".to_string()), ("に".to_string(), "".to_string()), ("駆".to_string(), "か".to_string()), ("ける".to_string(), "".to_string())]
        );
        // 明日行 is one run of kanji, so it carries the run's whole reading.
        assert_eq!(
            segs("今日は明日行く", "kyō wa ashita iku"),
            [("今日".to_string(), "きょう".to_string()), ("は".to_string(), "".to_string()), ("明日行".to_string(), "あしたい".to_string()), ("く".to_string(), "".to_string())]
        );
        assert_eq!(
            segs("東京は日本の首都です", "Tōkyō wa Nihon no shuto desu"),
            [("東京".to_string(), "とうきょう".to_string()), ("は".to_string(), "".to_string()), ("日本".to_string(), "にほん".to_string()), ("の".to_string(), "".to_string()), ("首都".to_string(), "しゅと".to_string()), ("です".to_string(), "".to_string())]
        );
        // The doubled consonant of がっこう is a っ in the reading.
        assert_eq!(
            segs("学校は近いです", "gakkou wa chikai desu"),
            [("学校".to_string(), "がっこう".to_string()), ("は".to_string(), "".to_string()), ("近".to_string(), "ちか".to_string()), ("いです".to_string(), "".to_string())]
        );
    }

    #[test]
    fn a_reading_that_will_not_line_up_gets_no_furigana() {
        assert!(align_furigana("夜に駆ける", "completely different words here").is_none());
        assert!(align_furigana("ありがとう", "arigatou").is_none());
        assert!(align_furigana("夜に駆ける", "").is_none());
    }

    #[test]
    fn a_cache_entry_only_matches_the_lines_it_was_made_from() {
        let a = vec!["one".to_owned(), "two".to_owned()];
        let b = vec!["một".to_owned(), "hai".to_owned()];
        assert_eq!(lines_hash(&a), lines_hash(&a.clone()));
        // Same line count, different lyrics (another source for the same song): not the same.
        assert_ne!(lines_hash(&a), lines_hash(&b));
        // Same lyrics with one line moved: not the same either.
        let swapped = vec!["two".to_owned(), "one".to_owned()];
        assert_ne!(lines_hash(&a), lines_hash(&swapped));
    }
}
