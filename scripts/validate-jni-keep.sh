#!/usr/bin/env sh
# Checks the sources of the JNI boundary against each other: every class that
# JNI_OnLoad looks up has a -keep rule in consumer-rules.pro, or R8 in the app
# renames it and the library does not load; and every Kotlin external fun has
# its C function, and every C function its external fun. Runs before each
# Gradle build. Names only: the types are checked on a device, by the tests.
set -eu

cd "$(dirname "$0")/.."
cpp=src/main/cpp/concord_jni.c
kotlin=src/main/kotlin/io/github/oviron/libconcord/Concord.kt
fail=0

classes="$(sed -n 's/.*FindClass(env, "\([^"]*\)").*/\1/p' "$cpp" | tr / .)"
[ -n "$classes" ] || { echo "no FindClass in $cpp" >&2; exit 1; }
for class in $classes io.github.oviron.libconcord.Concord; do
    if ! grep -qE "^-keep (class|interface) $class \{ \*; \}" consumer-rules.pro; then
        echo "FAIL $class: no -keep rule in consumer-rules.pro" >&2
        fail=1
    fi
done

externals="$(sed -n 's/.*external fun \([A-Za-z]*\)(.*/\1/p' "$kotlin" | sort)"
functions="$(sed -n 's/^Java_io_github_oviron_libconcord_Concord_\([A-Za-z]*\)(.*/\1/p' "$cpp" | sort)"
if [ -z "$externals" ] || [ "$externals" != "$functions" ]; then
    printf 'FAIL external funs and JNI functions differ\nKotlin:\n%s\nC:\n%s\n' "$externals" "$functions" >&2
    fail=1
fi

[ "$fail" -eq 0 ] && echo "OK   keep rules and JNI functions match"
exit "$fail"
