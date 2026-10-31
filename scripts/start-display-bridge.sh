#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
source "$project_root/scripts/env.sh"
device="${PLEOS_DEVICE:-emulator-5554}"
adb -s "$device" get-state >/dev/null
if [[ "$(adb -s "$device" shell getprop sys.boot_completed | tr -d '\r')" != 1 ]]; then
  echo 'Wait until the Pleos emulator finishes booting.' >&2
  exit 1
fi
avd_name="$(adb -s "$device" emu avd name | tr -d '\r' | head -n 1)"
if [[ "$avd_name" != Pleos_Connect_v2_1 ]]; then
  echo "Expected Pleos_Connect_v2_1; connected AVD is $avd_name." >&2
  exit 1
fi
bridge_dir="$project_root/tools/host-display-bridge"
if [[ ! -x "$bridge_dir/host-display-bridge" ]]; then
  (cd "$bridge_dir" && go build -o host-display-bridge .)
fi
adb -s "$device" forward tcp:8095 tcp:8095
adb -s "$device" shell am start -n ai.pleos.connectwebconsole/.FormFactorConsoleActivity
echo 'Form factor console: http://127.0.0.1:8095/window-policy'
exec "$bridge_dir/host-display-bridge" --avd "$avd_name" "$@"
