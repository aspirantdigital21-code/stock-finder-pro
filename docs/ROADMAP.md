# Development roadmap — B022 onward

Integration: develop. Production: main only after explicit release approval. All numbered builds remain development previews until device acceptance; do not skip a failed gate. B021 mobile acceptance was reported by the tester; B022 source is implemented, CI and device acceptance must be recorded separately.

| Build | Scope | Acceptance gate |
|---|---|---|
| B022 | Local compression, bitrate presets/custom target, actual output metrics | CI, same-source Auto/Small/High, custom limits, output probe/playback, source preservation, Studio regression |
| B023 | Search and navigation reliability checkpoint (B022 device feedback); advanced single-clip editing deferred | Existing cache preserved, new search past 128 entries, smooth Library/Transfers switching and Explore scrolling, compression regression, device acceptance |
| B024 | Deferred advanced single-clip editing + multi-clip/local audio + cache follow-up | Rotation/mirror/custom geometry, ordered trim/merge, loop/trim replacement audio, cancellation, credit retention, verify installed version and repeat searches |
| B025 | Compact local editor + visual-intent matching improvements | Section navigation, result-only export, required subject/action/context evidence, duration and weak-match review, no external AI API |
| B026 | Live editor preview + storage and project hardening | Responsive inline playback, validated metadata backup/import copies, storage overview, safe references and expired-cache cleanup; media-byte backup/legacy migration separate |
| B027 | Premium responsive UI / Settings | Sectioned settings, compact providers, theme tiles, storage dashboard, adaptive navigation and wide layouts, large text and device regression |
| B028 | Performance and resilience | Shared image/HTTP resources, lifecycle polling, bounded failed-thumbnail retries, download I/O, repeated-cursor handling; real-device memory/storage/network profiling pending |
| B029 | Regression and release readiness | Automated media/backup regression, artifact identity/signing checks, real-device test matrix, migration and update without uninstall; device results pending |
| B030 | Pexels creative integration candidate and release preparation | Three-provider creative workflows, no standalone Pexels export, attribution, provider approval, signed CI, device acceptance and explicit release approval |

Pexels is separately policy-gated, only for permitted creative workflows; no competing stock service or automatic bulk collection. Wikimedia/Pixabay rules and credit retention remain mandatory. No external AI integration. Preserve existing API keys, downloads, projects, app ID and signing.

B023 design: keep existing B022 compression path and shared Studio renderer defaults. Add independent local editing transforms only after verifying Media3 1.5.1 effect APIs and ordering; test output dimensions and rotated source metadata. Default all new options to no change. Do not claim arbitrary codec conversion or frame-exact editing. Device testing is required before integration of the next numbered build.

CI artifacts derive version and build number from the signed APK rather than hardcoded historical values.

## Phase 2 — Advanced Creative Studio (approved order)

| Build | Scope | Acceptance gate |
|---|---|---|
| B033 | Voiceover & narration | Import/record, preview, zero-start sync, no loop, duration and output validation, permission/lifecycle tests |
| B034 | Advanced audio mixer | Independent source/voice/music levels, per-item fades, optional music repeat, headroom, output audio/duration verification and real-device mixing tests |
| B035 | Visual timeline editor | Thumbnail filmstrip, drag/accessible reorder, timing and source trim, verified local playlist/scrub, lifecycle and responsive device testing |
| B036 | Transitions & effects | Dip-to-black, intro/outro, zoom, color and timing tests; true overlapping cross-dissolve remains open pending a compositor implementation |
| B037 | Text & subtitles | Script-derived cue timing, burned captions, opening title, style/placement, rendered-range SRT and device visual validation |
| B038 | Intelligent footage matching | Context-aware metadata ranking, exact identity reuse warning, evidence cards, off-main ranking and device review |
| B039 | Professional export engine | AVC/HEVC, 4K capability, FPS cap (not interpolation), bitrate presets, storage estimates, output codec/geometry/duration/audio validation and real-device tests |
| B040 | Internal release candidate | Stale-session cleanup, CI test evidence, architecture/security review, consolidated device acceptance; public release blocked on device results, profiling, provider approval and explicit authorization |

Premium adaptive UI, official version-matched API references, tests, documentation and signed CI required at every stage. B031/B032 were targeted post-B030 corrections. B032 CI passed; full device regression still outstanding. Phase 2 source work does not waive release gates.

## Phase 3 — Professional Polish & Finalization (proposed sequence)

B041: persistent creative settings (project metadata). Proposed subsequent work: durable project audio assets with explicit ownership and cleanup, synchronized preview, true cross-dissolve, targeted architecture/UI/performance refinement, and consolidated release validation. Sequence beyond B041 is proposed, not a public release commitment. B040 CI passed; its device and policy gates remain open.

B042: persistent project audio attachments and reference-safe duplicate/delete operations. B041 CI passed. Next proposed B043 synchronized preview; B044 true cross-dissolve, B045 UI refinement, B046 architecture/performance, B047 release validation. Device acceptance and provider approval remain open.

