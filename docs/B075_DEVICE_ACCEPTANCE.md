# B062 — consolidated device acceptance (NOT RUN)

Record device model, Android version, prior installed version, B062 commit/run, PASS/FAIL/NOT RUN, reproduction steps and non-sensitive evidence. Do not include API keys or private audio. Upgrade in place using the pinned development certificate. The following are manual checks, not CI results.

| ID | Workflow | Expected |
|---|---|---|
| V01 | SHA256 and signature, update B056 or earlier supported build | Same app identity, keys, projects and media retained |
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
| V26 | B048 strict CC0/BY filter, NC/ND/SA/unknown and source links | Metadata review only; legacy workflows unchanged |
| V27 | B049 NASA and SVS live search, paging and details | Actual payloads parse; official links; no automatic download |
| V28 | B050 Archive and Prelinger search/refresh | Correct movie collection, rights text and identity |
| V29 | B051 Openverse images, license filter and thumbnails | Correct results, bounded thumbnail requests, placeholder for blocked redirects |
| V30 | B052 import JPEG orientation, PNG transparency, WebP, oversize/bad files | Safe normalization and rejection, original files intact |
| V31 | B052 8-image reorder, durations, zoom/fades, ratios, FPS and export | Valid silent MP4; preview/save/credits; cancel and low storage |
| V32 | B053 Openverse audio categories, duration, metadata and credits | Actual live schema, correct milliseconds and copy |
| V33 | B053 Citizen DJ links and individual local sample import | Official browser review, no bulk download, mixer works |
| V34 | B054 Europeana key add/test/replace/remove, bad key | Encrypted key, header only, no key in errors or source URLs |
| V35 | B054 LoC and Europeana three media categories | Correct real payload, rights review, pagination and source links |
| V36 | B055 directory, themes, Back/rotation and source route | Existing search preserved; Coverr remains inactive |
| V37 | B056 save/update/restart/delete references from all catalogs | Metadata only, no download/project changes |
| V38 | B056 combined discovery missing Europeana key, mixed errors | Per-source status, no unauthorized request |
| V39 | B057 slow/failing/cancelled combined search | Completed results appear progressively and remain on cancellation |
| V40 | B057 matching Hindi/Hinglish/English and unmatched rows | Ranked evidence, unmatched visible in combined search; saved filtering unchanged |
| V41 | Upgrade with saved references, credentials, projects/audio and local media | Same signature; no data loss, no uninstall |
| V42 | Phase 4 network and memory profile, repeated large catalog searches | Record actual latency/heap/jank and resolve release blockers |

All preceding 42 rows NOT RUN in this implementation session. Automated JVM and Python checks are separate evidence. Do not mark PASS from CI alone.

| ID | Additional B058 workflow | Expected |
|---|---|---|
| V43 | Settings > Providers > Discovery diagnostics, test each catalog | One explicit sample page per check; count or safe status; no media download |
| V44 | Europeana missing key, invalid key, successful key | No request without key; explicit safe result; no secret in copied report |
| V45 | Cancel an active check, navigate away, reopen | No further request; session status; no false success |
| V46 | Combined search timing, Openverse missing/blocked thumbnail | Elapsed status; visible placeholder; policy remains unchanged |
| V47 | Copy summary after mixed outcomes, all themes/large text | Fixed labels and counts only, readable controls, no private data |

All 47 manual rows NOT RUN. Live API and physical device evidence remain pending.

| ID | Additional B059 workflow | Expected |
|---|---|---|
| V48 | Import local JPEG/PNG/WebP, restart, refresh | Persistent normalized image, original unchanged, metadata and credit retained |
| V49 | Verify saved image and remove explicit copy | Full SHA-256 check; only selected vault asset removed |
| V50 | Oversize/invalid image, low storage, cancellation | Reject safely; no published partial record |
| V51 | Upgrade with legacy footage/projects/keys plus vault | Existing data intact; new vault independent |
| V52 | Library navigation, small screen, themes | Readable controls, no remote import enabled |

All 52 manual rows NOT RUN. Physical device and live provider evidence pending.

