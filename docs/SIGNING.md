# Development signing and foundation checkpoint

B001 (app version 0.1.0, versionCode 1) at commit 83089a941de164631defcdc51fa677f7d643cf34, Actions run 46837716995, passed CI. The user verified artifact checksums, installed via File Manager and launched the app on a real Android phone. Termux direct installer launch produced a parsing error; opening the same APK through File Manager worked. No functional provider or media tests are claimed.

## Stable private development signing

Use a locally generated RSA 3072 PKCS12 keystore, alias stockfinderpro, with identical store/key password. Keep an encrypted/private backup of the keystore and separately retain its password. Never commit key material, passwords or base64 values. Repository Actions secrets:
- SFP_KEYSTORE_B64: base64 of the PKCS12 file.
- SFP_SIGNING_PASSWORD: password (not base64).

CI restores signing material in runner temp, checks the alias, signs debug builds with the persistent key, verifies the APK certificate matches the keystore, records certificate SHA-256 in BUILD_INFO.txt, and removes temporary key files. Missing signing secrets fail trusted builds instead of silently publishing a differently signed APK. Pull requests use no signing secrets and do not publish APKs.

This is a private development certificate for sideloaded test APKs, not a decision about Play Store production signing. B001 must be uninstalled once before the first persistent-signed APK because its certificate differs; B001 contains no project data. Future builds must keep the same application ID and key, with increasing version codes. Never rotate the key casually. Before any public release, decide the release signing and update/migration strategy.

Current state: signing configuration committed; secrets and signed CI validation pending. Phase 2 UI not implemented yet.

## Automatic setup and certificate pin
Generate a random 256-bit password once on the device and store it in a mode-0600 file alongside the mode-0600 PKCS12 keystore under the mode-0700 private Termux directory ~/.stockfinder-signing/. Back up both securely before uninstalling Termux or clearing app data. The GitHub Actions repository variable SFP_CERT_SHA256 contains only the public lowercase SHA-256 certificate fingerprint. CI refuses a keystore or APK that differs from this pin. The setup command must not generate a replacement key when remote signing secrets already exist but the local key is missing. The same key/password are reused on repeat setup. No passwords, keystore bytes or signing material are printed or committed. The repository variable is administratively mutable; never change it for routine updates.
