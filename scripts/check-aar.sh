#!/usr/bin/env bash
# Checks the native libraries in a built .aar: for every ABI, both libraries
# are there with their sonames and 16 KB alignment, libconcord-jni.so links to
# libconcord.so and exports exactly the external funs of the Kotlin facade,
# and libconcord.so exports every core function the JNI glue calls.
#
# Usage: check-aar.sh <file.aar> [abi...]   (default: the three ABIs)
# Needs ANDROID_NDK for its llvm-readelf.
set -euo pipefail

: "${ANDROID_NDK:?ANDROID_NDK must point at an NDK install}"
aar="$1"
shift
[ $# -gt 0 ] || set -- arm64-v8a armeabi-v7a x86_64

root="$(cd "$(dirname "$0")/.." && pwd)"
readelf="$(find "$ANDROID_NDK/toolchains/llvm/prebuilt" -name llvm-readelf | head -1)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
unzip -q "$aar" 'jni/*' -d "$work"

fail=0
bad() { echo "FAIL $1" >&2; fail=1; }

exports() { "$readelf" --dyn-syms -W "$1" | awk '$5 == "GLOBAL" && $7 != "UND" { print $8 }' | sort; }

jni_expected="$(sed -n 's/.*external fun \([A-Za-z]*\)(.*/Java_io_github_oviron_libconcord_Concord_\1/p' \
    "$root/src/main/kotlin/io/github/oviron/libconcord/Concord.kt" | sort)"
core_expected="$(sed -n 's/^extern .* \(concord_[a-z_]*\)(.*/\1/p' "$root/src/main/cpp/concord_jni.c" | sort)"
if [ -z "$jni_expected" ] || [ -z "$core_expected" ]; then
    echo "The sources name no functions to look for" >&2
    exit 1
fi

packed="$(cd "$work/jni" && printf '%s\n' * | sort)"
[ "$packed" = "$(printf '%s\n' "$@" | sort)" ] || bad "ABIs in the .aar: $(echo "$packed" | xargs), expected: $*"

for abi in "$@"; do
    for name in libconcord.so libconcord-jni.so; do
        so="$work/jni/$abi/$name"
        [ -f "$so" ] || { bad "$abi: no $name"; continue; }
        dynamic="$("$readelf" -dW "$so")"
        grep -qF "soname: [$name]" <<<"$dynamic" || bad "$abi/$name: wrong soname"
        # The last column of a LOAD segment is its alignment.
        while read -r align; do
            (( align >= 0x4000 )) || bad "$abi/$name: a segment is aligned to $align, not 16 KB"
        done < <("$readelf" -lW "$so" | awk '$1 == "LOAD" { print $NF }')
        case "$name" in
            libconcord.so)
                missing="$(comm -23 <(echo "$core_expected") <(exports "$so"))"
                [ -z "$missing" ] || bad "$abi/$name does not export: $(echo "$missing" | xargs)"
                ;;
            libconcord-jni.so)
                grep -qF 'Shared library: [libconcord.so]' <<<"$dynamic" || bad "$abi/$name does not link to libconcord.so"
                found="$(exports "$so" | grep '^Java_' || true)"
                [ "$found" = "$jni_expected" ] || bad "$abi/$name exports: $(echo "$found" | xargs)"
                grep -qx JNI_OnLoad <<<"$(exports "$so")" || bad "$abi/$name has no JNI_OnLoad"
                ;;
        esac
    done
    [ "$fail" -ne 0 ] || echo "OK   $abi"
done
exit "$fail"
