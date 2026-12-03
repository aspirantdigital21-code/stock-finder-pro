# B047 — consolidated device acceptance (NOT RUN)

Record device model, Android version, prior installed version, B047 commit/run, PASS/FAIL/NOT RUN, reproduction steps and non-sensitive evidence. Do not include API keys or private audio. Upgrade in place using the pinned development certificate. The following are manual checks, not CI results.

| ID | Workflow | Expected |
|---|---|---|
| V01 | SHA256 and signature, update B046 or earlier supported build | Same app identity, keys, projects and media retained |
| V02 | Explore all three providers, search, pagination and cancel | Results, credits, rate limits and safe URLs |
| V03 | Network failure, denied key, invalid source and retry | Clear diagnosis, bounded requests, no secret exposure |
| V04 | Individual downloads, cancel/retry, Library/Transfers | Verified playable assets; no raw Pexels export |
| V05 | Local trim, crop, rotate, mirror, compression and merge | Original unchanged, valid output geometry/audio/duration |
| V06 | Project creation, duplicate, JSON import/export and full slots | Independent copies, bounded valid metadata, no secrets/media bytes |
| V07 | Eight-scene mixed provider prepare/render incl. 2834ms range | Correct source selection, duration tolerance and validation |
| V08 | Narration permission deny/allow, import, record and background | No background mic; invalid take does not replace prior |
| V09 | Mixer volume, fades, loop, original mute | Correct audible levels and no timeline extension |
| V10 | Timeline reorder, scrub, local preview and visual trim | Order and source range persist |
| V11 | Cut, dip-black, color/zoom, intro/outro | Correct visuals without unintended retiming |
| V12 | Hindi/English/RTL subtitles, title, timed SRT | Legible and correctly ordered |
| V13 | AVC/HEVC, supported 4K, FPS cap, bitrate, storage | Unsupported blocked, valid output and actual stats |
| V14 | B041 save/reopen/reset creative settings, older JSON | Independent project settings, default compatibility |
| V15 | B042 restore voice/music after restart; duplicate, replace, delete | Other project references retained, missing audio diagnosed |
| V16 | B043 combined proxy, seek, background, cancellation | Synchronized review, no separate export/download, final profile unchanged |
| V17 | B044 moving cross-dissolve, alpha direction, caption midpoint/SRT | Correct overlap and duration; unsupported hardware fails explicitly |
| V18 | B044 original audio/4K restriction | Muted source required, max 1080p; narration/music supported |
| V19 | B045 all themes, 320/360/411dp, landscape/tablet, large fonts/TalkBack | Legible controls, no clipping, selection semantics |
| V20 | B046 combined preview/export, repeated media, credits, cancellation | Same validation and outputs; no stale partial files |
| V21 | Low storage, process interruption, B040 cleanup | Preserve unrelated files, clean only eligible abandoned sessions |
| V22 | Long timeline and repeated searches/render profiling | Record latency, jank, peak memory, thermal and storage; compare to B045/B046 |
| V23 | Dependency vulnerability review and runtime/security verification | Document findings and resolve release-blocking issues |
| V24 | Provider terms, attribution and distribution approval | Verify current terms and obtain required permission before public release |
| V25 | Release signing/distribution plan and explicit approval | Preserve update path; no publish without authorization |

All rows NOT RUN in this implementation session. Automated policy tests and CI are separate evidence. Do not mark this file PASS based solely on a successful APK build.
