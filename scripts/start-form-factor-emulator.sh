#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
# Work around the NVIDIA 615.78.08 / Emulator 37.2.12 DISPLAY2 rendering crash.
# KVM still accelerates the Android guest CPU.
export PLEOS_GPU_MODE="${PLEOS_GPU_MODE:-swiftshader}"
exec "$project_root/scripts/start-emulator.sh" "$@"