| ID | Additional B060 workflow | Expected |
|---|---|---|
| V53 | Openverse eligible Commons item, check source, review, import | Exact original and matching license, validated normalized image and source credit |
| V54 | Non-Commons, unsupported license/name, missing artist or changed metadata | Block direct import; manual review remains |
| V55 | Cancel original download, wrong MIME/size/hash, low space | No partial published asset; source policy unchanged |
| V56 | Reopen v1 and v2 vault records, verify digest, copy attribution | Local records preserved; persistent source credit and license |

All 56 manual scenarios NOT RUN. Live source and physical device acceptance pending.

| ID | Additional B061 workflow | Expected |
|---|---|---|
| V57 | Attach local and reviewed Commons images to video scenes | Verified vault identity; image duration 1–30 seconds; video trim retained |
| V58 | Reorder mixed scenes, restart, duplicate and backup/restore | Correct ordering and durations; v1 projects unchanged; missing images require relink |
| V59 | Remove linked image then unlink all projects and retry | Removal blocked while referenced; original unaffected |
| V60 | Render mixed and image-only projects, 24/30 FPS caps, fit/crop | MP4 geometry/timing verified; no synthetic source; review actual encoder output |
| V61 | Rendered combined preview, voice/music, cancellation, credit report | Mixed visual output and source provenance; no partial output; no unmuted or dissolve image workflow |

All 61 manual scenarios NOT RUN. Live/device acceptance pending.

| ID | Additional B062 workflow | Expected |
|---|---|---|
| V62 | Six-tab bottom navigation and rail, narrow screen, font scaling | Search accessible, old five destinations preserved, no overlap or clipping |
| V63 | Authorized HTTPS MP4 and WebM direct URL, static same-origin HTML5 page with two videos | Bounded discovery, selection, native playback without webpage UI |
| V64 | Private DNS, disallowed platform, query token, redirects, active markup, cross-origin media | Reject before unsupported media retrieval; no credentials or ad/DRM bypass |
| V65 | Play, seek, speed, expanded view, app background, switch tab | Pause/release lifecycle; bounded network; no app ads, stream ads retained |
| V66 | Download authorized original, cancel, low storage, MIME/size mismatch, source credits | No published partial private copy; validated file; SAF save and cleanup |
| V67 | Trim sliders/numeric range, crop, resize, rotate/mirror, quality, mute, save MP4 and credits | Verified local input, existing encoder validation and user review; original unchanged |
| V68 | Upgrade from B061, provider search/downloads, mixed timeline, Studio audio | Existing signed data and flows unchanged; no synthetic provider record |

All 68 manual scenarios NOT RUN. Live network and Android device acceptance remain pending.

| ID | Additional B063 workflow | Expected |
|---|---|---|
| V69 | User-owned static HTML5 page with title/style and literal same-origin MP4/WebM | Discover permitted source; ignore CSS/title markup and do not fetch stylesheet resources |
| V70 | Active or embedded player, malformed raw text, cross-origin/manifest | Safe unsupported reason, no extraction or fallback |
| V71 | HTTP 403/404/redirect, wrong media MIME, unknown/oversized file, mixed valid/invalid sources | Specific sanitized diagnostic; retain eligible candidates |
| V72 | Cancel discovery and retry on authorized source; upgrade from B062 | UI responsive, old editor and project data unaffected |

All 72 manual scenarios NOT RUN. Device and live source testing pending.

| ID | Additional B064 workflow | Expected |
|---|---|---|
| V73 | Authorized user-owned seekable progressive video; remote trim IN/OUT | Native seek/mark, 1–300s, selected duration tolerance verified |
| V74 | Server ignores nonzero Range, inconsistent Content-Range, insufficient read budget | Fail without automatic full-file download |
| V75 | Cancel export, low space, codec error, switch tab | Temporary output cleanup, no invalid clip published |
| V76 | Save selected MP4, preview, edit and credits, full original download separately | Distinct source/output byte length, MIME and SHA-256; actual selected duration and provenance |
| V77 | Upgrade B063, legacy stock and Studio paths | Existing data and behavior unchanged |

All 77 manual scenarios NOT RUN. No live device or specific third-party page validation.

| ID | Additional B065 workflow | Expected |
|---|---|---|
| V78 | User-owned HTTPS dynamic page advertises valid manifest with same-origin MP4/WebM | List declared candidates after real MIME/size probes; native playback and eligible tools |
| V79 | Missing/duplicate/invalid declaration, permission false, mismatched page, token or external host | Reject manifest; no hidden-resource extraction fallback |
| V80 | Valid declared media with range support; cancel probe or remote trim; save clip and edit | Existing range and storage checks retained; no full-file fallback |
| V81 | Upgrade B064 and repeat static/direct sources | Existing features and data preserved |

