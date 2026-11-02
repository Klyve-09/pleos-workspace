#!/usr/bin/env bash
# Source this file when using Android tools from a terminal.
if [[ "$(uname -s)" == Darwin ]]; then
  export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
  export ANDROID_USER_HOME="${ANDROID_USER_HOME:-$HOME/.android}"
  if [[ -z "${JAVA_HOME:-}" ]]; then
    JAVA_HOME="$(/usr/libexec/java_home -v 17 2>/dev/null)" || unset JAVA_HOME
  fi
else
  export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
  export ANDROID_USER_HOME="${ANDROID_USER_HOME:-${XDG_CONFIG_HOME:-$HOME/.config}/.android}"
  export JAVA_HOME="${JAVA_HOME:-$HOME/.local/share/pleos/jdk-17}"
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$ANDROID_USER_HOME/avd}"
if [[ -n "${JAVA_HOME:-}" ]]; then
  export JAVA_HOME
fi
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/cmdline-tools/22.0/bin:$PATH"
