# Contributing to libconcord-android

Thank you for considering a contribution! Please read [`README.md`](README.md), [`MAINTENANCE.md`](MAINTENANCE.md) and [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md) before making substantial changes. Changes of the core itself go to [flint-proxy/concord](https://github.com/flint-proxy/concord) or to its upstream, [concord-net/concord](https://github.com/concord-net/concord).

## Developer Certificate of Origin (DCO)

Every commit **must** include a `Signed-off-by` trailer certifying the [Developer Certificate of Origin](https://developercertificate.org/):

```sh
git commit -s -m "Describe the observable behavior change"
```

## Development Setup

- **Rust:** `rustup`; the toolchain and the targets come from `core/rust-toolchain.toml`
- **Android NDK:** the `ndkVersion` in `build.gradle.kts`, with `ANDROID_NDK` pointing at it
- **JDK:** `17+` (17 in CI)
- **Android SDK:** `compileSdk 35`, `minSdk 24`, CMake 3.22.1

```sh
git submodule update --init

# 1. Build the core for the ABI of your emulator or device
ABIS=arm64-v8a ./build-native.sh

# 2. Unit tests and the .aar, then the libraries in it
./gradlew :testReleaseUnitTest :assembleRelease -Pabis=arm64-v8a
./scripts/check-aar.sh build/outputs/aar/libconcord-android-release.aar arm64-v8a

# 3. Tests with the real core. Gradle runs them on every connected device:
#    name the one you mean
ANDROID_SERIAL=emulator-5554 ./gradlew :connectedDebugAndroidTest -Pabis=arm64-v8a
```

## Coding Conventions

- **English everywhere:** source code, comments, tests, commit messages, PRs and documentation; `README.ru.md` is the Russian copy of `README.md` and changes with it.
- **Kotlin:** `detekt --input src --build-upon-default-config --config detekt.yml`.
- **C:** the JNI glue compiles with `-Wall -Wextra -Werror`.
- **JNI boundary:** apps depend on the package `io.github.oviron.libconcord`, its API and the names of the two libraries. A breaking change of it, or of the core's JSON API that Flint uses, increments `EXPECTED_BRIDGE_ABI` in `Concord.kt` (see "Core contract" in [MAINTENANCE.md](MAINTENANCE.md)).
- **The example in the README** is `src/androidTest/kotlin/io/github/oviron/libconcord/example`, which the tests run. CI fails if the two differ.
- **License:** contributions are accepted under **GNU GPL-3.0** (`LICENSE`).

## CI Pipeline

Every pull request runs `.github/workflows/ci.yml`:

1. `lint` — detekt, shellcheck, and the README against the example
2. `secrets-scan` — gitleaks over the full history
3. `build` — `.github/workflows/build.yml`, which a release runs too: `libconcord.so` for every ABI, the `.aar` with its checks, the instrumented tests on an x86_64 emulator, and the core contract of flint-proxy/flint-android

## Pull Request Checklist

- [ ] Commits signed off with `git commit -s` (DCO)
- [ ] `./gradlew :testReleaseUnitTest :assembleRelease` and `./scripts/check-aar.sh` pass
- [ ] A change of the JNI glue or the facade is covered by an instrumented test
- [ ] `CHANGELOG.md` updated under `[Unreleased]` for user-visible changes
