//! Ad blocking logic that does not depend on Tauri.
//!
//! Two separate data files drive this crate:
//! - `adblock/selectors.json` holds the page selectors and skip buttons that
//!   the injected JavaScript uses.
//! - `src-tauri/rules/adblock.txt` holds the network block rules that the Rust
//!   `adblock` engine uses.

use adblock::lists::{FilterSet, ParseOptions};
use adblock::request::Request;
use adblock::Engine;
use std::cell::RefCell;

pub const BLOCK_RULES: &str = include_str!("../../src-tauri/rules/adblock.txt");
const SELECTORS: &str = include_str!("../../adblock/selectors.json");
const INJECT_JS: &str = include_str!("../../adblock/inject.js");

// The `adblock` crate's Engine is not Send or Sync. WebView request checks
// run on WebView worker threads, so each thread keeps its own engine.
// Our rule list is small, so building one per thread is cheap.
thread_local! {
    static ENGINE: RefCell<Engine> = RefCell::new(build_engine());
}

fn build_engine() -> Engine {
    let mut filter_set = FilterSet::new(false);
    filter_set.add_filter_list(BLOCK_RULES.to_string(), ParseOptions::default());
    Engine::new_with_filter_set(filter_set)
}

/// True when a request URL matches a rule in `adblock.txt`.
pub fn should_block(url: &str, source_url: &str) -> bool {
    if !(url.starts_with("http://") || url.starts_with("https://")) {
        return false;
    }
    match Request::new(url, source_url, "other", "GET") {
        Ok(request) => ENGINE.with(|engine| {
            engine
                .borrow()
                .check_network_request(&request)
                .should_block()
        }),
        Err(_) => false,
    }
}

/// The script that Rust injects at document start into every page.
/// It puts the selectors JSON first, then the script that reads it.
pub fn init_script() -> String {
    format!(
        "window.__YT_ADBLOCK_RULES__ = {};\n{}\n",
        SELECTORS.trim(),
        INJECT_JS
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    const SOURCE: &str = "https://m.youtube.com/watch?v=abc123";

    #[test]
    fn blocks_ad_networks() {
        assert!(should_block("https://googleads.g.doubleclick.net/pagead/id", SOURCE));
        assert!(should_block("https://static.doubleclick.net/instream/ad_status.js", SOURCE));
        assert!(should_block("https://www.googlesyndication.com/pagead/js/adsbygoogle.js", SOURCE));
    }

    #[test]
    fn blocks_youtube_ad_endpoints() {
        assert!(should_block(
            "https://www.youtube.com/api/stats/ads?ver=2&ad_type=video",
            SOURCE
        ));
        assert!(should_block("https://www.youtube.com/pagead/adview?ai=xyz", SOURCE));
        assert!(should_block("https://www.youtube.com/ptracking?video_id=abc", SOURCE));
        assert!(should_block("https://m.youtube.com/get_midroll_info?ei=xyz", SOURCE));
    }

    #[test]
    fn blocks_ad_video_streams() {
        assert!(should_block(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?expire=1&adformat=15&ip=1",
            SOURCE
        ));
        assert!(should_block(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?expire=1&ctier=L&ip=1",
            SOURCE
        ));
    }

    #[test]
    fn keeps_normal_youtube_requests() {
        assert!(!should_block(SOURCE, SOURCE));
        assert!(!should_block("https://m.youtube.com/", SOURCE));
        assert!(!should_block("https://i.ytimg.com/vi/abc123/hqdefault.jpg", SOURCE));
        assert!(!should_block(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?expire=1&ip=1&itag=18",
            SOURCE
        ));
        assert!(!should_block("https://www.youtube.com/youtubei/v1/player", SOURCE));
    }

    #[test]
    fn injected_script_contains_rules_and_script() {
        let script = init_script();
        assert!(script.contains("window.__YT_ADBLOCK_RULES__"));
        assert!(script.contains("\"hideSelectors\""));
        assert!(script.contains("function skipVideoAd"));
    }
}
