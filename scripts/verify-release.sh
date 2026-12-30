#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?}" "${CERT_SHA256:?hex digest of the approved public certificate}"
apk=${1:?Path to signed APK}
tools="$ANDROID_HOME/build-tools/35.0.0"
cert=$("$tools/apksigner" verify --verbose --print-certs "$apk")
grep -Fqi "Signer #1 certificate SHA-256 digest: $CERT_SHA256" <<< "$cert"
grep -q 'Verified using v2 scheme .*: true' <<< "$cert"
badging=$("$tools/aapt" dump badging "$apk")
grep -Fq "package: name='gamesiteonline.cineNova' versionCode='1' versionName='1.0.0'" <<< "$badging"
grep -Fq "sdkVersion:'26'" <<< "$badging"
if grep -q 'application-debuggable' <<< "$badging"; then exit 1; fi
sha256sum "$apk"
