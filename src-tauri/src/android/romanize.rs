//! Android romanization: Latin and Chinese (pinyin) work through the portable crates. Japanese
//! kanji reading needs lindera's ~45 MB IPADIC dictionary, which is not built for Android; kana
//! and romaji still pass through `wana_kana`, so Japanese lyrics get partial romanization.
use any_ascii::any_ascii;
use pinyin::ToPinyin;
use wana_kana::ConvertJapanese;

use crate::lyrics::Lyrics;

pub fn fill(lyrics: &mut Lyrics) {
    for line in &mut lyrics.lines {
        if line.romanized.is_some() {
            continue;
        }
        let text = &line.text;
        if text.chars().any(|c| ('\u{3040}'..='\u{30ff}').contains(&c)) {
            line.romanized = Some(text.to_romaji());
        } else if text.chars().any(|c| ('\u{4e00}'..='\u{9fff}').contains(&c)) {
            let mut out = String::with_capacity(text.len());
            for c in text.chars() {
                match c.to_pinyin() {
                    Some(p) => out.push_str(&p.with_tone().to_owned()),
                    None => out.push(c),
                }
            }
            line.romanized = Some(out);
        } else if text.chars().any(|c| !c.is_ascii()) {
            line.romanized = Some(any_ascii(text));
        }
    }
}