All 81 manual scenarios NOT RUN. No live publisher/device acceptance or specific third-party page validation.

| ID | Additional B066 workflow | Expected |
|---|---|---|
| V82 | Open authorized dynamic page in browser, return to Search | Official browser handles playback; no injected code or session extraction |
| V83 | Share eligible URL on cold start and while app running | Confirm before replacing Search; prefill only; authorization initially unchecked |
| V84 | Share invalid text, multiple URLs, credentials, tokens or unsafe scheme; cancel valid share | No import or automatic request; existing workspace stays |
| V85 | Accept a new link while temporary Search operation exists | Explicit confirmation; normal Search disposal and cleanup; no persistent project deletion |
| V86 | Rotate, process recreation, cancel chooser, no browser, legacy tabs | No persisted share history; no replay after restoration; existing workflow retained |

All 86 manual scenarios NOT RUN. No live browser or device verification.

| ID | Additional B067 workflow | Expected |
|---|---|---|
| V87 | Authorized direct HTTPS single-rendition TS VOD playlist | Validate all routes; play natively and seek where supported |
| V88 | Master/live/key/interstitial/unknown tags, external hosts, tokens, oversized playlist | Reject entire playlist, no filtering |
| V89 | Redirect, invalid TS MIME, missing length, too-large segment, read budget | Playback error, no fallback extraction |
| V90 | Background, close, switch tabs, reopen, repeat progressive tools | Pause and release; no full stream copy; existing tools unaffected |

All 90 manual scenarios NOT RUN. No device, fixture server or third-party page test.

| ID | Additional B068 workflow | Expected |
|---|---|---|
| V91 | Export authorized supported TS VOD 1–600 seconds | MP4 prepared only after all distinct segment routes fully read, valid output duration, video probe, size and hash |
| V92 | Invalid segment, network failure, incomplete coverage, output too large, low space or cancel | No prepared output, no automatic fallback, private temporary file cleanup |
| V93 | Save converted MP4 and credits; preview and crop/trim in editor | Converted output hash and source playlist attribution; no fake original-file digest |
| V94 | Longer VOD; switch tabs; upgrade and use progressive download/trim | HLS playback retained, export disabled above 600s; local sessions cleaned; existing workflows preserved |

All 94 manual scenarios NOT RUN. No real device or fixture server validation.

| ID | Additional B069 workflow | Expected |
|---|---|---|
| V95 | Authorized multi-segment TS VOD; mark IN/OUT and export short interval | Contiguous clip, validated duration, distinct route count below total and SHA-256; original playlist unchanged |
| V96 | Full-duration or invalid marks, single route, nonseekable timeline or duration mismatch | Range unavailable or validation fails |
| V97 | Prefetch would request every route, read budget, codec failure, cancellation or low storage | No prepared output; no automatic full fallback; private cleanup |
| V98 | Save clip and credits, open editor, discard; repeat B068 full export and MP4 workflows | Correct range provenance and distinct output file; existing full export remains separate |

All 98 manual scenarios NOT RUN. No real device or live source acceptance.

| ID | Additional B070 workflow | Expected |
|---|---|---|
| V99 | Authorized prepared local video; choose 0.25x, 0.5x, 1x, 2x, 4x, render | Correct adjusted duration, geometry, audio presence, saveable MP4; compare visible A/V markers at start/middle/end |
| V100 | Silent and muted source, trim + speed + crop/rotate/compression | No unexpected audio track, expected adjusted duration and geometry |
| V101 | Invalid duration, cancel, encoder failure, insufficient storage | No invalid result published; adjust range/rate and retry |
| V102 | Preview before/after render; save credits and MP4; regress Studio/Library and HLS prepared inputs | Preview uses selected speed only before rendering; output played at 1x, credits retain rate, existing workflows unchanged |

All 102 manual scenarios NOT RUN. No real device, encoder or A/V sync verification.

