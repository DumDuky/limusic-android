# Third-party notices

LiMusic for Android is distributed under GPL-3.0; the full text is in [LICENSE](LICENSE). This file
lists the third-party components shipped in the APK and the licences they are used under.

Versions are taken from `Cargo.lock`, `ui/pnpm-lock.yaml`, the vendored tree, or the Gradle files.
Where a bundled binary does not record its version or licence text in this repository, the entry
points at the upstream project rather than guessing.

| Component | Version or scope | License | Source |
|---|---|---|---|
| mpv / libmpv | `libmpv.so`, arm64-v8a prebuilt (version not recorded in this repo) | GPL-2.0-or-later; libmpv is also offered under LGPL-2.1-or-later. See upstream for the exact build. | <https://mpv.io>, <https://github.com/mpv-android/mpv-android> |
| FFmpeg (`libavcodec`, `libavformat`, `libavutil`, `libavfilter`, `libavdevice`, `libswresample`, `libswscale`) | arm64-v8a prebuilt shared objects from the mpv-android bundle (version not recorded in this repo) | LGPL-2.1-or-later by default; GPL if built with `--enable-gpl`. See upstream. | <https://ffmpeg.org>, <https://github.com/mpv-android/mpv-android> |
| libc++ (`libc++_shared.so`) | Android NDK r27 | Apache-2.0 WITH LLVM-exception. See upstream. | <https://developer.android.com/ndk> |
| Tauri | 2.11.5 | MIT OR Apache-2.0 | <https://tauri.app> |
| Tauri plugins (`process`, `dialog`, `clipboard-manager`, `updater`) | 2.x, pinned in `Cargo.lock` | MIT OR Apache-2.0 | <https://tauri.app> |
| Rust crates | All workspace and transitive crates, pinned in `Cargo.lock` | Per crate. See each crate's metadata. | <https://crates.io> |
| `@tauri-apps/api` | 2.11.1 | Apache-2.0 OR MIT | <https://tauri.app> |
| Svelte | 5.57.1 | MIT | <https://svelte.dev> |
| SvelteKit | 2.69.1 | MIT | <https://svelte.dev/docs/kit> |
| bits-ui | 2.18.1 | MIT | <https://bits-ui.com> |
| Tailwind CSS | 4.3.2 | MIT | <https://tailwindcss.com> |
| QuickJS (quickjs-ng fork) | 0.8.0, vendored at `vendor/rquickjs-sys/quickjs` | MIT; the LICENSE file is present in that directory. | <https://bellard.org/quickjs>, <https://github.com/quickjs-ng/quickjs> |
| rquickjs / rquickjs-sys | 0.9.0 | MIT | <https://github.com/DelSkayn/rquickjs> |
| HugeIcons (`@hugeicons/core-free-icons`, `@hugeicons/svelte`) | 4.2.3 / 1.1.4 | MIT, per the packages' `license` field | <https://hugeicons.com> |
| @fontsource-variable fonts (DM Sans, IBM Plex Sans, Montserrat, Outfit, Oxanium) | 5.3.0 / 5.2.8 / 5.3.0 / 5.3.0 / 5.2.8 | OFL-1.1 | <https://fontsource.org> |
| AndroidX and Material Components | Versions pinned in `src-tauri/gen/android/app/build.gradle.kts` | Apache-2.0. See upstream. | <https://developer.android.com/jetpack/androidx> |
| Kotlin standard library | 2.2.10 | Apache-2.0. See upstream. | <https://kotlinlang.org> |

## mpv, FFmpeg and copyleft

The native playback stack is not rebuilt by this repository. `libmpv.so` and the FFmpeg shared
objects in `src-tauri/gen/android/app/src/main/jniLibs/arm64-v8a/` are prebuilt binaries taken from
the [mpv-android](https://github.com/mpv-android/mpv-android) arm64-v8a build.

mpv and FFmpeg are copyleft software. Distributing them inside this APK means the distribution has
to comply with their terms. This project does that by licensing the whole application under
GPL-3.0 and by publishing its complete corresponding source in this repository. The sources for the
bundled native libraries are available from the upstream projects linked above, including the
mpv-android build scripts and FFmpeg's own source releases.

`libmpv.so` is linked by the Rust application; it is not modified by this repository.

## Notes

- The `license` fields above were checked against the files in this repository where those files
  exist: `Cargo.toml`, `Cargo.lock`, `ui/package.json`, `ui/pnpm-lock.yaml`,
  `vendor/rquickjs-sys/quickjs/LICENSE`, and the installed npm package metadata.
- Rust dependencies are not enumerated individually. `Cargo.lock` is the authoritative list of
  versions, and each crate ships its own licence metadata.
- The HugeIcons packages declare MIT in their package metadata. Their `LICENSE` file is listed in
  the package manifest but is not present in the checked-in tree, so the full text is at the
  upstream project.

## Trademarks

YouTube, Google, Android, Samsung, Bluetooth, Last.fm, ListenBrainz and all other names and marks
are the property of their respective owners. LiMusic for Android is an unofficial port: it is not
affiliated with, endorsed by, or supported by the LiMusic authors, YouTube, Google LLC, or any of
their affiliates.
