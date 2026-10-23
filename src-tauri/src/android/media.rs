//! Android media integration is the Kotlin MediaSession + foreground service in `gen/android`.
//! This module owns the Rust side of that bridge and keeps the same `MediaHandle` contract the
//! desktop MPRIS/SMTC implementation exposes, so `state.rs` needs no platform branches.
//!
//! The JNI calls are intentionally fire-and-forget: playback commands arrive from Android on the
//! main thread and are routed back into `AppState` by `android::platform::on_media_command`.
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::OnceLock;

use tauri::AppHandle;

use crate::state::AppState;

/// The user's volume before an audio-focus duck, so `unduck` restores exactly that level.
static DUCK_VOLUME: AtomicI64 = AtomicI64::new(-1);

pub struct MediaHandle;

impl MediaHandle {
    pub fn set_metadata(
        &self,
        title: &str,
        artist: &str,
        album: Option<&str>,
        cover: Option<&str>,
    ) {
        crate::android_platform::media_metadata(title, artist, album, cover);
    }

    pub fn set_album(&self, album: &str) {
        crate::android_platform::media_album(album);
    }

    pub fn set_duration(&self, secs: f64) {
        crate::android_platform::media_duration(secs);
    }

    pub fn set_playback(&self, playing: bool, pos: f64) {
        crate::android_platform::media_playback(playing, pos);
    }

    pub fn set_volume(&self, volume: i64) {
        crate::android_platform::media_volume(volume);
    }
}

pub fn spawn(_app: AppHandle) -> Option<MediaHandle> {
    crate::android_platform::media_start();
    Some(MediaHandle)
}

/// Request a cover big enough for the notification. Mirrors `ui/src/lib/thumb.ts`: only
/// googleusercontent-style URLs carry their size in the URL; i.ytimg path-variant thumbs and local
/// `file://` covers pass through unchanged.
pub(crate) fn cover_url(url: &str) -> String {
    static WH: OnceLock<regex::Regex> = OnceLock::new();
    static S: OnceLock<regex::Regex> = OnceLock::new();
    let wh = WH.get_or_init(|| regex::Regex::new(r"=w\d+-h\d+").expect("static regex"));
    let s = S.get_or_init(|| regex::Regex::new(r"=s\d+").expect("static regex"));
    if wh.is_match(url) {
        wh.replace(url, "=w512-h512").into_owned()
    } else if s.is_match(url) {
        s.replace(url, "=s512").into_owned()
    } else {
        url.to_owned()
    }
}

/// Called from the JNI callback when the notification or a headset button is pressed. Runs the
/// same `AppState` paths the UI commands use.
pub(crate) fn handle_command(app: &AppHandle, command: &str, arg: f64) {
    use tauri::Manager;
    let app = app.clone();
    let command = command.to_owned();
    tauri::async_runtime::spawn(async move {
        let Some(state) = app.try_state::<std::sync::Arc<AppState>>() else { return };
        let state = state.inner().clone();
        match command.as_str() {
            "play" => state.resume().await,
            "pause" => {
                let _ = state.player.pause();
            }
            "toggle" => state.toggle_pause().await,
            "next" => state.next_in_queue().await,
            "previous" => state.prev_in_queue().await,
            "seek" => {
                let _ = state.user_seek(arg).await;
            }
            "seek_relative" => {
                let pos = (state.current_position() + arg).max(0.0);
                let _ = state.user_seek(pos).await;
            }
            "stop" => {
                let _ = state.player.pause();
            }
            // A notification/other app takes audio focus "can duck": drop the mpv level instead of
            // pausing, and restore it on `unduck`. The UI volume is untouched (no `volume` event),
            // so the user's slider and the 500% override survive the dip.
            "duck" => {
                let current = state.player.volume();
                if current > 0 && DUCK_VOLUME.load(Ordering::Relaxed) < 0 {
                    DUCK_VOLUME.store(current, Ordering::Relaxed);
                    let ducked = (current / 5).max(0);
                    let _ = state.player.set_volume(ducked);
                }
            }
            "unduck" => {
                let saved = DUCK_VOLUME.swap(-1, Ordering::Relaxed);
                if saved >= 0 {
                    let _ = state.player.set_volume(saved);
                }
            }
            other => tracing::debug!(command = other, "unknown media command"),
        }
    });
}
