//! Discord Rich Presence is desktop-only (it needs the local Discord IPC socket). The settings
//! surface still exists, so the handle type stays here as a sink.
use serde::{Deserialize, Serialize};

use innertube::SongItem;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RpcConfig {
    #[serde(default)]
    pub show_album: bool,
    #[serde(default)]
    pub show_progress: bool,
}

impl Default for RpcConfig {
    fn default() -> Self {
        Self { show_album: true, show_progress: true }
    }
}

impl RpcConfig {
    pub fn parse(json: Option<&str>) -> Self {
        json.and_then(|s| serde_json::from_str(s).ok()).unwrap_or_default()
    }
}

pub struct DiscordHandle;

impl DiscordHandle {
    pub fn set_track(&self, _item: &SongItem) {}
    pub fn set_album(&self, _video_id: &str, _album: &str) {}
    pub fn set_duration(&self, _secs: f64) {}
    pub fn set_position(&self, _pos: f64) {}
    pub fn set_playing(&self, _playing: bool) {}
    pub fn set_enabled(&self, _on: bool) {}
    pub fn set_config(&self, _cfg: RpcConfig) {}
}

pub fn spawn(_enabled: bool, _cfg: RpcConfig) -> Option<DiscordHandle> {
    None
}
