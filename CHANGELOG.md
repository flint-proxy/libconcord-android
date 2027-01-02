# Changelog

All notable changes to this project will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
The version is the one of the bundled Concord and the number of our build on
it, `v<concord>-flint.<n>`; it says nothing about the API, whose breaking
changes bump `bridgeABI`.

## [Unreleased]

### Changed
- `concord_jni.c` declares `concord_start` with the `on_thread_stop` argument
  that the next core takes, and passes none: a thread still detaches itself from
  the JVM as it exits.

## [0.1.1-flint.6] - 2026-12-31

The Kotlin API and `bridgeABI` (1) are the same.

### Changed
- Concord v0.1.1-flint.6. What is new in it is in its
  [changelog](https://github.com/flint-proxy/concord/blob/v0.1.1-flint.6/CHANGELOG.md).
- A node with `reality-opts` and no `client-version` names Xray 26.12.31 to the
  server. It named 1.8.2, and a server with `minClientVer` answered with its
  cover site. A server with a `maxClientVer` under 26.12.31 now needs
  `client-version` in the profile.

## [0.1.1-flint.5] - 2026-12-31

The Kotlin API and `bridgeABI` (1) are the same.

### Changed
- Concord v0.1.1-flint.5, with upstream's changes up to 31 December. What is
  new in it is in its
  [changelog](https://github.com/oviron/concord/blob/v0.1.1-flint.5/CHANGELOG.md).
- A server the core cannot run stays in its groups as unavailable, and what is
  sent through it fails with the reason. It was taken out of its groups before.
  The code of the warning in `core.lastWarnings` is now `proxy_unavailable`; it
  was `proxy_quarantined`. `subject.name` is the same.
- A profile with a server, listener or `tun` value that mihomo rejects is
  rejected as well. The value was ignored, or the server left out, before.
- The core's own script fetches the CA bundle it embeds.
- XHTTP under REALITY sends the `User-Agent` of Firefox or Safari when
  `client-fingerprint` is one of them; it was always Chrome's. The browser
  versions it names keep up with the releases.

## [0.1.1-flint.4] - 2026-12-31

The library has a repository of its own. It was built in
[oviron/concord](https://github.com/oviron/concord), whose releases hold the
versions up to 0.1.1-flint.3. The API, `bridgeABI` (1), the names of the
libraries and of the release files are the same.

### Changed
- Concord v0.1.1-flint.4: `GeoIP.dat` with `geodata-mode: true`, `0.0.0.0` in
  `dns.listen` and `bind-address` serves IPv6 too, and what is listed in its
  [changelog](https://github.com/oviron/concord/blob/v0.1.1-flint.4/CHANGELOG.md).
- Every build, a release too, passes Flint's core contract before it is
  published.
- `libconcord-jni.so` is built with NDK 28.2, like `libconcord.so`. It was
  built with NDK 27.0, the default of the Android Gradle Plugin.
- Releases are no longer marked as prereleases.
- `core.version` in `metadata.json` is the release tag of the core. It
  repeated the tag of the library, which now has a number of its own.
