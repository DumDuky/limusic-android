# Contributing to LiMusic for Android

This repository is an unofficial community port of [LiMusic](https://github.com/SimoHypers/limusic)
by SimoHypers, moved from desktop Tauri to Android. The desktop app is upstream: bugs that also
happen in the desktop build belong in the [upstream issue tracker](https://github.com/SimoHypers/limusic/issues),
not here. This tracker is for Android packaging, the Kotlin playback service, Android-specific Rust
stubs, and mobile UI behaviour.

The technical reference for this port is [ANDROID.md](ANDROID.md). Read it before changing anything
under `src-tauri/gen/android/` or `src-tauri/src/android/`. [README.md](README.md) covers installing
and the known limitations.

## Set up

You need:

- Rust (a GNU or MSVC host toolchain is fine)
- JDK 17
- Android SDK with platform 36
- Android NDK r27
- Node 20+
- pnpm 10

From the repository root, build the release APK with one command:

```powershell
.\scripts\build-android.ps1
```

The script builds the SvelteKit SPA, then drives Gradle's `assembleArm64Release`, and leaves the APK
at `src-tauri/gen/android/app/build/outputs/apk/arm64/release/app-arm64-release.apk`. The script uses
this machine's toolchain paths when `JAVA_HOME`, `ANDROID_HOME` and `ANDROID_NDK_HOME` are not
already set. If your SDK lives somewhere else, set those variables first. The manual Gradle and
cargo equivalent is in [ANDROID.md](ANDROID.md#build).

The release build is signed only when `src-tauri/gen/android/keystore.properties` and the keystore
exist. Without them you get an unsigned release APK, which is fine for testing locally but will not
install over a release build.

### Hot reload

For day-to-day work, with a device or emulator attached and the Tauri 2 CLI installed
(`cargo install tauri-cli --version "^2"`):

```bash
cargo tauri android dev
```

That starts the Vite dev server and installs a debug build (`com.limusic.desktop.debug`). There is no
`tauri` script in `ui/package.json`, so use the Rust CLI rather than `pnpm tauri`. Note that the
release script does not go through `tauri android build`: on Windows the CLI wants to symlink
`libapp_lib.so` into `jniLibs`, which needs Developer Mode, so this project's Gradle task copies it
instead. If the dev command fails on that step, use the manual build in [ANDROID.md](ANDROID.md#build)
and reinstall the APK. Frontend-only changes still reload normally once the app is running.

## Formatting

Rust:

```bash
cargo fmt --all
```

`rustfmt.toml` is committed, so a clean run changes only the code you touched. Keep formatting out of
feature commits: a reformat of unrelated files buries the real change and makes review harder. If
`cargo fmt` wants to rewrite files you never opened, open an issue instead of committing the churn.

The frontend has no Prettier config and no formatter script. Turn off format-on-save for `ui/` rather
than letting your editor restyle quotes, trailing commas and indentation across a file. Match the
style of the file you are in, and keep diffs to the lines you actually changed.

## Tests

No automated CI builds or tests the Android app, so run these yourself before opening a pull
request:

```bash
cargo test --all
cargo test -p limusic-app --lib -- --ignored --nocapture   # network: live lyrics APIs
cd ui && pnpm check                                        # svelte-check + TypeScript
```

The default `cargo test --all` run is offline. Tests that hit a live service are `#[ignore]`d, so run
the ignored set when you touch lyrics providers, stream resolution, or anything that talks to
YouTube. A provider whose endpoint changed tends to return "no lyrics" instead of an error, which
looks exactly like a track that has none.

`pnpm check` needs `pnpm install` in `ui/` first. If you change Svelte components or TypeScript
types, this is the minimum check.

## Pull requests

- Target `main` and branch from `main`. It is the only branch.
- One change per pull request. Unrelated changes cannot be reviewed or reverted separately.
- Say **why**, not only what the diff does. Link the issue if there is one.
- Say what you tested: which device, which Android version, and whether you tested online, on mobile
  data, and offline. "Played three tracks on a Pixel 8 / Android 15, then turned Wi-Fi off and
  repeated it" is more useful than "tested".
- Include a screenshot or screen recording for visible UI changes. Check it for personal data first.
- Opening a pull request does not guarantee a review or a merge. This is a small project; a clear
  description and a small diff are the best way to get one.

## Signing keys and secrets

The release keystore (`src-tauri/gen/android/limusic-release.keystore`) and
`src-tauri/gen/android/keystore.properties` are gitignored. They must **never** be committed, pasted
into an issue or pull request, attached to a bug report, or shared with anyone. The same applies to
the `LIMUSIC_STORE_PASSWORD`, `LIMUSIC_KEY_ALIAS` and `LIMUSIC_KEY_PASSWORD` values.

A YouTube session cookie is a password to your Google account. Never put a cookie, an OAuth token, an
API key, or a full account identifier in a public issue, pull request, screenshot or log. If you
think you have leaked a credential, revoke or rotate it first, then tell the maintainer through the
private route in [SECURITY.md](SECURITY.md).

Do not commit personal data either. Screenshots must not show your email address, real name, profile
photo, subscriber count, or account identifiers. Crop them, or use an account you do not mind
showing. The same goes for logs and database dumps.

## AI-assisted contributions

AI-assisted contributions are welcome. Name the model that wrote the code in the pull request
description, for example "Claude Sonnet 4.5" or "GPT-5.2", not just "AI". If an agent opens the pull
request itself, it should state its own model the same way. You are responsible for reviewing and
testing what the model produced, including licence and security implications.

## License

LiMusic for Android is distributed under the GNU General Public License v3.0, inherited from the
upstream project; the full text is in [LICENSE](LICENSE). By opening a pull request you agree that
your contribution is licensed under the same terms. There is no separate CLA.

## Security issues

Do not open a public issue for a security problem. Follow [SECURITY.md](SECURITY.md) instead.