| ID | Additional B071 workflow | Expected |
|---|---|---|
| V103 | Open authorized dynamic public page; use inline official video controls, back and reload | Source WebView stays in app, source ads/player retained, no forced external browser |
| V104 | Runtime publisher inserts explicit meta declaration; check and accept handoff | Page-bound manifest, authorization unchecked, native independent probe only after Find video |
| V105 | Missing/malformed/mismatched marker or header, token, cross-origin endpoint, canceled handoff | No extraction or automatic media request; native guard remains intact |
| V106 | Popup, SSL error, permission/file chooser, unsupported navigation, renderer death | Deny sensitive operations and show appropriate failure; no SSL override |
| V107 | Leave tab, background/reopen, upgrade and use legacy Share/native HLS/progressive/editor | Browser lifecycle release, no session credentials forwarded, persistent projects unchanged |

All 107 manual scenarios NOT RUN. No real device or live source acceptance.

| ID | Additional B072 workflow | Expected |
|---|---|---|
| V108 | Direct authorized static SegmentList MPD, single H.264 video, optional AAC audio | Native playback, seek and full MP4 export within limits; audio presence matches source |
| V109 | ContentProtection, live, templates, external routes, DTD, unknown syntax or invalid lengths | Reject manifest or fail playback/export; no hidden fallback |
| V110 | Cancel DASH export, missing resource, codec error, save/credits and edit | No invalid prepared output; cleanup; verified source provenance |
| V111 | Browser analytics switch, reload and third-party cookie checks | Selected analytics GET subresources blocked only when enabled; count only, no stored request URLs/credentials |
| V112 | Regress B071 source browser and progressive/HLS/Studio workflows | Existing behavior preserved except explicit privacy controls; no source ad guarantee |

All 112 manual scenarios NOT RUN. No real device or live source acceptance.

| ID | Additional B073 workflow | Expected |
|---|---|---|
| V113 | Verified single AAC/Opus audio track, selected source interval | Audio-only AAC M4A, duration/track/size/hash validation; save and credits |
| V114 | Verified source containing one MP3 audio track, full duration <=600s | Lossless raw MP3 access unit copy, valid audio-only MP3; no fake format conversion |
| V115 | Silent or ambiguous multi-audio source, invalid range, encrypted MP3, cancellation or storage error | No valid result published; MP3 disabled on non-MP3 sources; cleanup |
| V116 | Return to editor, save audio, repeat B070 speed and progressive/HLS/DASH export | Source unchanged, separate audio session, existing workflows retained |

All 116 manual scenarios NOT RUN. No real device or codec validation.

| ID | Additional B074 workflow | Expected |
|---|---|---|
| V117 | Apply each color preset to verified prepared local clip; reset | Live preview changes and reset returns neutral settings |
| V118 | Adjust brightness/contrast/saturation at extremes; combine with crop, rotation, trim and speed | Valid MP4 with selected color settings and expected output duration/geometry; inspect actual rendered frames and audio sync |
| V119 | Render failure, cancellation, insufficient storage; save credits and preview final output | No invalid result; cleanup; no duplicate filter on final preview; actual settings recorded |
| V120 | Regress neutral URL editor, audio extraction, Library/Studio and HLS/DASH prepared clips | Existing behavior retained; no filter applied by default; source unchanged |

All 120 manual scenarios NOT RUN. No real device, GPU or rendered color verification.

| ID | Additional B075 workflow | Expected |
|---|---|---|
| V121 | System picker: compatible WebM VP8/VP9 + Opus, MKV AVC/AAC, and 188-byte TS AVC/AAC fixture | Private source copy, independently validated metadata, playable H.264/AAC MP4 preserving duration/display geometry and audio presence |
| V122 | Renamed unrelated file, malformed EBML, TS sync failure, unsupported codec, DRM or multiple video/audio tracks | Reject or fail conversion without publishing invalid output |
| V123 | Oversize input/output, duration or resolution limit, low storage, cancel and leave workspace | No invalid result; bounded temporary copy and cleanup; original untouched |
| V124 | Save converted MP4 and provenance; open speed/filter/audio editor; return and choose another source | Output hash rechecked before save, prior session cleaned; no source mutation |
| V125 | Regress direct progressive, HLS, DASH, B073 audio extraction, B074 filters and existing Studio/Library | Previous workflows preserved; no additional permission or signing changes |

All 125 manual scenarios NOT RUN. No real device, codec or fixture playback validation.
