#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
source "$project_root/scripts/env.sh"
gpu_mode="${PLEOS_GPU_MODE:-host}"
# Pleos VHAL requires a cold boot; never restore a Quick Boot snapshot.
exec "$ANDROID_HOME/emulator/emulator" -avd Pleos_Connect_v2_1 \
  -port 5554 -grpc 8554 -grpc-use-token \
  -no-snapshot -gpu "$gpu_mode" -memory 4096 -cores 4 "$@"
