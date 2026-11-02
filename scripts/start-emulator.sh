#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
source "$project_root/scripts/env.sh"
emulator="$ANDROID_HOME/emulator/emulator"
if [[ ! -x "$emulator" ]]; then
  echo "Android Emulator not found: $emulator" >&2
  echo 'Set ANDROID_HOME to your Android SDK directory and install Android Emulator.' >&2
  exit 1
fi
avd_name="${PLEOS_AVD_NAME:-}"
if [[ -z "$avd_name" ]]; then
  available_avds="$("$emulator" -list-avds)"
  for candidate in Pleos_Connect_v2_1 Pleos_Connect_v2.1.0; do
    if [[ $'\n'"$available_avds"$'\n' == *$'\n'"$candidate"$'\n'* ]]; then
      avd_name="$candidate"
      break
    fi
  done
  if [[ -z "$avd_name" ]]; then
    echo 'Pleos AVD not found. Create one in Android Studio, or set PLEOS_AVD_NAME to its name.' >&2
    echo "Available AVDs: ${available_avds:-none}" >&2
    exit 1
  fi
fi
gpu_mode="${PLEOS_GPU_MODE:-host}"
# Pleos VHAL requires a cold boot; never restore a Quick Boot snapshot.
exec "$emulator" -avd "$avd_name" \
  -port 5554 -grpc 8554 -grpc-use-token \
  -no-snapshot -gpu "$gpu_mode" -memory 4096 -cores 4 "$@"
