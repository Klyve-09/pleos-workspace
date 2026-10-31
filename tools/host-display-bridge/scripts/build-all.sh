#!/usr/bin/env bash

set -Eeuo pipefail

readonly SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
readonly PROJECT_DIR="$(cd -- "${SCRIPT_DIR}/.." && pwd -P)"
readonly OUTPUT_DIR="${PROJECT_DIR}/dist"

mkdir -p "${OUTPUT_DIR}"

build() {
    local os="$1"
    local arch="$2"
    local suffix="${3:-}"
    echo "Building ${os}/${arch}"
    GOOS="${os}" GOARCH="${arch}" CGO_ENABLED=0 \
        go build -trimpath -ldflags="-s -w" \
        -o "${OUTPUT_DIR}/connect-display-bridge-${os}-${arch}${suffix}" .
}

cd "${PROJECT_DIR}"
build linux amd64
build linux arm64
build darwin amd64
build darwin arm64
build windows amd64 .exe
build windows arm64 .exe

echo "Binaries written to ${OUTPUT_DIR}"
