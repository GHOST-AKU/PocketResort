#!/usr/bin/env bash
# Produce the installable test build for the 5.5.2 test track.
# Never generate a replacement key if the keystore is missing.
set -euo pipefail
cd "$(dirname "$0")/.."
tools="${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/35.0.0"
store="${RESORT_TEST_KEYSTORE:-$HOME/.android/debug.keystore}"
pin=93c566d90649f87cc836ea27871bd8d1e46fb4be53a563760f5e37b8054f4247
apk=app/build/outputs/apk/release/app-release-unsigned.apk
output="${1:-app/build/outputs/apk/release/PocketResort-preview.apk}"
test -f "$store" || { echo 'Missing 5.5.2 preview keystore.' >&2; exit 1; }
test -f "$apk" || { echo 'Run assembleRelease first.' >&2; exit 1; }
fingerprint=$(keytool -exportcert -alias androiddebugkey -keystore "$store" -storepass android | sha256sum | cut -d ' ' -f1)
test "$fingerprint" = "$pin" || { echo 'Unexpected preview signing key.' >&2; exit 1; }
"$tools/zipalign" -c 4 "$apk"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$tools/apksigner" sign --ks "$store" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out "$tmp/app.apk" "$apk"
actual=$("$tools/apksigner" verify --print-certs "$tmp/app.apk" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
test "$actual" = "$pin" || { echo 'APK certificate mismatch.' >&2; exit 1; }
"$tools/zipalign" -c 4 "$tmp/app.apk"
mv "$tmp/app.apk" "$output"
echo "Verified $output ($actual)"
