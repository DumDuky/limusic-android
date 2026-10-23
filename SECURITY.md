# Security policy

## Supported versions

Only the latest release is supported.

| Version | Supported |
|---|---|
| 1.3.x (latest release) | Yes |
| Older releases | No |

There are no security backports. If a release is affected, a new APK is published.

## Reporting a vulnerability

Report privately through GitHub's private vulnerability reporting on this repository:

1. Open the **Security** tab of <https://github.com/DumDuky/limusic-android>.
2. Choose **Report a vulnerability**.
3. Describe the issue, the affected version, and how to reproduce it.

Direct link: <https://github.com/DumDuky/limusic-android/security/advisories/new>

If private reporting is unavailable, open a minimal public issue asking for a private channel. Do
not include the vulnerability details, a proof of concept, or any credential in that issue.

**Never post cookies, tokens, keystore material, passwords, or full account identifiers in a public
issue or pull request.** A YouTube session cookie is equivalent to your Google account password.

## What counts as a security issue

- Credential or cookie handling: storage, logging, export, or accidental disclosure.
- Token leakage in requests, errors, analytics, or crash output.
- Signing or configuration mistakes that weaken a release build.
- Path traversal or arbitrary file writes in offline downloads and file handling.
- Code execution or memory corruption reachable through media parsing.
- A dependency or bundled native library with a known exploitable vulnerability that affects this
  app in practice.

General bugs, playback failures, sign-in problems that do not expose data, and feature requests are
not security issues. Use the normal issue templates for those.

## Trust model and scope

Be aware of what this app actually is:

- It talks to YouTube's private, undocumented API. A change on YouTube's side is not a
  vulnerability in this app, and cannot be fixed here beyond adapting the client.
- It streams media through libmpv and the bundled FFmpeg libraries. Crashes or code execution caused
  by bugs in upstream mpv, FFmpeg, or mpv-android are out of scope for this repository; report them
  upstream.
- It is an unofficial port. Problems in the original desktop application belong in the
  [upstream tracker](https://github.com/SimoHypers/limusic/issues), not here.
- Builds you compiled or modified yourself, rooted devices, and APKs from third-party sites are not
  supported.

## What to expect

This is a small, single-maintainer project with no bug bounty. Reports are handled on a best-effort
basis, with no guaranteed response time or SLA. Good reports get an acknowledgement when possible, a
fix in the next release if warranted, and credit if you want it. Please give reasonable time for a
fix before disclosing publicly.
