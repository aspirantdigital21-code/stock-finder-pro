# Build 1 acceptance
1. Verify artifact SHA256 on mobile.
2. Install APK on Android 8+ (unknown app installation permission if required).
3. Launch without AutoJs6; verify title, version 0.1.0 / build 1 and all five planned destinations.
4. Check dark UI, safe insets, rotation and back navigation; no crash.
5. Confirm no accessibility, storage, or API key request in this foundation build.
6. Report actual phone model/Android version and screenshots, not secrets.
CI unit tests check only the foundation destination list. They are not device or provider tests.