B043: synchronized on-demand proxy preview (not live real-time composition); B042 CI passed. True overlapping dissolve, premium UI refinement, performance and release validation remain proposed. Live multi-track editing preview remains open.

B044: experimental true moving-video cross-dissolve via pairwise composition, shortened timeline and effective cue timing; original source audio muted, up to 1080p. B043 CI passed. Device verification remains open. B045 premium UI refinement next.

B045: premium shared design tokens and adaptive workspace chrome, Studio tool navigation, readiness/timeline summaries and candidate cards. B044 CI passed. B046 architecture/performance next; actual visual/accessibility checks remain open.

B046: focused render pipeline and source inspection refactor, fewer redundant media probes and sort operations, caption lookup optimization. B045 CI passed. B047 final release validation next; device, performance, security and provider gates remain open.

B047: internal validation candidate, source manifest/APK permission guard, dependency inventory and consolidated device acceptance. B046 CI passed. Public release blocked on device results, security and policy review and explicit authorization.

## Phase 4 — Universal Multimedia Creative Studio (proposed)

B048: provider/asset architecture and license policy foundation; B049 NASA and NASA SVS; B050 Internet Archive/Prelinger; B051 Openverse images; B052 image-to-video; B053 Openverse audio and Citizen DJ; B054 Europeana and Library of Congress; B055 Coverr only with applicable integration permission; B056 asset library and matching; B057 regression. Each integration requires official API, rights and redistribution review, supported media capability, bounded networking, provenance, tests and CI. Unknown/restricted rights fail closed. These are proposals, not completed integrations. No promise of copyright-claim-free output.

B048: shared typed provider adapter contract and active video routing, in-memory video/image/audio asset model, conservative license assessment and optional strict Explore filter. Existing legacy export workflow remains unchanged; new media integration must enforce fail-closed policy before being enabled. B047 CI passed. B049 NASA + NASA SVS next, subject to official API and item-level rights review.

B049: NASA Library and NASA SVS key-free catalog discovery/source review. No automatic rights clearance, download or Studio ingestion: catalog metadata does not establish item-level permissions. Direct creative integration remains a follow-up after a rights-evidence and safe-media retrieval design. B048 CI passed. B050 Internet Archive/Prelinger next subject to rights review.

B050: Internet Archive/Prelinger key-free movie catalog search and on-demand item rights metadata refresh. Source review only; no media download, preview or Studio ingestion. B049 CI passed. B051 Openverse images next; direct NASA/Archive creative integration remains open pending safe retrieval and rights evidence.

B051: Openverse image discovery, anonymous search, conservative CC metadata filtering, bounded thumbnail gallery and attribution copy. B050 CI passed. B052 image-to-video and safe full-image import next. NASA/Archive direct ingestion and all device gates remain open.

B052: local image-to-video editor with bounded user-selected image import, motion, slideshow order, export validation and credits. B051 CI passed. No direct remote full-image retrieval or mixed Studio image/video timeline yet. B053 Openverse audio + Citizen DJ next subject to API/rights review.

B053: Openverse audio search and item metadata review; Citizen DJ curated official collection links, no undocumented API. Copy attribution and manually import a rights-reviewed individual local file in existing mixer. No remote streaming, automatic download or integrated source-linked audio attribution. B052 CI passed. B054 Europeana + Library of Congress next.

B054: Europeana and Library of Congress cultural media discovery, encrypted user-supplied Europeana access key (header authentication), category/rights filtering and source reference review. B053 CI passed. B055 Coverr remains conditional on applicable permission; no service approval inferred. Direct creative ingestion and device/public release gates remain open.

B055: Coverr deferred, latest license allows editors but prohibits competing stock libraries; stock-finder use requires clarification. Implemented inactive approval information and compact source directory, not a functional Coverr provider. B054 CI passed. B056 universal asset library next; no Coverr activation without applicable approval.

B056: unified saved catalog reference library and combined discovery search with metadata matching. B055 CI passed. No media bytes or automatic creative eligibility; existing video download library preserved. B057 complete regression validation next.

B057: Phase 4 internal regression candidate. B056 CI passed; new mandatory critical JVM suite verification, incremental combined discovery and expanded acceptance evidence. Phase 4 implementation milestones reached with explicit deviations: Coverr inactive, new providers discovery-only, Citizen DJ external collections, local still-image rendering, metadata reference library (not universal media storage). Device/live API/security/performance and public distribution gates remain open. Further development should prioritize real-device acceptance and safe source-specific media ingestion before new providers. No subsequent numbered roadmap approved.

## Phase 5 — Creative integration
B058 reliability checkpoint (authorized next build): explicit sample checks, safe diagnostic evidence, combined search timing and thumbnail failure visibility. B057 CI success verified, physical device and live endpoint evidence still pending. Proposed subsequent order: B059 secure ingestion foundation; B060 rights-reviewed images; B061 mixed timeline; B062 audio; B063 NASA/SVS; B064 Archive/Prelinger; B065 heritage; B066 multi-track polish; B067 hardening. Each requires its own approval and gate; no public release or automatic eligibility.

