//! Android does not use desktop toast notifications: the media notification (Kotlin MediaSession)
//! is the track-change surface, and it is always present while playing.
use tauri::AppHandle;

pub fn track_changed(_: &AppHandle, _title: &str, _artists: &str, _even_focused: bool) {}
