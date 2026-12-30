# Signing key custody

A new 4096-bit RSA key was created for this project in the private Cloud task filesystem because no existing CineNova key was accessible. It has never signed a distributed APK. Check for any previous distribution certificate before the first release.

Public certificate SHA-256

    E3:E2:B4:A2:04:5B:A9:F2:CF:53:CC:5D:8D:43:D1:5D:77:BF:9E:CF:0C:0F:15:A8:56:30:BF:C1:8C:32:6E:A8

The encrypted PKCS12 store uses alias cinenova. The key and password are excluded from source and release bundles. Use the owner-only Cloud filesystem to retrieve the encrypted backup, and separately store the password in an owner-controlled password manager. Do this before the machine expires. Never paste either in a message or attach them to an issue. A second copy on the same machine does not protect against machine loss.

On a trusted offline computer, check the restored file with `keytool -list -v -keystore cinenova.p12 -alias cinenova` and compare the SHA-256 fingerprint. Enter the password only at the hidden prompt. Keep two encrypted backups in separate protected locations. Do not replace this key after distribution. Loss of the key prevents standard upgrades for sideloaded installs.

For CI, restrict access to a protected production environment with human approval, trusted runners and a reviewed default branch. Store the keystore base64 in SIGN_STORE_BASE64 and the password in SIGN_PASSWORD. Base64 is only transport encoding. Set CERT_SHA256 to the above digest without separators. Never upload the keystore as a workflow artifact.
