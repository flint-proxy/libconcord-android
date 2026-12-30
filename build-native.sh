#!/usr/bin/env bash
#
# Builds libconcord.so from the core submodule for the supported ABIs and puts
# it under src/main/jniLibs/<abi>/, where Gradle links libconcord-jni.so
# against it and packs both into the .aar. CI, releases and people all build
# the core with this script.
#
# Required environment:
#   ANDROID_NDK — path to NDK 28.2 (e.g. $ANDROID_HOME/ndk/28.2.13676358)
#
# Optional:
#   ABIS — space-separated list, default "arm64-v8a armeabi-v7a x86_64"
#   CARGO_TARGET_DIR — where cargo builds, default core/target

set -euo pipefail

cd "$(dirname "$0")"
root="$PWD"

: "${ANDROID_NDK:?ANDROID_NDK must point at an NDK 28.2 install}"
ABIS="${ABIS:-arm64-v8a armeabi-v7a x86_64}"
API_LEVEL=24

if [ ! -f core/Cargo.toml ]; then
    echo "core/ is empty: run 'git submodule update --init'" >&2
    exit 1
fi

case "$(uname -s)" in
    Darwin) ndk_host=darwin-x86_64 ;;
    Linux)  ndk_host=linux-x86_64 ;;
    *) echo "Unsupported host OS: $(uname -s)" >&2; exit 1 ;;
esac
toolchain="$ANDROID_NDK/toolchains/llvm/prebuilt/$ndk_host"
if [ ! -d "$toolchain/bin" ]; then
    echo "NDK toolchain not found: $toolchain/bin" >&2
    exit 1
fi

work="$root/build/native"
mkdir -p "$work"

sha256() {
    if command -v sha256sum >/dev/null; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d' ' -f1
}

# The core embeds assets/ca-certificates.crt, which is empty in its tree. Its
# releases fill in the bundle pinned in its ca-bundle action, and so do we,
# reading the pin there: a new core brings its own.
ca_action=core/.github/actions/ca-bundle/action.yml
ca_asset=core/assets/ca-certificates.crt
ca_name="$(sed -n 's/^ *CA_BUNDLE: *\([A-Za-z0-9._-]*\) *$/\1/p' "$ca_action")"
ca_sha="$(sed -n 's/^ *CA_BUNDLE_SHA256: *\([0-9a-f]\{64\}\) *$/\1/p' "$ca_action")"
if [ -z "$ca_name" ] || [ -z "$ca_sha" ]; then
    echo "No pinned CA bundle in $ca_action" >&2
    exit 1
fi
ca_bundle="$work/$ca_name"
if [ ! -f "$ca_bundle" ] || [ "$(sha256 "$ca_bundle")" != "$ca_sha" ]; then
    curl -fsSL --retry 3 -o "$ca_bundle" "https://curl.se/ca/$ca_name"
    if [ "$(sha256 "$ca_bundle")" != "$ca_sha" ]; then
        echo "SHA-256 mismatch: $ca_name" >&2
        rm -f "$ca_bundle"
        exit 1
    fi
fi
# Put back afterwards, so the submodule stays clean.
trap 'git -C "$root/core" checkout -q -- assets/ca-certificates.crt' EXIT
cp "$ca_bundle" "$ca_asset"

export PATH="$toolchain/bin:$PATH"
export ANDROID_NDK_HOME="$ANDROID_NDK"
export CFLAGS=-DNDEBUG
export CXXFLAGS=-DNDEBUG
export BORING_BSSL_RUST_CPPLIB=c++_static
target_dir="${CARGO_TARGET_DIR:-$root/core/target}"

for abi in $ABIS; do
    case "$abi" in
        arm64-v8a)   target=aarch64-linux-android;   clang=aarch64-linux-android ;;
        armeabi-v7a) target=armv7-linux-androideabi; clang=armv7a-linux-androideabi ;;
        x86_64)      target=x86_64-linux-android;    clang=x86_64-linux-android ;;
        *) echo "Unknown ABI: $abi" >&2; exit 1 ;;
    esac
    under="$(echo "$target" | tr - _)"
    upper="$(echo "$under" | tr '[:lower:]' '[:upper:]')"
    cc="$toolchain/bin/$clang$API_LEVEL-clang"

    cmake_toolchain="$work/$abi.toolchain.cmake"
    printf 'set(ANDROID_ABI "%s")\nset(ANDROID_PLATFORM "android-%s")\ninclude("%s")\n' \
        "$abi" "$API_LEVEL" "$ANDROID_NDK/build/cmake/android.toolchain.cmake" > "$cmake_toolchain"

    echo ">> Building libconcord.so for $abi ($target)"
    # Run in core/: its .cargo/config.toml and rust-toolchain.toml apply there.
    # The soname lets libconcord-jni.so bind to the copy Concord.load loaded.
    (
        cd core
        env \
            "CARGO_TARGET_DIR=$target_dir" \
            "CC_$under=$cc" \
            "CXX_$under=$cc++" \
            "AR_$under=$toolchain/bin/llvm-ar" \
            "CARGO_TARGET_${upper}_LINKER=$cc" \
            "CARGO_TARGET_${upper}_RUSTFLAGS=-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-soname,libconcord.so" \
            "CMAKE_TOOLCHAIN_FILE_$under=$cmake_toolchain" \
            "BINDGEN_EXTRA_CLANG_ARGS_$under=--sysroot=$toolchain/sysroot --target=$clang$API_LEVEL" \
            cargo build --release --locked -p concord-android --target "$target"
    )
    mkdir -p "src/main/jniLibs/$abi"
    cp "$target_dir/$target/release/libconcord.so" "src/main/jniLibs/$abi/libconcord.so"
done

echo ">> Done. Artifacts:"
ls -l src/main/jniLibs/*/libconcord.so
