# Quickstart & Release Verification Guide: Feature 010

## Full Local Verification Suite

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat spotlessCheck
.\gradlew.bat connectedDebugAndroidTest
```

## Optional Clean-Checkout Check (Without `app/google-services.json`)

The build applies `com.google.gms.google-services` only when `app/google-services.json` exists. When absent (`FirebaseNotConfigured`), debug and release APKs, unit tests, lint, formatting checks, and instrumented emulator UI tests still build and run cleanly using offline `OwnerScope.DeviceLocal` mode and safe fallbacks in Account & Sync Status screens.
