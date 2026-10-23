//! The desktop mini player is a second window. Android's player view is the now-playing screen,
//! so every entry point is a no-op/error the UI never reaches on mobile.
use tauri::AppHandle;

pub const LABEL: &str = "mini";

pub fn open(_: &AppHandle) -> Result<(), String> {
    Err("the mini player is a desktop-only window".into())
}

pub fn set_compact(_: &AppHandle, _: bool) -> Result<(), String> {
    Ok(())
}

pub fn save_position(_: &AppHandle) {}

pub fn close(_: &AppHandle) {}

pub fn on_a_display(
    _: &tauri::WebviewWindow,
    _: tauri::PhysicalPosition<i32>,
    _: tauri::PhysicalSize<u32>,
) -> bool {
    true
}
