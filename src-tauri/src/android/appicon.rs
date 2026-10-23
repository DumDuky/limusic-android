//! Custom app icons are a desktop window/tray feature. Android bakes its launcher icon into the
//! APK; there is nothing to repaint at runtime.
use std::path::PathBuf;
use tauri::AppHandle;

pub fn path(_: &AppHandle) -> Option<PathBuf> {
    None
}

pub fn custom_path(_: &AppHandle) -> Option<PathBuf> {
    None
}

pub fn current(_: &AppHandle) -> Option<tauri::image::Image<'static>> {
    None
}

pub fn scaled(img: &tauri::image::Image<'_>, _w: u32, _h: u32) -> tauri::image::Image<'static> {
    tauri::image::Image::new_owned(img.rgba().to_vec(), img.width(), img.height())
}

pub fn apply(_: &AppHandle) {}

pub fn premultiplied_bgra(rgba: &[u8]) -> Vec<u32> {
    rgba.chunks_exact(4)
        .map(|p| {
            let a = p[3] as u32;
            let r = (p[0] as u32 * a / 255) << 16;
            let g = (p[1] as u32 * a / 255) << 8;
            let b = p[2] as u32 * a / 255;
            a << 24 | r | g | b
        })
        .collect()
}
