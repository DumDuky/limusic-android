<div align="center">

<img src="ui/src/lib/assets/favicon.svg" alt="LiMusic logo" width="96" height="96">

# LiMusic for Android

**The full LiMusic experience, rebuilt for Android — YouTube Music playback through libmpv, no ads in the audio, no Electron.**

<p>
  <strong>Unofficial community port.</strong> LiMusic is by
  <a href="https://github.com/SimoHypers/limusic">SimoHypers and contributors</a>.
  This is a modified version of that project, distributed under GPL-3.0, and the complete
  corresponding source is this repository.<br>
  Not affiliated with, endorsed by, or supported by the original authors, YouTube or Google LLC.
</p>

<p>
  <a href="https://github.com/DumDuky/limusic-android/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/DumDuky/limusic-android?style=flat-square&label=release&color=3DDC84"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
  <img alt="Tauri 2" src="https://img.shields.io/badge/Tauri-2-24C8D8?style=flat-square&logo=tauri&logoColor=white">
  <img alt="Rust" src="https://img.shields.io/badge/Rust-000000?style=flat-square&logo=rust&logoColor=white">
  <img alt="Svelte" src="https://img.shields.io/badge/Svelte-FF3E00?style=flat-square&logo=svelte&logoColor=white">
  <img alt="libmpv" src="https://img.shields.io/badge/playback-libmpv-691F69?style=flat-square">
  <a href="LICENSE"><img alt="GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-A42E2B?style=flat-square"></a>
</p>

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-Home-Page-Breeze-Theme.jpg" alt="Home" width="240"><br><sub>Home</sub></td>
    <td align="center"><img src="docs/screenshots/03-Search-Page-For-You.jpg" alt="Search" width="240"><br><sub>Search</sub></td>
    <td align="center"><img src="docs/screenshots/13-Search-Results-Top-Result-Songs.jpg" alt="Search results" width="240"><br><sub>Search results</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/12-Library-Offline-Playlists-Songs.jpg" alt="Offline library" width="240"><br><sub>Offline library</sub></td>
    <td align="center"><img src="docs/screenshots/04-Stats-Page-Listening-Stats.jpg" alt="Stats" width="240"><br><sub>Stats</sub></td>
    <td align="center"><img src="docs/screenshots/05-Settings-Appearance-Theme-Breeze.jpg" alt="Appearance Breeze" width="240"><br><sub>Appearance - Breeze</sub></td>
  </tr>
</table>

### Themes

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/10-Settings-Appearance-Theme-Default.jpg" alt="Default theme" width="240"><br><sub>Default</sub></td>
    <td align="center"><img src="docs/screenshots/08-Settings-Appearance-Theme-Catppuccin.jpg" alt="Catppuccin theme" width="240"><br><sub>Catppuccin</sub></td>
    <td align="center"><img src="docs/screenshots/11-Settings-Appearance-Theme-Tokyo-Night.jpg" alt="Tokyo Night theme" width="240"><br><sub>Tokyo Night</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/09-Settings-Appearance-Theme-Caffeine.jpg" alt="Caffeine theme" width="240"><br><sub>Caffeine</sub></td>
    <td align="center"><img src="docs/screenshots/07-Settings-Appearance-Theme-Neon.jpg" alt="Neon theme" width="240"><br><sub>Neon</sub></td>
    <td align="center"><img src="docs/screenshots/06-Settings-Appearance-Theme-AMOLED.jpg" alt="AMOLED theme" width="240"><br><sub>AMOLED</sub></td>
  </tr>
</table>

---

## Features

### Inherited from LiMusic

