#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
source "$project_root/scripts/env.sh"
exec "$HOME/.local/share/pleos/android-studio/bin/studio" "${1:-$project_root/samples/vehicle-sdk}"
