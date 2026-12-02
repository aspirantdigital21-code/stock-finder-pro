# B029 — regression and release readiness

Status: B028 CI passed; B029 source changes require new CI and real-device acceptance. Do not mark device cases passed without actual evidence. No production release or main merge.

## Changes
- Transfer verified marker now requires bounded valid JSON, matching actual nonzero video size and valid recorded SHA-1; provider hash still compared when supplied. This is a fast metadata/size check, not a full rehash of existing media. Damaged files remain on disk until explicit retry/delete; no automatic deletion. Original worker still verifies bytes and hashes on download.
- At 50 project slots, export saved projects separately from an unsaved draft instead of attempting an invalid 51-project backup. Existing projects remain untouched.
- Inline preview allows restart from ended playback.
- Automated tests cover real-shaped provider references, two-scene timeline/credit metadata round trips, backup capacity, changed media sizes and invalid marker hashes.
- CI verifies application ID, min/target SDK and artifact version against Gradle, pinned signing certificate, test reports and checksums.

## Device matrix (all initially NOT RUN)

| ID | Test | Expected |
|---|---|---|
| D01 | Update B028 to B029 without uninstall | Existing encrypted keys, themes, projects, favourites, downloads and history remain |
| D02 | Wikimedia and Pixabay key diagnostics; search, repeated query, mixed results, load more, cancel | Accurate status; no fixed cache-capacity error; cached repeats retained; no stalls |
| D03 | Scroll Explore; repeat Library/Transfers/Studio switches | No noticeable regression; record phone/OS and frame metrics if available |
| D04 | Online preview, quality, rotation, background/foreground | No crash, no background playback, controls usable |
| D05 | Download, pause, retry, export video/credits, offline play | Valid files, matching bytes/credits; no automatic bulk download |
| D06 | Delete confirmation and corrupted/truncated file scenario on disposable test copy | No unintended deletion; altered size not marked verified |
| D07 | Editor trim, rotation, mirror, fit/crop, custom geometry, mute, live preview | Responsive controls; render output geometry and duration verified |
| D08 | Auto/Small/High/custom bitrate same source | Valid MP4, actual output metrics, source unchanged |
| D09 | Merge two clips with reorder, trim, optional local replacement audio; cancel then render | Correct order, audio and credits; sources preserved |
| D10 | Hindi/Hinglish/English script, scene matching, timeline/SRT/JSON, render from local downloads | Reviewable metadata matches, valid timing and attribution |
| D11 | Backup, import copies, reject malformed backup, full-slot draft backup, expired cache cleanup | Existing projects preserved; no credentials/media bytes in backup; fresh cache retained |
| D12 | Four themes, Settings tabs, large font, portrait and landscape | Readable controls, no clipping/crash; rail where supported |
| D13 | Low-space recovery on test device; repeated playback/render; background interruption | Clear errors, cancellation, no user data loss |
| D14 | Legacy B010/B011 migration on isolated test installation | Existing draft preserved; AutoJs6 import remains separate and unverified |

Report each PASS/FAIL/NOT RUN, phone/Android version, build number, reproduction and screenshots without credentials. Device profiling: capture frame times and memory before/after repeated navigation if ADB is available; do not claim measured improvement without results.

## Release gate
B030 requires device acceptance, explicit user approval, verified artifact identity/signature/checksum, documented limitations. Production main must remain unchanged until release approval. Development APK remains debuggable. Full media backup, legacy AutoJs6 migration, actual visual recognition and simultaneous multitrack mixing are not claimed implemented.
