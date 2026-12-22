#!/usr/bin/env bash
# Builds and runs the native Luau engine test-suite on the host machine.
# This exercises the exact same engine sources that are compiled into the Android .so,
# without needing the Android SDK/NDK.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

"${SCRIPT_DIR}/fetch_luau.sh"

BUILD_DIR="${REPO_ROOT}/native/tests/build"
cmake -S "${REPO_ROOT}/native/tests" -B "${BUILD_DIR}" -DCMAKE_BUILD_TYPE=Release
cmake --build "${BUILD_DIR}" --parallel
"${BUILD_DIR}/engine_tests"
