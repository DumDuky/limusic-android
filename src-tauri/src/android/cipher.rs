//! Android cipher stub.
//!
//! The desktop deobfuscator runs YouTube's `player.js` in a hidden webview. On Android the play
//! path deliberately does not use it: `VISIONOS` (the first fallback client) hands out direct,
//! unciphered googlevideo URLs, and the app's WebView is the user's browser, not a sandbox we want
//! to spend a second WebView process on. Every method degrades exactly as the real one does when
//! its runtime is unavailable, so the orchestrator falls through to the direct clients.
use std::path::Path;
use std::sync::Arc;

use tauri::AppHandle;

/// Kept for the `PlayerConfigStore::new(&data_dir)` call site. No registry is polled: the stored
/// table is only consumed by the desktop cipher runtime.
pub struct PlayerConfigStore;

impl PlayerConfigStore {
    pub fn new(_app_data_dir: &Path) -> Self {
        Self
    }
}

pub struct CipherDeobfuscator;

impl CipherDeobfuscator {
    pub fn new(_app: AppHandle, _app_data_dir: &Path, _config: Arc<PlayerConfigStore>) -> Self {
        Self
    }

    pub async fn signature_timestamp(&self) -> Option<i32> {
        None
    }

    pub async fn deobfuscate_stream_url(&self, _cipher: &str, _video_id: &str) -> Option<String> {
        None
    }

    pub async fn transform_n_param_in_url(&self, url: &str) -> String {
        url.to_owned()
    }

    pub async fn on_stream_rejected(&self) -> bool {
        false
    }

    pub async fn prewarm(&self) {}

    pub async fn teardown_if_idle(&self, _idle: std::time::Duration) {}
}
