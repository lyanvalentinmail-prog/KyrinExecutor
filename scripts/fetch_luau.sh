#!/usr/bin/env bash
# Fetches the official Luau VM sources (pinned version) into the native module.
# Used both locally and by GitHub Actions. Sources are git-ignored; only the pin lives in git.
set -euo pipefail

LUAU_TAG="0.751"
LUAU_COMMIT="658989e5a686c2983fc47bbf28c20a4733aef232"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
DEST="${REPO_ROOT}/native/src/main/cpp/luau"
MARKER="${DEST}/CMakeLists.txt"

if [ -f "${MARKER}" ]; then
    echo "Luau ${LUAU_TAG} already present at ${DEST} – skipping download."
    exit 0
fi

echo "Downloading Luau ${LUAU_TAG} (commit ${LUAU_COMMIT}) ..."
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "${TMP_DIR}"' EXIT

curl -fsSL "https://codeload.github.com/luau-lang/luau/tar.gz/refs/tags/${LUAU_TAG}" \
    -o "${TMP_DIR}/luau.tar.gz"

# Verify integrity against the pinned tag commit recorded in this repository.
ACTUAL_COMMIT="$(git ls-remote https://github.com/luau-lang/luau.git "refs/tags/${LUAU_TAG}" | cut -f1)"
if [ "${ACTUAL_COMMIT}" != "${LUAU_COMMIT}" ]; then
    echo "ERROR: tag ${LUAU_TAG} moved: expected ${LUAU_COMMIT}, got ${ACTUAL_COMMIT}" >&2
    exit 1
fi

mkdir -p "${DEST}"
tar -xzf "${TMP_DIR}/luau.tar.gz" -C "${DEST}" --strip-components=1

if [ ! -f "${MARKER}" ]; then
    echo "ERROR: extraction failed – ${MARKER} not found" >&2
    exit 1
fi

echo "Luau ${LUAU_TAG} ready at ${DEST}"
