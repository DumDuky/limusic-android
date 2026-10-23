//! Offline downloads: save playlists, albums and songs as local audio files, and resolve those
//! files ahead of YouTube when the app plays them later. Kept deliberately small: the downloader
//! reuses the same resolver/audio proxy the player uses, and the library is the `offline_tracks`
//! table (see `db.rs`).
use std::collections::HashSet;
use std::path::Path;
use std::sync::{Mutex, OnceLock};

use innertube::SongItem;
use serde::Deserialize;
use tauri::{Emitter, Manager, State};

use crate::db::{OfflineCollection, OfflineTrack};
use crate::state::AppState;

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SaveCollection {
    pub id: String,
    pub kind: String,
    pub title: String,
    pub thumbnail: Option<String>,
}

fn now_secs() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0)
}

fn duration_secs(value: &Option<String>) -> i64 {
    let Some(s) = value.as_deref() else { return 0 };
    s.split(':')
        .filter_map(|p| p.parse::<i64>().ok())
        .fold(0, |acc, p| acc * 60 + p)
}

fn downloading() -> &'static Mutex<HashSet<String>> {
    static SET: OnceLock<Mutex<HashSet<String>>> = OnceLock::new();
    SET.get_or_init(|| Mutex::new(HashSet::new()))
}

fn claim(id: &str) -> bool {
    let mut set = downloading().lock().unwrap();
    set.insert(id.to_owned())
}

fn release(id: &str) {
    downloading().lock().unwrap().remove(id);
}

/// Download one track, or return the existing file path. `Ok(None)` means another request already
/// owns this id.
async fn fetch_one(state: &AppState, item: &SongItem) -> Result<Option<String>, String> {
    if let Some(path) = state.db.offline_path(&item.video_id) {
        if Path::new(&path).is_file() {
            return Ok(Some(path));
        }
    }
    if !claim(&item.video_id) {
        return Ok(None);
    }
    let result = async {
        let data = state
            .resolve(&item.video_id, false, duration_secs(&item.duration))
            .await
            .map_err(|e| format!("{e:?}"))?;
        let ext = if (249..=251).contains(&data.itag) { "webm" } else { "m4a" };
        let dir = state
            .app
            .path()
            .app_data_dir()
            .map_err(|e| e.to_string())?
            .join("offline");
        std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
        let path = dir.join(format!("{}.{}", item.video_id, ext));
        let tmp = dir.join(format!("{}.{}.part", item.video_id, ext));
        let proxied = crate::audioproxy::register(&data.stream_url, &data.headers);
        let url = proxied.as_deref().unwrap_or(&data.stream_url);
        let mut req = crate::http::client().get(url);
        if proxied.is_none() {
            for (k, v) in &data.headers {
                req = req.header(k, v);
            }
        }
        let resp = req.send().await.map_err(|e| e.to_string())?;
        if !resp.status().is_success() {
            return Err(format!("download failed: HTTP {}", resp.status()));
        }
        let bytes = resp.bytes().await.map_err(|e| e.to_string())?;
        if bytes.is_empty() {
            return Err("download returned no audio".into());
        }
        std::fs::write(&tmp, &bytes).map_err(|e| e.to_string())?;
        std::fs::rename(&tmp, &path).map_err(|e| e.to_string())?;
        let path_text = path.to_string_lossy().to_string();
        state
            .db
            .offline_put(&OfflineTrack {
                video_id: item.video_id.clone(),
                title: item.title.clone(),
                artists: item.artists.clone(),
                album: item.album.clone(),
                duration: item.duration.clone(),
                thumbnail: item.thumbnail.clone(),
                file_path: path_text.clone(),
                added_at: now_secs(),
            })
            .map_err(|e| e.to_string())?;
        Ok::<String, String>(path_text)
    }
    .await;
    release(&item.video_id);
    result.map(Some)
}

/// Save a set of songs (a song, album or playlist) for offline playback. Returns how many tracks
/// are now available. Individual failures do not abort a whole playlist; the error is reported only
/// when nothing at all could be saved.
#[tauri::command]
pub async fn offline_save(
    state: State<'_, std::sync::Arc<AppState>>,
    items: Vec<SongItem>,
    collection: Option<SaveCollection>,
) -> Result<usize, String> {
    let state = state.inner().clone();
    if let Some(c) = &collection {
        state
            .db
            .offline_put_collection(&OfflineCollection {
                id: c.id.clone(),
                kind: c.kind.clone(),
                title: c.title.clone(),
                thumbnail: c.thumbnail.clone(),
                added_at: now_secs(),
                track_count: 0,
            })
            .map_err(|e| e.to_string())?;
    }
    let mut saved = 0usize;
    let mut first_error: Option<String> = None;
    for item in &items {
        match fetch_one(&state, item).await {
            Ok(Some(_)) => {
                saved += 1;
                if let Some(c) = &collection {
                    let _ = state.db.offline_link(&c.id, &item.video_id);
                }
                let _ = state.app.emit("offline-changed", &item.video_id);
            }
            Ok(None) => {}
            Err(e) => {
                tracing::warn!(video_id = %item.video_id, error = %e, "offline download failed");
                first_error.get_or_insert(e);
            }
        }
    }
    if saved == 0 {
        if let Some(e) = first_error {
            return Err(e);
        }
    }
    let _ = state.app.emit("offline-changed", ());
    Ok(saved)
}

#[tauri::command]
pub fn offline_list(state: State<'_, std::sync::Arc<AppState>>) -> Result<Vec<OfflineTrack>, String> {
    state.db.offline_tracks().map_err(|e| e.to_string())
}

#[tauri::command]
pub fn offline_collections(
    state: State<'_, std::sync::Arc<AppState>>,
) -> Result<Vec<OfflineCollection>, String> {
    state.db.offline_collections().map_err(|e| e.to_string())
}

#[tauri::command]
pub fn offline_collection_tracks(
    state: State<'_, std::sync::Arc<AppState>>,
    collection_id: String,
) -> Result<Vec<OfflineTrack>, String> {
    state
        .db
        .offline_collection_tracks(&collection_id)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub fn offline_remove_track(
    state: State<'_, std::sync::Arc<AppState>>,
    video_id: String,
) -> Result<(), String> {
    if let Ok(Some(path)) = state.db.offline_remove_track(&video_id) {
        let _ = std::fs::remove_file(path);
    }
    let _ = state.app.emit("offline-changed", ());
    Ok(())
}

#[tauri::command]
pub fn offline_remove_collection(
    state: State<'_, std::sync::Arc<AppState>>,
    collection_id: String,
) -> Result<(), String> {
    state
        .db
        .offline_remove_collection(&collection_id)
        .map_err(|e| e.to_string())?;
    let _ = state.app.emit("offline-changed", ());
    Ok(())
}
