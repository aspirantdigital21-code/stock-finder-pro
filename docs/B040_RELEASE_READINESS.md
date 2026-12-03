# B040 — Internal release candidate

B039 CI #51 succeeded at commit 806e442fe09c14ea024a902ed30335d376e3a608. B040 CI pending at source commit. This is not a public production release. User requested the next numbered build, not distribution or signing changes.

## Targeted review and changes
- Manifest: allowBackup=false, cleartext=false; microphone optional, foreground recording; launcher exported as required. No new permissions.
- CredentialStore: AndroidKeyStore AES-GCM, provider AAD, synchronized access; existing credentials unchanged. SecureHttp: exact host policy, no redirects, bounded JSON responses and timeouts. No comprehensive security scan or penetration testing performed.
- Startup cleanup: once per process, background IO, only exact UUID-named render_, voice_, music_, local_edit_, local_merge_ private cache directories. Root and all descendants must be at least 24h old; unknown/future timestamps and recent files preserve workspace; symbolic links not followed. No cleanup in filesDir, provider cache, saved media, project storage, exports or credentials. Does not recover abandoned session audio. Tests cover boundaries and preservation.
- CI: parse actual JUnit XML report counts, reject missing/all-skipped/failing results; existing lint, build, package, SDK, version, SHA256 and pinned signature checks unchanged. APK remains debuggable and development-signed.
- About: clearly identifies internal candidate and known limits. No schema changes or broad dependency upgrades.
- Architecture: package modularity, no Gradle module split at this stage. StudioScreen and StudioRenderDialog are still large coordination files. Further refactor with device tests.
- Performance: no real-device profiler data; no measured speed or memory improvement claimed. Cleanup prevents some orphan storage accumulation.
- No main merge, tag/release publication, production signing, provider approval or external upload.

## Release blockers
1. B040 CI and complete real-device acceptance in B040_DEVICE_ACCEPTANCE.md, including repeated combined audio/effects/captions/HEVC/4K export.
2. Measure jank, memory, storage, thermal and cancellation on representative devices; fix regressions. Verify dependency vulnerabilities and current public distribution SDK/privacy requirements before publishing.
3. Pexels API use approval for this app and provider policy review; no standalone Pexels redistribution. Verify live provider limits/attribution.
4. Known functional gaps: true overlapping cross-dissolve, persistent narration/mix/effects/text settings, synchronized mixed preview, cross-provider visual deduplication, exact constant-FPS conversion. Explicitly decide scope before public release.
5. User approval and production signing/distribution plan preserving upgrade identity. Never replace persistent development key in an update path without a migration plan.

CI success only verifies automated build gates, not these blockers.
