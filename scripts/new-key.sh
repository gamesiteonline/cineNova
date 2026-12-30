#!/usr/bin/env bash
set -euo pipefail
umask 077
: "${CINENOVA_PRIVATE:?Choose a new private directory outside the checkout}"
target=$(realpath -m "$CINENOVA_PRIVATE")
repo=$(git rev-parse --show-toplevel)
case "$target/" in "$repo/"*) exit 2;; esac
mkdir -m 700 -- "$target"
openssl rand -base64 48 > "$target/password"
keytool -genkeypair -alias cinenova -keyalg RSA -keysize 4096 -sigalg SHA256withRSA \
 -storetype PKCS12 -keystore "$target/cinenova.p12" -storepass:file "$target/password" \
 -dname "CN=Fahad Mohamed, O=GameSite Online" -validity 12000
keytool -exportcert -alias cinenova -keystore "$target/cinenova.p12" -storepass:file "$target/password" | openssl x509 -inform DER -noout -fingerprint -sha256
