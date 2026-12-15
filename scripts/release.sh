#!/usr/bin/env bash
# Build a signed release. Reads the upload-key password from the macOS Keychain
# (service "rewind-upload-keystore"), so no secrets live in the repo or shell history.
#
# Usage: scripts/release.sh [bundle|apk]   (default: bundle -> .aab for Play Store)
set -euo pipefail

cd "$(dirname "$0")/.."

export KEYSTORE_PATH="${KEYSTORE_PATH:-$HOME/keys/rewind-upload.jks}"
if [[ ! -f "$KEYSTORE_PATH" ]]; then
  echo "Keystore not found at $KEYSTORE_PATH" >&2
  exit 1
fi

PW="$(security find-generic-password -s rewind-upload-keystore -w)"
export STORE_PASSWORD="$PW" KEY_PASSWORD="$PW"

# Prefer Android Studio's bundled JDK when JAVA_HOME isn't set.
if [[ -z "${JAVA_HOME:-}" && -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]]; then
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi

case "${1:-bundle}" in
  bundle)
    ./gradlew bundlePlayRelease
    echo "Built: app/build/outputs/bundle/playRelease/app-play-release.aab"
    ;;
  apk)
    ./gradlew assembleDirectRelease
    echo "Built: app/build/outputs/apk/direct/release/app-direct-release.apk"
    ;;
  *)
    echo "Usage: $0 [bundle|apk]" >&2
    exit 1
    ;;
esac
