#!/usr/bin/env bash
# Stage and build the signed Daymark Play Store App Bundle.
#
# This script contains NO secrets. It copies the upload keystore from the local
# sensitive-assets volume, prompts once for the keystore password (never echoed,
# never logged, never written to shell history), builds the release bundle and
# verifies its signature. android/keystore.properties is removed on exit.
#
# Usage:  ./scripts/build-signed-aab.sh
#
# Optional overrides:
#   DAYMARK_KEYSTORE_SRC   path to the .jks upload key
#   DAYMARK_KEYSTORE_PASSWORD  non-interactive password (avoids the prompt)
#   ANDROID_HOME           Android SDK root (defaults to the Homebrew SDK)
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

ANDROID_DIR="$REPO_ROOT/android"
KEYSTORE_DEST="$ANDROID_DIR/release.keystore"
PROPS_FILE="$ANDROID_DIR/keystore.properties"
KEYSTORE_SRC="${DAYMARK_KEYSTORE_SRC:-/Volumes/T5Backup/Daymark/03-local-assets/sensitive/daymark-google-play-upload-key-2026-10-31/daymark-upload-2026-10-31.jks}"
KEY_ALIAS="daymark-upload"
AAB="$ANDROID_DIR/app/build/outputs/bundle/release/app-release.aab"

export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
export PATH="${HOME}/bin:/opt/homebrew/bin:${PATH}"

CREATED_PROPS=0
cleanup() {
  if [[ "$CREATED_PROPS" == "1" && -f "$PROPS_FILE" ]]; then
    rm -f "$PROPS_FILE"
    echo "Removed temporary android/keystore.properties."
  fi
}
trap cleanup EXIT INT TERM

die() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

# --- 1. Upload keystore -------------------------------------------------------
if [[ ! -f "$KEYSTORE_DEST" ]]; then
  [[ -f "$KEYSTORE_SRC" ]] || die "Upload keystore not found at: $KEYSTORE_SRC
Mount the backup volume or set DAYMARK_KEYSTORE_SRC to the .jks path."
  install -m 600 "$KEYSTORE_SRC" "$KEYSTORE_DEST"
  echo "Copied upload keystore to android/release.keystore (mode 600)."
else
  chmod 600 "$KEYSTORE_DEST" 2>/dev/null || true
  echo "Upload keystore already staged at android/release.keystore."
fi

# --- 2. Signing properties (temporary) ---------------------------------------
if [[ -f "$PROPS_FILE" ]]; then
  # Never print the file: read only the storeFile line to catch a stale pointer.
  store_file="$(sed -n 's/^[[:space:]]*storeFile[[:space:]]*=[[:space:]]*//p' "$PROPS_FILE" | head -n 1 | tr -d '\r')"
  if [[ -n "$store_file" && ! -f "$ANDROID_DIR/$store_file" ]]; then
    die "android/keystore.properties points at '$store_file', which does not exist in android/.
Move it aside (mv android/keystore.properties /tmp/) and re-run so the script can repair it."
  fi
  unset store_file
  echo "Using existing android/keystore.properties (left untouched)."
  echo "  (If its password is stale the sign step will fail; delete it and re-run to be prompted.)"
else
  if [[ -n "${DAYMARK_KEYSTORE_PASSWORD:-}" ]]; then
    KEYSTORE_PASSWORD="$DAYMARK_KEYSTORE_PASSWORD"
  else
    printf 'Upload key store password (input hidden): '
    IFS= read -rs KEYSTORE_PASSWORD || die "No password entered."
    printf '\n'
  fi
  [[ -n "$KEYSTORE_PASSWORD" ]] || die "Empty password; aborting."

  # java.util.Properties escapes: backslash first, then leading whitespace.
  escaped="${KEYSTORE_PASSWORD//\\/\\\\}"
  escaped="${escaped//$'\n'/\\n}"
  escaped="${escaped//$'\r'/\\r}"

  umask 077
  {
    printf 'storeFile=release.keystore\n'
    printf 'storePassword=%s\n' "$escaped"
    printf 'keyAlias=%s\n' "$KEY_ALIAS"
    printf 'keyPassword=%s\n' "$escaped"
  } > "$PROPS_FILE"
  chmod 600 "$PROPS_FILE"
  CREATED_PROPS=1
  unset KEYSTORE_PASSWORD escaped
  echo "Wrote temporary android/keystore.properties (mode 600, removed on exit)."
fi

# --- 3. Build the signed bundle ----------------------------------------------
echo "Building :app:bundleRelease with ANDROID_HOME=$ANDROID_HOME ..."
export SOURCE_DATE_EPOCH="$(git -C "$REPO_ROOT" log -1 --format=%ct)"
echo "SOURCE_DATE_EPOCH=$SOURCE_DATE_EPOCH"
( cd "$ANDROID_DIR" && ./gradlew :app:bundleRelease )

[[ -f "$AAB" ]] || die "Gradle did not produce $AAB"

# --- 4. Verify signature ------------------------------------------------------
echo "Verifying signature with jarsigner ..."
if ! jarsigner -verify "$AAB"; then
  die "jarsigner verification FAILED for $AAB"
fi

SIZE_BYTES="$(wc -c < "$AAB" | tr -d ' ')"
SIZE_HUMAN="$(du -h "$AAB" | cut -f1 | tr -d ' ')"
SHA256="$(shasum -a 256 "$AAB" | cut -d' ' -f1)"

cat <<EOF

Signed App Bundle ready for Google Play Console upload:
  path:     $AAB
  size:     $SIZE_HUMAN ($SIZE_BYTES bytes)
  sha256:   $SHA256
  signing:  jarsigner -verify OK
EOF
