#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
# Requires JDK 17 (or compatible JDK) and Android SDK platform 35.
if [[ -z "${ANDROID_HOME:-}" && -z "${ANDROID_SDK_ROOT:-}" && ! -f local.properties ]]; then
  if [[ -d "$HOME/Library/Android/sdk" ]]; then export ANDROID_HOME="$HOME/Library/Android/sdk";
  elif [[ -d "$HOME/Android/Sdk" ]]; then export ANDROID_HOME="$HOME/Android/Sdk";
  else echo 'Android SDK not found. Install SDK 35 via Android Studio first.' >&2; exit 1; fi
fi
GRADLE="$PWD/.gradle-local/gradle-8.9/bin/gradle"
if [[ ! -x "$GRADLE" ]]; then
  mkdir -p .gradle-local
  curl -fL --retry 2 https://services.gradle.org/distributions/gradle-8.9-bin.zip -o .gradle-local/gradle.zip
  unzip -qo .gradle-local/gradle.zip -d .gradle-local
  rm .gradle-local/gradle.zip
fi
"$GRADLE" :app:assembleDebug --no-daemon
printf '\nAPK: %s/app/build/outputs/apk/debug/app-debug.apk\n' "$PWD"