The same Rust core and the same Svelte UI as
[upstream](https://github.com/SimoHypers/limusic), talking to YouTube's InnerTube API:

- **Ad-free playback** through libmpv: gapless queues, seek, loudness normalization from
  YouTube's own metadata, plus speed and pitch.
- **Browse everything:** home, search with suggestions, albums, artists, playlists, history,
  library and stats.
- **Your library:** playlists, liked songs, saved albums and artists, with likes and playlist
  edits.
- **Queue** with radio/automix continuation, restored across restarts.
- **Synced lyrics**, word by word where the source has timings, with translations and tap-to-seek.
- **Listen Together** rooms over `wss://`.
- **Last.fm and ListenBrainz scrobbling.**
- **Make it yours:** themes, accent colours, custom fonts, and artwork-adaptive colour.

### Android-exclusive

What the port adds or rethinks for the phone:

- **Background playback** with a media notification, lock-screen artwork, and headset and
  Bluetooth controls. Back backgrounds the app instead of quitting it.
- **Podcasts that keep playing with the screen off.** A Podcasts tab in the bottom bar: search shows and
  open an episode list, with ±15-second skip buttons and a one-tap speed button (¾× to 2×) on the
  player. Lock the phone and the episode keeps going, just like YouTube Music podcasts.
- **Polite audio focus.** Notification sounds duck the music for three seconds instead of pausing
  it. Phone calls still pause playback.
- **Volume that behaves like a phone.** Hardware volume by default, with an optional 100–500%
  software boost behind a warning.
- **Offline downloads** for songs, playlists and albums, with an Offline page. Saved files resolve
  before the network, so playback works with no connection.
- **Phone sign-in:** a dedicated Google sign-in WebView, plus a pasted-cookie fallback for when
  Google refuses the embedded flow.
- **One scrolling mobile Library.** Hide the sections and playlists you don't use, and sort by
  YouTube order or Name A–Z.
- **A YouTube-Music-style phone player:** Up next / Lyrics / Comments tabs, a sheet that stays
  mounted when minimised, a cinematic lyrics view, and animations throughout.
- **Responsive** across phones, cover screens, unfolded foldables and tablets.
- **Official LiMusic logo and app icon**, arm64-v8a, Android 8.0+.

---

## Install

The current APK is `limusic-1.3.0-arm64-v8a.apk` on the
[releases page](https://github.com/DumDuky/limusic-android/releases/latest). The package id is
`com.limusic.desktop`.

1. Download the APK to the phone, or transfer it over USB.
2. Open it from your file manager and allow **Install unknown apps** for that app when prompted.
3. Play Protect and Samsung's Auto Blocker may warn about a self-signed APK. Choose **Install anyway**.

Over USB:

```powershell
adb install -r limusic-1.3.0-arm64-v8a.apk
```

The `-r` flag updates in place and keeps your data. Installing a build signed with a different key
does not, so keep updates coming from this repository's releases.

**SHA-256**

```
2DB8477337A4BB0748D898F0F5430259534A7AC1C7D3F4042F55CF561D3C7FC5
```

## Signing in

The app opens a dedicated Google sign-in WebView with a desktop user agent and a small fingerprint
shim, so the normal account flow can complete. Google sometimes refuses embedded sign-in anyway, so
the account sheet also has a pasted-cookie fallback:

1. On a computer, open <https://music.youtube.com> and sign in.
2. Open DevTools → **Network**, click any request, and copy the whole **Cookie** request header. It
   starts with `VISITOR_INFO1_LIVE=` and contains `SAPISID`.
3. In LiMusic, open **Account**, paste it into the box and tap **Connect**.

The cookie is validated before anything is stored. It lives in the app's local SQLite database and
is used for your library, playlists, likes and uploads. Signing out deletes it.

## Offline downloads

Save a song, playlist or album from its item menu. The **Offline** page is the saved playlist, and
saved files are resolved before the network, so playback keeps working with no connection at all.

## Build from source

You need:

- Rust
- JDK 17
- Android SDK with platform 36
- NDK r27
- Node 20+
- pnpm 10

Then, from the repository root:

```powershell
.\scripts\build-android.ps1
```

The script builds the SvelteKit SPA and runs `assembleArm64Release`. The release APK is signed with
a local keystore whose properties file is gitignored; keep it out of the repository and never
publish it. Without it, the release build is unsigned.
[ANDROID.md](ANDROID.md) covers the signing setup, the toolchain paths and the manual Gradle steps.

## Architecture

- A pure Rust core speaks YouTube's InnerTube API, picks a client identity, and resolves streams.
- The SvelteKit SPA in `ui/` only talks to the Rust core. It never contacts YouTube itself.
- Playback is libmpv, taken from mpv-android and bundled per-ABI in `jniLibs`, with FFmpeg alongside it.
- A Kotlin foreground service owns the MediaSession, the notification and audio focus.

Platform-specific internals — the JNI seam, the service lifecycle and the Gradle changes — are
documented in [ANDROID.md](ANDROID.md).

## Known limitations

- No BotGuard/PoToken on Android. The resolver falls back to the direct `VISIONOS` client, so a
  small number of tracks may not stream.
- Local music folders are hidden: Android's file picker returns `content://` URIs that the desktop
  folder scanner cannot read.
- Music videos may be unavailable for the same stream-stack reason.
- No Discord Rich Presence and no desktop auto-updater.
- arm64-v8a only.
- This is an unofficial port. YouTube-side changes can break playback at any time.

## Contributing and security

Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request, and
[SECURITY.md](SECURITY.md) before reporting anything sensitive.

Never paste cookies, tokens, keystore material or passwords into a public issue. A session cookie is
a password to your Google account.

## Credits

- **LiMusic**, the original project and upstream for this port, by
  [SimoHypers and contributors](https://github.com/SimoHypers/limusic). Everything here is built on
  their work, and this port inherits its GPL-3.0 license from it.
- **libmpv** and **mpv-android**, for the native playback libraries bundled with the APK.
- **FFmpeg**, for the codecs those libraries link against.
- **Tauri**, **Rust** and **SvelteKit**, for the stack the app is assembled from.
- Third-party licenses and notices are collected in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## License

LiMusic for Android is distributed under the **GNU General Public License v3.0**, inherited from the
original project. The full text is in [LICENSE](LICENSE).

This is a modified version of LiMusic, as described in GPL-3.0 section 5(a). The complete
corresponding source for this build is this repository, and the upstream original is
<https://github.com/SimoHypers/limusic>.

This project is not affiliated with, endorsed by, or supported by the LiMusic authors, YouTube,
Google LLC, or any of their affiliates. All trademarks belong to their respective owners.
