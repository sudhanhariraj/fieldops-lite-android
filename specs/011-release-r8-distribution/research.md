# Research: Feature 011 — Release Hardening, R8 Minification & Play Distribution

## Findings

1. **AGP 9.5.3 Optimization DSL**:
   - `gradle/libs.versions.toml` specifies `androidGradlePlugin = "9.5.3"` (`>= 9.3.0`).
   - Per Android R8 docs / `r8-analyzer` guidance, `buildTypes.release` on AGP 9.3+ should use:
     ```kotlin
     optimization {
         enable = true
     }
     proguardFiles("proguard-rules.pro")
     ```
     which turns on R8 full-mode code shrinking/obfuscation, optimized resource shrinking, and `proguard-android-optimize.txt` together, and enables `:app:analyzeReleaseR8Config`.
2. **Reflection / Serialization / DI Inventory**:
   - `@Serializable` classes in `app/src/main/kotlin` are limited to Navigation 3 `NavKey` routes (`navigation/NavigationKeys.kt`), compiled via `org.jetbrains.kotlin.plugin.serialization` (consumer rules bundled in `kotlinx-serialization-json`).
   - `@Database` (`FieldOpsDatabase`), `@HiltWorker` (`SyncWorker`), Hilt components, WorkManager, and Firebase SDKs all ship embedded consumer ProGuard rules.
   - Firestore task documents serialize via explicit `Map<String, Any?>` and typed getters (no `DocumentSnapshot.toObject(DTO::class.java)` reflection).
3. **Externalized Signing Design**:
   - Checking environment variables (`FIELDOPS_KEYSTORE_PATH`, `FIELDOPS_KEYSTORE_PASSWORD`, `FIELDOPS_KEY_ALIAS`, `FIELDOPS_KEY_PASSWORD`) first, then falling back to root `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), ensures CI secrets (`secrets.FIELDOPS_KEYSTORE_BASE64` decoded to a runner temp file) and local untracked builds both work seamlessly while leaving `signingConfig = null` (unsigned APK/AAB) on unconfigured PRs and clean checkouts.
