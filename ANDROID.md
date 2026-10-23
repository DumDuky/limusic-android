# Limusic for Android

This is the phone port of [Limusic](../README.md) 1.3.0 — the same Rust core, the same Svelte UI and
the same libmpv playback engine, packaged as a Tauri 2 Android app instead of a desktop window.

**APK:** `limusic-1.3.0-arm64-v8a.apk` (release-signed, arm64-v8a, Android 8.0+)

## Install

1. Copy the APK to the phone (USB, Drive, any file transfer), or:
   ```
   adb install -r limusic-1.3.0-arm64-v8a.apk
   ```
2. If installing from the phone's file manager, allow "Install unknown apps" for that app when
   prompted. Play Protect and Samsung's Auto Blocker may warn about a self-signed APK; choose
   **Install anyway** (or turn Auto Blocker off for this one install).
3. The package is `com.limusic.desktop`. It installs next to the desktop app; nothing is shared
   between them.

The release build is signed with the local key at
`src-tauri/gen/android/limusic-release.keystore`. Its credentials are read from
`src-tauri/gen/android/keystore.properties` (or `LIMUSIC_STORE_PASSWORD`,
`LIMUSIC_KEY_ALIAS`, `LIMUSIC_KEY_PASSWORD`). Both the key and the properties file are gitignored:
keep them locally so updates install over this build, and never publish them.

## Signing in

The phone app opens a dedicated Google sign-in WebView (`LoginActivity`) with a desktop user agent
and a small fingerprint shim, so the normal account flow can complete. If Google still refuses it,
the account sheet has a **pasted cookie** fallback:

1. On a computer, open <https://music.youtube.com> and sign in.
2. Open DevTools → Network, click any request to `music.youtube.com`, and copy the whole
   **Cookie** request header (it starts with `VISITOR_INFO1_LIVE=` and contains `SAPISID`).
3. In Limusic, tap **Account** in the bottom bar → paste into the box → **Connect**.

The cookie is sent through the same `AppState::sign_in` the desktop login webview uses: YouTube
validates it before anything is stored. It lives in the app's SQLite database and is used for your
library, playlists, likes and uploads. Signing out deletes it.

## What works

- Home, search (with suggestions), albums, artists, playlists, history, library, stats
- Playback through libmpv: gapless queue, loudness normalization, speed, seek, volume
- Phone player: cover, seek, shuffle, repeat, like, queue/lyrics/comments tabs, and the
  YouTube-Music-style sheet that stays mounted while minimised (lyrics keep their scroll)
- Hardware volume by default, with an optional 100–500% software boost behind a warning
- Queue with radio/automix continuation and restore across restarts
- Synced lyrics, word-by-word where the source has timings, plus translations; tapping a line seeks
  without a stale tick flashing the old line back
- Offline downloads for songs, playlists and albums; the **Offline** page is the saved playlist, and
  saved files resolve ahead of the network automatically
- Listen Together rooms over `wss://`
- Last.fm and ListenBrainz scrobbling
- Background playback with a media notification, lock-screen artwork and headset/Bluetooth controls
- Notification sounds duck the music for three seconds instead of pausing it; phone calls still pause
- Responsive layouts for phones, folded/cover screens, unfolded foldables and tablets
- Themes, accent colours, fonts, adaptive artwork colour

## Android-specific differences

These come from the platform, not from removed features:

| Desktop | Android |
|---|---|
| Google sign-in webview | Pasted cookie (Google blocks embedded OAuth) |
| BotGuard / PoToken in a V8 isolate | No supported V8 build for this stack; the resolver skips the token-gated web clients and streams through the direct `VISIONOS` client, exactly as the desktop app does when PoToken is unavailable |
| System tray, mini player, close-to-tray | Notification + media session; Back backgrounds the app instead of quitting |
| Global media hotkeys | MediaSession buttons (headset, Bluetooth, lock screen) |
| Discord Rich Presence | Not available (desktop IPC socket) |
| Auto-updater | Not available; install a new APK |
| Local music folders | Hidden: Android's file picker returns `content://` URIs, which the desktop folder scanner cannot read |
| Music videos | Attempted through the WebView `<video>` path; may be unavailable for the same reason as streams (no cipher/PoToken web stack) |
| Window chrome (titlebar, resize, theater fullscreen) | Replaced by a bottom nav, compact player bar and a phone now-playing screen |

