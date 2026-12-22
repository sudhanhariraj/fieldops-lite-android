# Quickstart: Building, Signing, and Tagging v1.0 Release

## 1. Unconfigured / CI Verification Build (No Secrets)

```powershell
.\gradlew.bat assembleRelease bundleRelease :app:analyzeReleaseR8Config
```

Outputs:
- `app/build/outputs/apk/release/app-release-unsigned.apk`
- `app/build/outputs/bundle/release/app-release.aab`
- `app/build/outputs/mapping/release/mapping.txt`

## 2. Signed Release Build via Local `keystore.properties` (Gitignored)

Create `keystore.properties` at repository root (never commit it):

```properties
storeFile=/path/to/upload-keystore.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=upload
keyPassword=YOUR_KEY_PASSWORD
```

Or pass environment variables (`FIELDOPS_KEYSTORE_PATH`, `FIELDOPS_KEYSTORE_PASSWORD`, `FIELDOPS_KEY_ALIAS`, `FIELDOPS_KEY_PASSWORD`), then run:

```powershell
.\gradlew.bat assembleRelease bundleRelease
```

Outputs signed `app-release.apk` and `app-release.aab` ready for Play Console, alongside `mapping.txt` for crash deobfuscation upload.

## 3. GitHub Actions CI Signing Secrets (Optional)

Add these repository secrets in GitHub Settings -> Secrets and variables -> Actions to produce signed CI release artifacts cleanly:
- `FIELDOPS_KEYSTORE_BASE64`: Base64-encoded `.jks` keystore
- `FIELDOPS_KEYSTORE_PASSWORD`
- `FIELDOPS_KEY_ALIAS`
- `FIELDOPS_KEY_PASSWORD`

When unset, CI still builds unsigned R8-minified release APK & AAB and uploads `mapping.txt` without failing.

## 4. Tagging `v1.0.0` After Feature 011 Merges to `main`

```bash
git checkout main
git pull origin main
git tag -a v1.0.0 -m "FieldOps Lite v1.0.0"
git push origin v1.0.0
```
