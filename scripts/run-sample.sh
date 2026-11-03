#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
source "$project_root/scripts/env.sh"
device="${1:-emulator-5554}"
adb -s "$device" get-state >/dev/null
if [[ "$(adb -s "$device" shell getprop sys.boot_completed | tr -d '\r')" != 1 ]]; then
  echo 'Wait until the Pleos emulator finishes booting.' >&2
  exit 1
fi
"$project_root/sample/pleos-sample-vehicle-app/gradlew" -p "$project_root/sample/pleos-sample-vehicle-app" assembleDebug
adb -s "$device" install -r "$project_root/sample/pleos-sample-vehicle-app/app/build/outputs/apk/debug/app-debug.apk"
adb -s "$device" shell am start -n ai.pleos.playground.sample.vehicle/.MainActivity
adb -s "$device" forward tcp:8088 tcp:8088
echo 'Pleos Virtual Console: http://127.0.0.1:8088/'
