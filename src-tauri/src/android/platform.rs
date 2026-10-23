//! JNI bridge to the Kotlin media session, foreground service and notification.
//!
//! Kotlin owns the notification, the MediaSession (lock screen / headset / Bluetooth controls) and
//! the foreground-service lifecycle. Rust owns playback and tells Kotlin what is playing. Commands
//! travel the other way through the exported `nativeCommand` symbol below.
//!
//! Every function here is safe to call before/without the service: JNI lookup failures are logged
//! at debug level and playback continues. The app must not lose audio because a notification could
//! not be drawn.
use std::ffi::c_void;
use std::sync::OnceLock;

use jni::objects::{JClass, JObject, JString, JValue};
use jni::{JNIEnv, JavaVM};

/// The JVM pointer Android hands us in `JNI_OnLoad`, cached as an integer so the `OnceLock` stays
/// `Send + Sync`. The runtime owns the VM for the process lifetime.
static VM: OnceLock<usize> = OnceLock::new();

/// A global reference to `com.limusic.desktop.MediaBridge`, resolved in `JNI_OnLoad`.
///
/// This cannot be `find_class` on demand: Rust threads are native-attached, and `FindClass` from a
/// native thread resolves through the boot class loader, which does not know the app's dex. During
/// `JNI_OnLoad` the lookup runs on a Java frame's class loader, which does.
static BRIDGE: OnceLock<usize> = OnceLock::new();

/// FFmpeg's Android JNI bridge is what libmpv's `ao/audiotrack` asks for a JavaVM. Without it mpv
/// prints "No Java virtual machine has been registered" and the audio clock never starts, even
/// though the UI and queue advance. Resolve it dynamically: libavcodec is a dependency of libmpv,
/// not something this crate links against directly.
pub fn register_ffmpeg_jvm() {
    use std::ffi::CString;
    let Some(&vm) = VM.get() else { return };
    let Ok(name) = CString::new("av_jni_set_java_vm") else { return };
    let mut sym = unsafe { libc::dlsym(libc::RTLD_DEFAULT, name.as_ptr()) };
    if sym.is_null() {
        let Ok(lib) = CString::new("libavcodec.so") else { return };
        let handle = unsafe { libc::dlopen(lib.as_ptr(), libc::RTLD_NOW) };
        if !handle.is_null() {
            sym = unsafe { libc::dlsym(handle, name.as_ptr()) };
        }
    }
    if sym.is_null() {
        tracing::warn!("av_jni_set_java_vm not found; Android audio may not start");
        return;
    }
    let set: unsafe extern "C" fn(*mut c_void, *mut c_void) -> libc::c_int =
        unsafe { std::mem::transmute(sym) };
    unsafe {
        set(vm as *mut c_void, std::ptr::null_mut());
    }
    tracing::info!("registered the JavaVM with libavcodec for mpv audiotrack");
}

#[no_mangle]
pub extern "system" fn JNI_OnLoad(
    vm: *mut jni::sys::JavaVM,
    _reserved: *mut c_void,
) -> jni::sys::jint {
    let _ = VM.set(vm as usize);
    register_ffmpeg_jvm();
    if let Ok(jvm) = unsafe { JavaVM::from_raw(vm) } {
        if let Ok(mut env) = jvm.get_env() {
            if let Ok(class) = env.find_class("com/limusic/desktop/MediaBridge") {
                if let Ok(global) = env.new_global_ref(class) {
                    let _ = BRIDGE.set(global.as_obj().as_raw() as usize);
                    // Deliberately leaked: this pair is the process's handle to the bridge class.
                    std::mem::forget(global);
                }
            }
        }
    }
    0x0001_0006 // JNI_VERSION_1_6
}

fn bridge_class<'a>() -> Option<JClass<'a>> {
    BRIDGE.get().map(|&raw| JClass::from(unsafe { JObject::from_raw(raw as jni::sys::jobject) }))
}

/// Called from `MainActivity.onCreate` once the activity exists. Unlike `JNI_OnLoad` this runs on
/// a Java frame, so the app's class loader can resolve `MediaBridge` even on devices where the load
/// happened through a different path.
#[no_mangle]
pub extern "system" fn Java_com_limusic_desktop_MediaBridgeNative_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
) {
    if let Ok(vm) = env.get_java_vm() {
        let _ = VM.set(vm.get_java_vm_pointer() as usize);
    }
    register_ffmpeg_jvm();
    if BRIDGE.get().is_some() {
        return;
    }
    if let Ok(class) = env.find_class("com/limusic/desktop/MediaBridge") {
        if let Ok(global) = env.new_global_ref(class) {
            let _ = BRIDGE.set(global.as_obj().as_raw() as usize);
            std::mem::forget(global);
        }
    }
}

fn with_env<F: FnOnce(&mut JNIEnv)>(f: F) {
    let Some(&vm) = VM.get() else { return };
    let Ok(vm) = (unsafe { JavaVM::from_raw(vm as *mut jni::sys::JavaVM) }) else { return };
    let Ok(mut env) = vm.attach_current_thread() else { return };
    f(&mut env);
}

fn call(method: &str, sig: &str, args: &[JValue]) {
    with_env(|env| {
        let Some(class) = bridge_class() else {
            tracing::debug!("MediaBridge class not cached");
            return;
        };
        if let Err(e) = env.call_static_method(class, method, sig, args) {
            tracing::debug!(method, error = %e, "MediaBridge call failed");
            let _ = env.exception_clear();
        }
    });
}

