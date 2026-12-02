# StockFinder Pro
TechWadh Media Tools — Native Android Creative Media Studio.

**Status: Phase 7A reliability and library, 0.7.0 (build 7).** This is not a working stock-footage client yet. Five tabs and persistent theme selection are implemented; live API diagnostics and encrypted credentials are added; Wikimedia/Pixabay discovery is added; online preview is added; verified individual transfers are added; basic offline library is added; advanced library and creative engines remain pending. The AutoJs6 RC1 is the migration reference. See docs/FEATURE_INVENTORY.md and docs/ARCHITECTURE.md.

## Build
JDK 17, Android SDK 35, build tools 35.0.0, Gradle 8.9. Run:
```sh
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
CI provisions the pinned Gradle distribution; wrapper binaries are not committed at this stage. GitHub Actions publishes the debug APK and SHA256SUMS.txt only after build, tests and lint succeed.

B001 used a temporary debug certificate. Subsequent trusted CI builds require the persistent development signing secrets; see docs/SIGNING.md. Pull requests run tests without signing secrets or APK distribution. Never put API keys or keystores in Git. Native app private storage is separate from AutoJs6.

Branch policy: develop for integration; main for verified releases. No production release until device acceptance and persistent signing are verified.
