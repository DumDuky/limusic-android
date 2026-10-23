//! Native music-video output (a GL child surface under the webview) is a desktop path. Android
//! uses the SPA's own `<video>` element, fed by `videoproxy`, which is the same path Windows uses
//! when `prefs.nativeVideo` is off.
use std::sync::Arc;

use tauri::AppHandle;

use crate::state::AppState;

pub fn available() -> bool {
    false
}

pub fn install(_win: &tauri::WebviewWindow, _state: Arc<AppState>) {}

pub async fn set_rect(
    _app: &AppHandle,
    _state: Arc<AppState>,
    _rect: Option<(f64, f64, f64, f64)>,
    _dpr: f64,
) -> bool {
    false
}

pub async fn next_frame(_after: u32) -> Option<Arc<[u8]>> {
    None
}
