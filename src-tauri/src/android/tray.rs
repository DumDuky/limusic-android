//! Android has no system tray. The desktop tray/close-to-tray paths all consult `available()` and
//! become no-ops here; the app's lifecycle is the Android activity, not a tray icon.
use tauri::AppHandle;

pub fn available() -> bool {
    false
}

pub fn set_available(_: bool) {}

pub fn show_main(_: &AppHandle) {}

pub fn set_main_visible(_: &AppHandle, _: bool) {}

pub fn init(_: &AppHandle) -> tauri::Result<()> {
    Ok(())
}

pub fn set_playing(_: &AppHandle, _: bool) {}

pub fn set_icon(_: &AppHandle, _: &tauri::image::Image<'_>) {}