## Build

Requirements: Rust (GNU or MSVC host), JDK 17, Android SDK with platform 36 and NDK r27, Node 20+,
pnpm 10.

```powershell
# One command; sets the toolchain paths from this machine and drives Gradle.
.\scripts\build-android.ps1
```

The script builds the SPA, then `assembleArm64Release`. The Gradle build task in
`src-tauri/gen/android/buildSrc/.../BuildTask.kt` was changed from Tauri's generated version: it
runs cargo and **copies** `libapp_lib.so` into `jniLibs`. Upstream shells out to
`tauri android android-studio-script`, which symlinks the library, and Windows refuses that without
Developer Mode (`SeCreateSymbolicLinkPrivilege`). The copy is what the APK needs.

Manual equivalent:

```powershell
cd ui; pnpm install; pnpm build; cd ..
cargo build --package limusic-app --manifest-path src-tauri/Cargo.toml `
  --target aarch64-linux-android --features tauri/custom-protocol --lib --release
cd src-tauri/gen/android
.\gradlew.bat assembleArm64Release
```

Release signing reads `src-tauri/gen/android/keystore.properties` (gitignored):

```properties
storeFile=../limusic-release.keystore
storePassword=...
keyAlias=limusic
keyPassword=...
```

The same values can come from `LIMUSIC_STORE_PASSWORD`, `LIMUSIC_KEY_ALIAS` and
`LIMUSIC_KEY_PASSWORD`. Without them the release build produces an unsigned APK, so keep the local
key and properties file out of the public repository.

The app registers the JVM with libavcodec before the first mpv load
(`av_jni_set_java_vm` in `src-tauri/src/android/platform.rs`). Without that call mpv's Android
`audiotrack` output reports "No Java virtual machine has been registered" and the audio clock never
starts, which looks exactly like frozen time/lyrics in the UI.

The native playback library comes from mpv-android's arm64-v8a build (`libmpv.so` plus the FFmpeg
shared objects). They live in `src-tauri/gen/android/app/src/main/jniLibs/arm64-v8a/`; they are not
rebuilt here. `.cargo/config.toml` points the linker at that directory for
`aarch64-linux-android`. `scripts/verify-apk.ps1` checks the signature, ABI, the DT_NEEDED closure
and the JNI exports without a device.

The Android-only Rust stubs are under `src-tauri/src/android/`; `lib.rs` selects them with
`cfg_attr(target_os = "android", path = ...)`. The Kotlin media bridge is
`src-tauri/gen/android/app/src/main/java/com/limusic/desktop/`:

- `MediaBridge.kt` — JNI seam + application context
- `MediaBridgeNative.java` — the two native entry points (init + transport command)
- `PlaybackService.kt` — MediaSession, foreground service, notification, audio focus, wake lock
- `MainActivity.kt` — edge-to-edge, notification permission, Back backgrounds the app

## Uninstall and data

Uninstalling removes the app's database, cached audio and settings with it. There is no cloud
account beyond YouTube; playlists created locally live only in that database.

## If something misbehaves on a Samsung

- **Playback stops with the screen off**: open Settings → Apps → Limusic → Battery and set it to
  **Unrestricted**, and make sure "Put unused apps to sleep" is off for Limusic. One UI is more
  aggressive than stock Android even with a media foreground service.
- **No media notification**: allow notifications for Limusic (Settings → Apps → Limusic →
  Notifications). Media-session notifications are normally exempt from the Android 13 permission,
  but One UI can still hide the channel.
- **Sign-in says the cookie is invalid**: copy the whole `Cookie` header, not just `SAPISID`. The
  cookie must come from a signed-in `music.youtube.com` tab; `youtube.com` alone can lack the
  Music-scoped cookies.
- **A track says it could not be streamed**: the Android build has no BotGuard/PoToken runtime, so
  it uses the direct `VISIONOS` client. A small number of tracks (and your own uploads) may still
  require the web client; those fail the same way the desktop app does when PoToken is unavailable.
- **Blank screen after an update**: clear the app's storage or reinstall. The database schema is
  the desktop app's; a downgrade across a schema change is not supported.