B059: B058 CI passed. Secure local media foundation implemented as a separate persistent image vault with explicit local import, provenance, checksum and quota controls. Remote transport remains gated; no new provider media download. B060 next, subject to source-specific permission and retrieval verification. Mixed timeline ownership and migration are B061 scope. B059 device/CI evidence separate.

B060: B059 CI success verified. Narrow original Commons image import from Openverse with explicit source review and persistent attribution; other source hosts remain discovery-only. Live/device acceptance pending. B061 mixed timeline next, subject to ownership protection and migration design.

B061: corrected B060 CI passed. Mixed Studio image/video timeline, persistent refs, ownership guard and Media3 still export implemented. Device encoder/render proof pending; original audio mute, no image cross-dissolve, and rendered combined preview rather than live mixed playlist are explicit limits. B062 rights-reviewed audio next after CI pass.

## User-directed B062 scope change
Corrected B061 CI 47318685550 passed. B062 becomes URL Search workspace foundation instead of the previously proposed rights-reviewed audio ingestion. The audio/provider roadmap remains deferred, not removed. B062 covers direct authorized progressive MP4/WebM, static same-origin pages, native playback, individual download and local edits. Next work should validate live/device behavior and consider additional permitted source-specific adapters and tools (audio/frame extraction, effects, Studio linking) only after B062 CI passes. HLS/DASH, embeds, restricted platform extraction and any ad/DRM bypass are not enabled. No blanket ad-free guarantee.

B063: B062 CI 47491349849 passed. Generic authorized static HTML compatibility and actionable diagnostics; no site-specific extraction, cross-origin media, HLS/DASH, login, DRM or ad bypass. Next priority device acceptance and user-owned source fixtures; additional source routes require review.

B064: B063 CI 47492482834 passed. Implemented native selected-range export on already permitted progressive sources without a complete original file. User's example embedded webpage remains unverified and unsupported by current route policy. Do not promise a universal ad-free extraction engine. Next validate real authorized fixtures and Android codec/seek behavior; previously planned catalog/audio builds remain deferred.

B065: B064 CI 47495055721 passed. Publisher opt-in media handoff for authorized dynamic pages, retaining current native tools. Not general runtime media detection; the previously requested embedded webpage is still unverified and no site-specific support was added. No further claims of solving this example through successive generic builds. Device and publisher fixture validation remain pending.

B066: B065 CI 47496164860 passed. Added explicit official browser and Android share-link workflow; selected as the bounded alternative to arbitrary runtime sniffing and credential forwarding. Original user example remains unverified for official playback and unsupported for native extraction. Next B067 planned unencrypted, authorized direct HLS/DASH support (scope to be determined after implementation review); no universal site compatibility promise.

B067: B066 CI 47497872480 success. Direct authorized single-rendition unencrypted TS HLS VOD playback; HLS download/conversion deferred to B068 after device validation. DASH, adaptive/live/fMP4 not supported. Original embedded URL not newly supported.

B068: B067 CI 47499177969 success. Implemented bounded full VOD HLS MP4 export with existing editor/save integration. Full export duration capped at 10 minutes. Next B069 planned remote range improvements; live device playback/export still untested, dynamic webpage extraction unchanged. No automatic ad filtering or partial fallback.

B069: B068 CI 47499900147 success. Added bounded contiguous HLS range export without automatic full download fallback. Next planned B070 permanent speed export. Device tests remain pending; original third-party webpage detection unchanged.

B070: B069 CI 47501145917 success. URL editor constant speed export (0.25x–4x), output duration and audio presence validation. B071 planned audio extraction. Actual sync/codec/device verification pending; no arbitrary webpage compatibility change.

B071: B070 CI 47502523459 success. User deferred audio extraction; implemented in-app official source browser and explicit runtime publisher manifest handoff as bounded alternative to arbitrary sniffer/ad bypass. General native extraction of previous third-party page remains unresolved. Audio extraction and video effects remain deferred per user requirement until scope is agreed; no claim that requested B071 universal detection is complete.

B072: B071 CI 47503418762 success. Added narrow direct DASH SegmentList VOD playback/full export and browser analytics privacy. Requested universal media sniffer and ad bypass not implemented. Previous third-party webpage extraction remains unresolved; B073 audio extraction and B074 effects not started. Device validation pending.

B073: B072 CI 47504423652 success. Implemented selected-range M4A/AAC extraction and full existing MP3 track copy in URL editor; general MP3 transcoding not supported. User requested B074 video effects and B075 advanced local format conversion (WebM/MKV/TS to MP4); proceed sequentially only after previous CI succeeds. Device verification pending.

B074: B073 CI 47505337528 success. URL editor color presets and manual brightness/contrast/saturation with shared preview/export effects. B075 next: advanced local WebM/MKV/TS to MP4 conversion, subject to supported codecs and CI gate. Device verification pending.

B075: B074 CI 47506391017 success. Added local WebM/MKV/TS to MP4 conversion, bounded verified copy and editor integration. Device-dependent codec and metadata support; general MP3 transcoding, arbitrary webpage detection and ad-free extraction remain unresolved from earlier builds. Manual acceptance and CI pending. B073–B075 requested sequence now implemented within documented limitations.
