#!/usr/bin/env bash
# Publish the Zynkart Labs F-Droid repo and site to https://labs.zynkart.app (a Cloudflare static-assets Worker)
#
#   scripts/publish-fdroid.sh            build a direct release APK, add it, deploy
#   scripts/publish-fdroid.sh --no-build use the APK already in app/build/outputs
#   scripts/publish-fdroid.sh --site-only  redeploy the site pages only; the app and repo stay as published
#   scripts/publish-fdroid.sh --dry-run  build the repo and site locally, don't deploy (combines with the others)
#
# Needs: fdroidserver in ~/.venvs/fdroidserver, the repo key at ~/keys/zynkart-fdroid-repo.jks
# (password in Keychain service "zynkart-fdroid-repo"), and `npx wrangler login` done once.
# Bump versionCode in app/build.gradle.kts before each release: F-Droid only offers higher ones.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
FD=$ROOT/distribution/fdroid
DIST=$ROOT/distribution/dist
FDROID=${FDROID:-$HOME/.venvs/fdroidserver/bin/fdroid}

BUILD=1 DEPLOY=1 SITE_ONLY=0
for a in "$@"; do
  case $a in
    --no-build) BUILD=0 ;;
    --dry-run) DEPLOY=0 ;;
    --site-only) SITE_ONLY=1 BUILD=0 ;;
    *) echo "Unknown option: $a" >&2; exit 1 ;;
  esac
done

[[ -x $FDROID ]] || { echo "fdroidserver not found at $FDROID" >&2; exit 1; }
if [[ -z "${JAVA_HOME:-}" && -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]]; then
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi
export ANDROID_HOME=${ANDROID_HOME:-$HOME/Library/Android/sdk}

if (( SITE_ONLY )); then
  # Reuse the signed repo from the last publish. A deploy replaces every file on the site, so
  # going ahead without it would take the F-Droid repo offline.
  [[ -f $FD/repo/entry.jar && -f $FD/repo/index-v2.json ]] || {
    echo "No signed repo in $FD/repo. Run scripts/publish-fdroid.sh once (without --site-only) first." >&2
    exit 1
  }
else
(( BUILD )) && scripts/release.sh apk
APK=$ROOT/app/build/outputs/apk/direct/release/app-direct-release.apk
[[ -f $APK ]] || { echo "No APK at $APK" >&2; exit 1; }

# Name the APK after its package and versionCode so older releases can sit beside it.
AAPT=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)aapt2
VC=$("$AAPT" dump badging "$APK" | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p")
mkdir -p "$FD/repo"
if [[ -e $FD/repo/com.zynkart.rewind_$VC.apk ]] && ! cmp -s "$APK" "$FD/repo/com.zynkart.rewind_$VC.apk"; then
  echo "versionCode $VC is already published with a different APK. Bump versionCode first." >&2
  exit 1
fi
cp "$APK" "$FD/repo/com.zynkart.rewind_$VC.apk"

FDROID_KEYSTORE_PASS="$(security find-generic-password -s zynkart-fdroid-repo -w)"
export FDROID_KEYSTORE_PASS
(cd "$FD" && "$FDROID" update --pretty)
unset FDROID_KEYSTORE_PASS
fi
# The repo fingerprint is the SHA-256 of the index signing certificate (public, safe to embed).
FINGERPRINT=$("$JAVA_HOME/bin/keytool" -printcert -jarfile "$FD/repo/entry.jar" 2>/dev/null | sed -n 's/.*SHA256: //p' | tr -d ':')
[[ ${#FINGERPRINT} == 64 ]] || { echo "Could not read the repo fingerprint" >&2; exit 1; }

# Assemble the site: pages + repo, with the fingerprint filled in.
rm -rf "$DIST" && mkdir -p "$DIST/fdroid" "$DIST/rewind"
cp -R "$ROOT/distribution/site/." "$DIST/"
cp -R "$FD/repo" "$DIST/fdroid/repo"
cp "$FD/metadata/com.zynkart.rewind/en-US/icon.png" "$DIST/rewind/icon.png"
sed -i '' "s/__FINGERPRINT__/$FINGERPRINT/g" "$DIST/rewind/index.html"
"$HOME/.venvs/fdroidserver/bin/python" -c "
import qrcode,sys; qrcode.make(sys.argv[1], border=1).save(sys.argv[2])" \
  "https://labs.zynkart.app/fdroid/repo?fingerprint=$FINGERPRINT" "$DIST/rewind/repo-qr.png"

echo "Repo fingerprint: $FINGERPRINT"
echo "Site built in $DIST"
if (( DEPLOY )); then
  WRANGLER_HIDE_BANNER=true npx -y wrangler@${WRANGLER_VERSION:-4.173.1} deploy --config "$ROOT/distribution/wrangler.jsonc"
  echo "Published: https://labs.zynkart.app/rewind/"
fi
