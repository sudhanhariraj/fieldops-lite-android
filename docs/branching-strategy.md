# Branching and CI workflow

## Branches

`main` is the default and base branch. Create every work branch from the latest `main`, and open pull requests back to `main`.

Use these prefixes:

| Type | Pattern | Example |
|---|---|---|
| Feature | `feature/<spec-id>-<short-name>` | `feature/001-android-foundation` |
| Bug fix | `bugfix/<short-name>` | `bugfix/task-date-validation` |
| Chore | `chore/<short-name>` | `chore/android-ci` |

Keep a branch focused on one feature, bug fix, or maintenance change. Do not use a long-lived `develop` branch; `main` is the integration base.

## GitHub Actions

`.github/workflows/android-ci.yml` runs on every push, on pull requests targeting `main`, and when manually dispatched. Its `android` job builds the debug APK, runs `testDebugUnitTest` (logic unit tests), `lintDebug`, and `spotlessCheck`, builds R8-minified `assembleRelease` & `bundleRelease` + `:app:analyzeReleaseR8Config` (optionally signing via `FIELDOPS_KEYSTORE_*` secrets when configured) and archives `mapping.txt`, and attempts SonarQube only when a token and the Gradle SonarQube plugin are configured. After `android` passes, the `ui-tests` job boots an API 35 `aosp_atd` emulator and runs `connectedDebugAndroidTest` (instrumented Compose UI and Navigation 3 tests). In parallel, the `firestore-rules` job installs Node.js dependencies and Firebase CLI and runs `tests/firestore-rules/firestore.rules.test.mjs` against the Firestore Emulator (`firebase emulators:exec`).

CI runs Gradle on JDK 21. The app's Kotlin/JVM compilation toolchain and bytecode compatibility remain at Java 17 as configured in `app/build.gradle.kts`.

The debug APK is not published as a release. To retain a downloadable APK, manually run **Android CI** and enable **Upload the debug APK as a downloadable workflow artifact**. The artifact is retained for seven days.

SonarQube is not configured in this repository yet. To enable the optional analysis, configure the SonarQube Gradle plugin and add a GitHub Actions secret named `SONAR_TOKEN`. For SonarQube Server, also set the repository variable `SONAR_HOST_URL`; configure the project key and analysis properties in Gradle.

## Protecting `main`

The workflow file defines CI behavior, but GitHub branch protection is a repository setting. In repository settings, keep `main` as the default branch and require pull requests and successful **Build and verify Android app** and **Run Android UI tests** checks before merging. The local workflow does not change repository settings.
