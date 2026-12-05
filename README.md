# StockFinder Pro
TechWadh Media Tools — Native Android Creative Media Studio.

**Status: B082 browser playback layout recovery, 0.82.0 (build 82).** This is a development preview of a native stock-footage client. Six tabs and persistent theme selection are implemented; live API diagnostics and encrypted credentials are added; Wikimedia/Pixabay discovery is added; online preview is added; verified individual transfers are added; offline library with local thumbnails, favourites and sorting is added; search follows provider cursors with bounded gallery windows; collection and migration tools, Studio narration, audio mixing, timeline, effects, subtitles, contextual matching and advanced export are implemented in development builds. Public release remains blocked on device acceptance and provider approval. The AutoJs6 RC1 is the migration reference. See docs/FEATURE_INVENTORY.md and docs/ARCHITECTURE.md.

## Build
JDK 17, Android SDK 35, build tools 35.0.0, Gradle 8.9. Run:
```sh
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
CI provisions the pinned Gradle distribution; wrapper binaries are not committed at this stage. GitHub Actions publishes the debug APK and SHA256SUMS.txt only after build, tests and lint succeed.

B001 used a temporary debug certificate. Subsequent trusted CI builds require the persistent development signing secrets; see docs/SIGNING.md. Pull requests run tests without signing secrets or APK distribution. Never put API keys or keystores in Git. Native app private storage is separate from AutoJs6.

Branch policy: develop for integration; main for verified releases. No production release until device acceptance and persistent signing are verified.


## B010
Explore starts fresh on a new Activity/ViewModel session. B010 initially allowed explicit search restoration; B012 replaced that with recent keywords. B010 introduced one private saved storyboard, editable scenes and manual footage matching from Wikimedia and Pixabay. Pexels integration and media editing remain pending.


## B011
Studio uses a local deterministic visual-intent engine, not an AI API. Scene search sends only editable search keywords to existing Wikimedia/Pixabay providers. Metadata ranking is advisory, not visual recognition. Two-column thumbnail gallery, collapsible scenes, provider/orientation/quality filters, bounded per-query pagination and optional weak results. Existing projects remain readable. B011 did not include Pexels or multiple project management; B012 added saved project management.

## B012
Fresh Explore and Studio sessions, recent search keywords, saved project manager, confirmed library deletion and transfer visibility controls. See docs/B012_WORKSPACE.md.

## B015
Local scene timeline, timing validation, reorder, JSON editing plan and SRT subtitles. No movie rendering. See docs/B015_TIMELINE.md.

## B016
- Timeline opens a compact viewport with horizontally scrolling scene chips. Timing recovery automatically checks missing duration from verified local files or provider lookup; failed scenes remain unknown. Empty export guarded.
- Studio renders a selected storyboard using existing downloaded MP4/WebM renditions only. Download individual clips through existing confirmation. Recheck actual local duration and video track; no automatic downloads.
- AndroidX Media3 Transformer 1.5.1; H.264 MP4, AAC when keeping audio, mute by default. Fixed 16:9, 9:16 or 1:1, 480/720/1080 short edge, Fit or center Fill/crop. Scene trim and order come from timeline.
See docs/B016_RENDER.md.

## B021–B022
Standalone local editor and compression controls: see docs/B021_LOCAL_EDITOR.md and docs/B022_COMPRESSION.md. Development preview; device verification required.

Current development sequence and acceptance gates: [docs/ROADMAP.md](docs/ROADMAP.md).

## B023 reliability checkpoint
Larger bounded Pixabay response cache; shared transfer/library snapshot, lazy lists and retained Explore thumbnail loader. B022 device feedback identified the need for these fixes before advanced editing. CI and real-device acceptance required. See docs/B023_RELIABILITY.md.

## B024
Local rotate/mirror, bounded custom geometry, ordered multi-clip merge and optional user-selected replacement audio; no fixed Pixabay entry/aggregate capacity. Version shown in portrait workspace headers. Device acceptance outstanding; see docs/B024_LOCAL_MERGE.md.

## B025
Compact sectioned local editors, dedicated result/export screen, stricter scene evidence and duration gating; no external AI. See docs/B025_EDITOR_MATCHING.md. Device verification required.

## B026
Inline local video effects preview, portable project metadata backup/import copies, storage overview and expired Pixabay cache cleanup. See docs/B026_PREVIEW_BACKUP.md. CI and mobile acceptance required.

## B027
Sectioned Settings, theme preview tiles, compact provider actions, storage dashboard, adaptive navigation rail and bounded wide-screen content. See docs/B027_RESPONSIVE_UI.md. CI and device acceptance required.

## B028
Shared Studio/Explore thumbnail loader and HTTP connection pools, lifecycle-aware playback polling, bounded failed-thumbnail retries, off-main batch ranking, atomic response-cache completion and less frequent download storage checks. See docs/B028_PERFORMANCE.md. Device profiling pending.

## B029
Media marker size validation, full-project-slot draft backup, preview end-state recovery, regression tests and signed artifact release gates. See docs/B029_REGRESSION.md. Real-device acceptance remains pending; not a production release.

## B030 — integration candidate
Pexels creative footage discovery, preview, private assets, editing and Studio scene use. Original Pexels export disabled. Provider approval and device regression remain pending; this is not a final production release. See docs/B030_PEXELS.md.

## B031
Correct Pexels video-by-ID endpoint to `/v1/videos/videos/{id}`; regression test for exact URL and invalid IDs. Existing saved project references are retained. CI and live mixed-provider rendering acceptance pending.

## B032
Accept bounded encoder timestamp variance (200 ms for ranges >=3 s, otherwise 150 ms). Report accepted timing difference and final actual vs planned duration. Retain final timeline validation. See docs/B032_SEGMENT_TIMING.md.

## B033 — Phase 2
Foreground microphone recording, local audio import, listen/remove/replace, timeline duration comparison and non-looping narration in Studio export. See docs/B033_NARRATION.md and docs/ROADMAP.md. Device acceptance pending.

## B034
Studio original/voice/music tracks, per-item volume and fades, optional music repeat, conservative gain headroom and final mixed preview. See docs/B034_AUDIO_MIXER.md. CI/device acceptance pending.

## B035
Visual scene filmstrip, long-press drag and accessible move actions, selected scene timing/visual trim, local clipped playlist playback and scrub. Separate timeline UI, gesture/seek policy and playback files. See docs/B035_VISUAL_TIMELINE.md. CI and device testing pending.

## B036
Duration-preserving dip-to-black and intro/outro fades, animated centered zoom, color adjustment/presets, separate effect settings/policy/panel/Media3 adapter. True overlapping dissolve remains an open item. See docs/B036_VISUAL_EFFECTS.md. CI and device acceptance pending.

## B037
Script-derived timed caption chunks, configurable burned-in subtitles, opening title overlay, native text rasterizer, text layout sample and rendered-range SRT export. Separate caption policy, UI, overlay engine and render section navigation. See docs/B037_TEXT_SUBTITLES.md. CI and device testing pending.

## B038
Context-aware metadata ranking, expanded local vocabulary, evidence cards, unused eligible footage first and explicit reuse confirmation, off-main active ranking. See docs/B038_CONTEXT_MATCHING.md. CI/device testing pending.

## B039
Device-advertised AVC/HEVC surface encoder checks, 480–2160p output, FPS caps, custom bitrate and presets, estimated storage budget and actual output codec/statistics. See docs/B039_EXPORT.md. CI/device acceptance pending.

## B040 — Internal release candidate
Startup stale editor-session cleanup, clearer Settings release status and measured CI test counts in artifact reports. See docs/B040_RELEASE_READINESS.md and docs/B040_DEVICE_ACCEPTANCE.md. Development-signed APK only; no main merge, public release or production signing change.

## B041
Per-project creative settings, save/reset controls and portable backup compatibility. Audio media remains session-only. See docs/B041_CREATIVE_SETTINGS.md. Internal candidate; CI and mobile acceptance pending.

## B042
Saved project narration/music attachments, atomic private audio index, safe shared immutable blobs across project duplicates, storage accounting and restore diagnostics. JSON backups exclude audio. See docs/B042_PROJECT_AUDIO.md. Internal development build; CI and device acceptance pending.

## B043
On-demand private 480p AVC/AAC combined preview with the existing audio mixer, effects, captions and timing. Uses already-ready ranges, no additional download, no preview export action, separate final output. Not instant live composition playback. See docs/B043_COMBINED_PREVIEW.md. CI/device acceptance pending.

## B044
Pairwise two-video cross-dissolve compositor, overlap schedule, effective caption/SRT timing and explicit original-audio mute / 1080p limit. Experimental, device verification pending. See docs/B044_CROSS_DISSOLVE.md.

## B045
Shared typography, shape and spacing tokens, refined theme surface tiers, modular workspace header/bottom navigation, Studio readiness summary, auto-revealing tool tabs, timeline metrics, styled matching cards and compact-height panels. See docs/B045_PREMIUM_UI.md. Internal build; CI and device visual acceptance pending.

## B046
Immutable render requests, extracted source planner, pipeline, attribution report and range UI, single validated output probe, project-filtered local verification, precomputed reuse sort flags and binary caption lookup. No measured device speed claim. See docs/B046_ARCHITECTURE_PERFORMANCE.md. CI/device verification pending.

## B047
Internal validation candidate: automated source manifest/APK permission guard, runtime dependency inventory, expanded device acceptance checklist and checksum-protected validation evidence. No public release approval. See docs/B047_RELEASE_VALIDATION.md. Phase 4 proposed source integrations are documented separately and not enabled yet.

## B048
Typed media model and shared video provider adapter registry, conservative item-level rights assessment and opt-in strict open-rights Explore filter. Existing video workflows and persisted formats retained. New sources, image/audio search and universal asset storage are not enabled. See docs/B048_UNIVERSAL_ASSETS.md.

## B049
Key-free NASA Image & Video Library and NASA SVS API catalog search in Explore > Space & Earth collections. Source review and official browser access; no unverified media download or Studio export. See docs/B049_NASA_CATALOGS.md. CI and real endpoint/device acceptance pending.

## B050
Internet Archive and Prelinger movie search, explicit item metadata refresh, uploader license/rights information, validated source links and conservative review-only boundary. No direct media ingestion. See docs/B050_ARCHIVE_CATALOG.md. CI/device verification pending.

## B051
Anonymous Openverse image search with CC0/CC BY default, matching official license metadata, bounded thumbnail transport, gallery, attribution copy and official item review. Full image import and composition pending. See docs/B051_OPENVERSE_IMAGES.md.

## B052
Library > Image to video: local JPEG/PNG/WebP import, up to eight ordered stills, individual duration, fit/crop, aspect ratio, zoom and fades, validated silent AVC MP4 preview/save and user attribution report. Direct remote image ingestion and mixed Studio timeline remain pending. See docs/B052_IMAGE_VIDEO.md.

## B053
Openverse audio API search with license and category filters, metadata refresh, attribution copy, official source listening, and curated Citizen DJ collection links. Existing Studio local audio import path retained. Shared Openverse license metadata parser. See docs/B053_AUDIO_DISCOVERY.md.

## B054
Europeana and Library of Congress image/video/audio catalog search, Europeana encrypted personal-key setup and connection check, rights metadata and source reference copy. Discovery only; direct media ingestion pending. See docs/B054_HERITAGE_CATALOGS.md.

## B055
Coverr license reviewed 2026-12-03; integration remains inactive pending explicit use-case confirmation. Compact Explore media source directory groups existing workflows, discovery catalogs, external collection links and approval-required sources. Settings exposes official Coverr requirements. No Coverr network adapter or credentials. See docs/B055_COVERR_APPROVAL.md.

## B056
Combined first-page discovery by media kind, saved catalog references in Library, local multilingual metadata matching and per-source results. No remote media transfer or automatic Studio selection. See docs/B056_ASSET_LIBRARY.md.

## B057
Incremental combined-search results retained on cancellation, unmatched catalog records visible with explicit relevance warning, cross-feature regression tests and mandatory JVM suite evidence. Expanded device acceptance matrix and phase validation included in checksummed APK artifacts. No public release approval. See docs/B057_PHASE4_VALIDATION.md.

## B058
Settings > Providers > Discovery diagnostics: individual sample checks for eight discovery lanes, bounded status/timing, session-only copyable summary, cancellation, and explicit missing/unreadable Europeana key. Combined search adds per-lane elapsed time and fixed error categories; Openverse gallery labels unavailable previews. Existing security and media eligibility unchanged. See docs/B058_CATALOG_DIAGNOSTICS.md. CI/device/live endpoint validation separate.

## B059
Library > Media vault: persistent private normalized local images with UUID identity, user-supplied credits, atomic publication, bounded storage, on-demand SHA-256 verification and explicit removal. Separate from legacy downloads and project formats. Remote ingestion routes disabled; B060 is the next proposed provider-specific integration. See docs/B059_MEDIA_INGESTION.md.

## B060
Openverse image details > Creative import: narrow Wikimedia Commons original-source review and individual import into Media vault, source metadata and attribution persisted. No other original host enabled. See docs/B060_COMMONS_IMAGE_IMPORT.md.

## B061
Studio scene editor > Choose image from Media vault, or select video as before. Image scenes have 1–30s duration, filmstrip image tiles, verified UUID/hash references, project persistence and mixed MP4/combined preview through Media3 still inputs. Source audio mute required for image timelines; no image cross-dissolve or live mixed playlist yet. Saved-project links protect vault removal. Metadata backups do not contain media. See docs/B061_MIXED_TIMELINE.md.

## B062 — URL video workspace
New Search tab accepts user-authorized HTTPS direct MP4/WebM links or conservative static HTML5 video markup. Native player, playback speed and expanded view; explicit bounded private copy, save original and attribution, trim/crop/resize/rotate/mirror/compression and validated MP4 export. No app ads SDK, webpage WebView, stream-ad removal, DRM, login, signed URLs, arbitrary embedded platform extraction or history. Source-embedded ads remain. See docs/B062_URL_WORKSPACE.md. Previously planned audio ingestion is deferred at user request; existing Studio unchanged.

## B063
Static HTML5 detection accepts bounded inert title/style text without interpreting or fetching CSS, and reports specific safe failure reasons. Active/embedded players, redirects, external hosts, manifests and protected platforms remain unsupported. See docs/B063_URL_COMPATIBILITY.md.

## B064 — remote range trim
For eligible authorized direct progressive sources with confirmed byte-range support, Search adds a remote trim panel, native playback IN/OUT marks, bounded selected MP4 export, save selected clip and creative editor. No automatic full-file fallback, no embedded-player extraction, no new platform or ads bypass. See docs/B064_REMOTE_RANGE.md.

## B065
Search adds opt-in publisher media manifest discovery for dynamic pages, using existing native playback, full-file download, remote trim and editing for declared eligible MP4/WebM. This is not a runtime request sniffer; sites without the explicit handoff are not newly supported. See docs/B065_PUBLISHER_HANDOFF.md.

## B066 — browser share handoff
Search opens an eligible source page in the system browser for official playback. Android text/plain Share can import a single explicit authorized public URL into Search after confirmation; discovery, native playback, download and editing use existing checks. No automatic detection from browser traffic, no session capture or ad filtering. See docs/B066_BROWSER_HANDOFF.md.

## B067 — HLS VOD playback
Search supports authorized direct .m3u8 single-rendition MPEG-TS VOD native playback. See docs/B067_HLS_VOD.md. HLS download/edit, DASH, live, adaptive and arbitrary webpage extraction are not supported.

## B068 — HLS VOD MP4 export
Eligible B067 single-rendition TS VOD sources up to 10 minutes can be explicitly exported through Media3 Transformer as a private H.264/AAC MP4, validated, saved or opened in the existing creative editor. No full-file fallback, hidden extraction or segment filtering. See docs/B068_HLS_EXPORT.md. No native detection change for dynamic webpages.

## B069 — HLS remote trim
Eligible B067 HLS VOD streams with at least two distinct segment URLs now offer a native IN/OUT workflow for a contiguous 1–300 second clip. Media3 clipping uses the original validated playlist, with a 128 MiB export read budget and no full-stream fallback. See docs/B069_HLS_RANGE.md. Device verification pending; no change in dynamic webpage detection.

## B070 — permanent speed export
URL creative editor adds nine constant-speed presets from 0.25x to 4x, live playback preview, adjusted output duration and storage estimate, and speed-adjusted MP4 render with source audio retained or muted. Source and output each limited to 1–600 seconds. See docs/B070_SPEED_EXPORT.md. No dynamic webpage detection changes.

## B071 — in-app source browser
Search adds an inline WebView for eligible public pages, with normal source playback and a user-triggered runtime publisher declaration handoff. Native discovery and editing remain limited to explicit permitted sources. No hidden network sniffing, cookies/headers extraction, mandatory-ad skipping, DASH or universal page extraction. See docs/B071_SOURCE_BROWSER.md.

## B072 — DASH VOD and browser privacy
Adds a narrow direct static MPD SegmentList playback/full MP4 export profile, optional analytics-only request blocking and explicit denial of third-party WebView cookies. No arbitrary runtime media sniffer, ad-stream filtering or credential transfer. See docs/B072_DASH_PRIVACY.md. Audio extraction and effects deferred.

## B073 — audio extraction
URL creative editor adds audio-only M4A/AAC range export and lossless full MP3 track copy when the verified local source already contains a single MP3 track. No general MP3 encoder or AAC/Opus-to-MP3 conversion. See docs/B073_AUDIO_EXTRACTION.md.

## B074 — video effects and color filters
URL creative editor adds Original, Mono, Vivid, Soft, Cinema and Bright looks, manual brightness/contrast/saturation, live preview and permanent MP4 export. Compatible with existing speed, trim and geometry controls. See docs/B074_VIDEO_FILTERS.md. Device testing pending.

## B075 — advanced format conversion
Search > Local media tools > Format converter imports a system-picker WebM, MKV or 188-byte MPEG-TS source into a bounded private session and converts it to validated H.264 MP4 with AAC if audio is present. Save or open the existing creative editor. Device codec support required; see docs/B075_FORMAT_CONVERSION.md.

## B081 — persistent browser and separate transfers
Recovery from successful Run #97 (`e45137a`). Browser stays live across app tabs; browser clips save privately into source-specific groups under Transfers > Browser, with explicit export. See docs/B081_BROWSER_SESSION.md. Device acceptance pending.

## B082 — playback layout recovery
Restores the exact #97 native player source, removes offscreen placement/clipping, scopes retained Search back handling and preserves B081 Browser transfers. See docs/B082_PLAYBACK_RECOVERY.md. Device playback acceptance remains pending.
