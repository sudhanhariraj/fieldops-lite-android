# Data Model & Build Configuration Contracts: Feature 011

This feature modifies no Room entities or Firestore document schemas. It defines externalized release signing configuration contracts:

- **Environment variables (local or CI secrets)**:
  - `FIELDOPS_KEYSTORE_PATH` — Path to `.jks` / `.keystore` file (in CI decoded from optional `secrets.FIELDOPS_KEYSTORE_BASE64` to `$RUNNER_TEMP/release-keystore.jks`)
  - `FIELDOPS_KEYSTORE_PASSWORD` — Keystore store password
  - `FIELDOPS_KEY_ALIAS` — Signing key alias
  - `FIELDOPS_KEY_PASSWORD` — Signing key password
- **Local optional properties file (gitignored)**: `keystore.properties` at repository root with keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
- **R8 outputs (gitignored)**:
  - `app/build/outputs/apk/release/` — Shrunk APK (`app-release.apk` when signed, `app-release-unsigned.apk` when unsigned)
  - `app/build/outputs/bundle/release/app-release.aab` — Shrunk Android App Bundle
  - `app/build/outputs/mapping/release/mapping.txt` — R8 deobfuscation mapping file