pub fn media_start() {
    call("start", "()V", &[]);
}

pub fn media_metadata(title: &str, artist: &str, album: Option<&str>, cover: Option<&str>) {
    with_env(|env| {
        let Some(class) = bridge_class() else { return };
        let (Ok(t), Ok(a), Ok(al), Ok(c)) = (
            env.new_string(title),
            env.new_string(artist),
            env.new_string(album.unwrap_or("")),
            env.new_string(cover.unwrap_or("")),
        ) else {
            return;
        };
        let _ = env.call_static_method(
            class,
            "metadata",
            "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
            &[JValue::Object(&t), JValue::Object(&a), JValue::Object(&al), JValue::Object(&c)],
        );
        let _ = env.exception_clear();
    });
}

pub fn media_album(album: &str) {
    with_env(|env| {
        let Some(class) = bridge_class() else { return };
        let Ok(a) = env.new_string(album) else { return };
        let _ =
            env.call_static_method(class, "album", "(Ljava/lang/String;)V", &[JValue::Object(&a)]);
        let _ = env.exception_clear();
    });
}

pub fn media_duration(secs: f64) {
    call("duration", "(D)V", &[JValue::Double(secs)]);
}

pub fn media_playback(playing: bool, pos: f64) {
    call("playback", "(ZD)V", &[JValue::Bool(playing as u8), JValue::Double(pos)]);
}

pub fn media_volume(volume: i64) {
    call("volume", "(I)V", &[JValue::Int(volume as i32)]);
}

/// Open the Google sign-in WebView (LoginActivity).
pub fn open_login() {
    call("openLogin", "()V", &[]);
}

/// Back at the root of the SPA: leave the activity, keep the playback service alive.
pub fn background() {
    call("background", "()V", &[]);
}

/// Hand a URL to the system browser (Last.fm authorisation, external links).
pub fn open_url(url: &str) -> Result<(), String> {
    let mut out = Err("android bridge unavailable".to_string());
    with_env(|env| {
        let Some(class) = bridge_class() else { return };
        let Ok(u) = env.new_string(url) else { return };
        out = env
            .call_static_method(class, "openUrl", "(Ljava/lang/String;)V", &[JValue::Object(&u)])
            .map(|_| ())
            .map_err(|e| e.to_string());
        let _ = env.exception_clear();
    });
    out
}

/// A media button / notification action from Kotlin. The exported name is the JVM mangling of
/// `MediaBridge.nativeCommand(String)`.
#[no_mangle]
pub extern "system" fn Java_com_limusic_desktop_MediaBridgeNative_nativeCommand(
    mut env: JNIEnv,
    _class: JClass,
    command: JString,
) {
    let Ok(command) = env.get_string(&command) else { return };
    let command: String = command.into();
    let (name, arg) = match command.split_once(':') {
        Some((n, v)) => (n.to_owned(), v.parse::<f64>().unwrap_or(0.0)),
        None => (command, 0.0),
    };
    tracing::debug!(command = %name, arg, "media command from Android");
    dispatch(&name, arg);
}

/// Back pressed. The SPA owns the decision: close a sheet, go back a route, or background.
#[no_mangle]
pub extern "system" fn Java_com_limusic_desktop_MediaBridgeNative_nativeBack(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Some(app) = APP.get() {
        use tauri::Emitter;
        let _ = app.emit("android-back", ());
    }
}

/// A cookie header captured by `LoginActivity`. Same validation and persistence as the desktop
/// login webview and the manual paste path.
#[no_mangle]
pub extern "system" fn Java_com_limusic_desktop_MediaBridgeNative_nativeLoginCookie(
    mut env: JNIEnv,
    _class: JClass,
    cookie: JString,
) {
    let Ok(cookie) = env.get_string(&cookie) else { return };
    let cookie: String = cookie.into();
    let cookie = cookie
        .trim()
        .strip_prefix("Cookie:")
        .unwrap_or(cookie.trim())
        .replace(['\r', '\n'], " ");
    let Some(app) = APP.get().cloned() else { return };
    tauri::async_runtime::spawn(async move {
        use tauri::{Emitter, Manager};
        let Some(state) = app.try_state::<std::sync::Arc<crate::state::AppState>>() else {
            return;
        };
        let state = state.inner().clone();
        match state.sign_in(cookie, None).await {
            Ok(_) => {
                let _ = app.emit("login-done", ());
            }
            Err(e) => {
                let _ = app.emit("login-error", e);
            }
        }
    });
}

/// Report a sign-in startup failure to the SPA.
#[no_mangle]
pub extern "system" fn Java_com_limusic_desktop_MediaBridgeNative_nativeLoginError(
    mut env: JNIEnv,
    _class: JClass,
    message: JString,
) {
    let Ok(message) = env.get_string(&message) else { return };
    let message: String = message.into();
    if let Some(app) = APP.get() {
        use tauri::Emitter;
        let _ = app.emit("login-error", message);
    }
}

/// Set by `run()` once the Tauri app exists. Keeps the JNI side free of Tauri types.
static APP: OnceLock<tauri::AppHandle> = OnceLock::new();

pub fn install(app: tauri::AppHandle) {
    let _ = APP.set(app);
}

pub fn dispatch(command: &str, arg: f64) {
    if let Some(app) = APP.get() {
        crate::media::handle_command(app, command, arg);
    }
}
