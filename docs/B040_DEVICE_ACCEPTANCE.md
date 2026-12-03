# B040 device acceptance — unexecuted checklist

Record device model, Android version, installed prior build, B040 commit/run, observed results (PASS/FAIL/NOT RUN), screenshot or diagnostic, and reproduction steps. Never record API keys or personal audio. Test direct upgrade without uninstall. Use B029 regression checklist as additional baseline.

| ID | Workflow | Expected |
|---|---|---|
| D01 | Verify SHA256, signature, update from B039 | Same app identity; data, projects, keys, downloads preserved |
| D02 | All five tabs, themes, portrait/landscape, larger fonts, back | Responsive usable navigation, no crash |
| D03 | Pixabay, Wikimedia, Pexels key/search/preview/pagination | Correct results, attribution, 24h cache, rate-limit notices |
| D04 | Download, cancel, resume/retry, library, transfers | Verified playable media; no raw Pexels export |
| D05 | Local trim/crop/rotate/mirror/compress/merge | Expected geometry, duration/audio, originals preserved |
| D06 | Project backup/import, full slots, process recreation | New copies, no keys/media in JSON; existing project intact |
| D07 | Eight-scene mixed provider render including 2834/3000 case | Prepared valid ranges, Pexels lookup works, final duration validated |
| D08 | Narration permission deny/allow, record/import/background | No background mic, previous valid take preserved, expected audio |
| D09 | Three audio tracks, fades, loop and mute | Audible correct mix, no unexpected duration extension |
| D10 | Timeline drag, reorder, local playback/scrub and online trim | Scene order and range persisted; missing local files diagnosed |
| D11 | Dip-to-black, intro/outro, zoom, colors | Expected visual effect, no timeline shortening |
| D12 | Hindi/English/RTL captions, title, timed SRT | Legible, correct order, approximate cue alignment |
| D13 | AVC/HEVC, 480–2160p, portrait/square, FPS caps/bitrate | Unsupported profile blocked; actual codec/geometry/duration validated |
| D14 | Combined narration/music/effects/captions/export | Playable MP4 with expected audio, text, effects and credits |
| D15 | Low storage, cancellation, repeated render, background | No unsafe export; clean temporary files, saved media intact |
| D16 | Stale abandoned session after restart | Only stale eligible private cache removed; recent/unknown dirs retained |
| D17 | Performance profile with long timeline and repeated searches | Record frame jank, peak memory, time, thermal and storage; no unmeasured pass |
| D18 | Provider policy and license review | Approval documented before public distribution |

All rows NOT RUN by this implementation session. B040 is an internal release candidate until acceptance is evidenced.
