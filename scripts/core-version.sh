#!/usr/bin/env bash
# Prints the release tag of flint-proxy/concord that the core submodule is pinned
# to, and fails if it is pinned to anything else. Asks the remote for its
# tags, so it needs no checkout of the submodule.
set -euo pipefail

cd "$(dirname "$0")/.."
commit="$(git rev-parse :core)"
url="$(git config -f .gitmodules submodule.core.url)"
version="$(git ls-remote --tags "$url" 'v*-flint.*' \
    | awk -v commit="$commit" '$1 == commit { sub("refs/tags/", "", $2); sub(/\^\{\}$/, "", $2); print $2 }' \
    | sort -V | tail -1)"
if [ -z "$version" ]; then
    echo "core is at $commit, which is no v*-flint.* tag of $url" >&2
    exit 1
fi
echo "$version"
