# Changelog

All notable changes to LiMusic for Android are documented here. This is the Android port's
changelog; the upstream desktop project keeps its own.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
uses Android-port version numbers of the form `1.3.0-android`.

## [Unreleased]

Nothing yet.

## [1.3.0-android] - 2026-10-22

First public Android release. Unofficial port of LiMusic by SimoHypers, licensed GPL-3.0.

**Release APK**

| File | Size | SHA-256 |
|---|---|---|
| `limusic-1.3.0-arm64-v8a.apk` | 56587485 bytes | `2DB8477337A4BB0748D898F0F5430259534A7AC1C7D3F4042F55CF561D3C7FC5` |

Package `com.limusic.desktop`, arm64-v8a, Android 8.0+ (minSdk 26).

### Added

- libmpv playback with gapless queues and loudness normalization.
- Background playback with a media notification, lock-screen artwork, and headset/Bluetooth
  controls through a Kotlin foreground service and MediaSession.
- Notification ducking that lowers the music for three seconds instead of pausing it; phone calls
  still pause playback.
- Hardware volume control, with an optional warning-marked 100–500% software boost.
- Home, search with suggestions, albums, artists, playlists, history, library, and stats.
- Google WebView sign-in, with a pasted-cookie fallback when Google blocks the embedded flow.
- A single-scrolling mobile Library with section and playlist hiding, and sorting by YouTube order
  or Name A–Z.
- Offline downloads for songs, playlists, and albums, with an Offline page and saved-file-first
  resolution that keeps playback working without a connection.
- Synced and word-by-word lyrics with translations, a cinematic view, and tap-to-seek that does not
  flash the previous line back.
- A YouTube-Music-style phone player with Up next / Lyrics / Comments, a persistent sheet, themes,
  and adaptive artwork colour.
- Responsive layouts for phones, cover screens, foldables, and tablets.
- Listen Together rooms, Last.fm and ListenBrainz scrobbling, and queue continuation with restore
  across restarts.

### Known limitations

- No BotGuard/PoToken on Android, so the resolver falls back to the direct `VISIONOS` client. A
  small number of tracks, including some uploads, may not stream.
- Local music folders are hidden: Android's file picker returns `content://` URIs that the desktop
  folder scanner cannot read.
- Music videos may be unavailable for the same stream-stack reason.
- No Discord Rich Presence and no desktop auto-updater; install a new APK to update.
- arm64-v8a only.
- YouTube-side changes can break playback at any time.

Unofficial port of [LiMusic](https://github.com/SimoHypers/limusic) by SimoHypers, distributed under
GPL-3.0. Not affiliated with YouTube or Google.
