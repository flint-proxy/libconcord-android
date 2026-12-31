# Changelog

All notable changes to this project will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
The version is the one of the bundled Concord and the number of our build on
it, `v<concord>-flint.<n>`; it says nothing about the API, whose breaking
changes bump `bridgeABI`.

## [Unreleased]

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
