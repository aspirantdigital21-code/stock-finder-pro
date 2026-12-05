# Phase 0: Migration inventory
Reference: StockFinderPro AutoJs6 v3.0.0-rc.1. Device screenshot confirms launch only; no full RC1 device verification. This inventory is a migration checklist, not a claim of implementation.

| Area | Required acceptance |
|---|---|
| Explore | Wikimedia + Pixabay, independent provider failures, round-robin expansion, filters, paging, stable ordering |
| Pexels | Live diagnostics; permitted scene-specific workflow only; explicit policy gate, source/creator links, no competing stock service or systematic bulk collection |
| Networking | Trusted HTTPS hosts, redirect credential isolation, separate cancellation, bounded retry and Retry-After/maxlag, actual request accounting |
| Cache | Pixabay 24-hour response cache; bounded thumbnails; live key tests bypass cache; credentials never in logs or exports |
| Downloads | Per-item state, queue persistence, safe staging, retry, conditional Range + strong ETag validation, size and media signature, compare Wikimedia original expected SHA-1, no bulk Pixabay/Pexels |
| Player | Online/offline, fullscreen, seekbar, retry, timeouts, codec failure, lifecycle cleanup |
| Library | Favourites, notes, tags, history, local thumbnails, credits, pagination, safe delete, backup/import validation |
| Studio | Hindi/Hinglish/English scene splitting, editable keywords/timing, user-approved clips, project persistence and export |
| Migration | Read old full/truncated hash folders and favourite identifiers; preserve files, validate checksums; storage access via user-selected folder; no access to AutoJs6 private keys |
| UI | Real bottom navigation, Material 3, readable type, compact filters, aspect-aware grid, accessible controls, no fake actions, no screenshot blocking |
| Editing | Trim/crop/resize/mute/compression/conversion/merge; future phase, engine and licenses to be assessed |
| Release | Stable application ID and signing, test reports, APK checksums, install/update on device |

No feature above is implemented in native build 1 except the basic launch screen. Legacy source archive still needs to be added to the repository separately after review for secrets.

## B062 URL Search
Implemented in development source: dedicated Search destination, authorized public HTTPS direct MP4/WebM and strict same-origin static HTML5 source discovery, native player, explicit temporary download, save original and source credits, local trim/crop/resize/rotate/mirror/compression and H.264 MP4 export. No ads SDK or webpage UI; embedded ads unmodified. No login, tokenized URL, cross-origin CDN, redirects, manifests, protected/embedded platforms, URL history, persistent video library or Studio link. Live/device verification pending.

B063 adds inert title/style markup compatibility and fixed URL failure diagnostics; existing Search tools unchanged. No complex player extraction or broader host policy.

B064: Search remote trim, Set IN/OUT, strict range response and duration validation, read budget, selected MP4 save and existing creative editor on prepared clip. Device/live validation pending. No new source extraction compatibility, HLS/DASH, Shizuku, Accessibility or bypass integration.

B065: optional publisher-declared manifest for dynamic pages, explicit direct media permission fields and candidate validation. Existing playback/download/range/edit tools reused. No general browser resource interception. CI/device evidence pending.

B066: Open source in browser; explicit Android share import (single public HTTPS URL), confirmation and separate authorization before discovery. No automatic runtime detection, network capture, cookie forwarding or source ad removal. Existing native pipeline unchanged. Device validation pending.

B067: direct HLS VOD playback, validated immutable playlist snapshot, bounded segment requests, native PlayerView. No HLS download/trim, DASH, master/live, DRM, runtime webpage sniffing or source ad removal. CI/device pending.

B068: Full eligible HLS VOD MP4 export, download progress/cancel, output verification, save/credits and local editor. Up to 10 minutes, 512 MiB response reads, 256 MiB output, 20-minute timeout. No HLS remote trim, adaptive/live/DASH or new webpage detection. Device validation pending.

B069: HLS remote IN/OUT trim, 1–300 second clip, strict partial route coverage, 128 MiB export read cap, local MP4 save and edit. No playlist rewriting or automatic full fallback. Preview may separately read data. Device validation pending.

B070: permanent constant speed export in URL creative editor, nine presets, adjusted duration/size estimate, live preview, retained audio or mute, speed provenance. Local inputs only, 1–600s source and output. No variable speed curves, global Studio speed, or runtime extraction. Device validation pending.

B071: In-app WebView source panel, back/reload, explicit runtime publisher declaration and confirmed native handoff, popup window and sensitive capability denial. No generic sniffer, credential capture, source ad-blocking, new DASH or arbitrary dynamic extraction. Native pipeline unchanged. Browser/site device validation pending.

B072: direct static unencrypted MPD SegmentList, H.264/AAC requested MP4 export, save/edit/credits, optional analytics filter, third-party cookie denial. No adaptive/live/SegmentTemplate/DASH remote trim, universal sniffer, ad-stream skipping or session capture. Device validation pending.

B073: audio-only export from verified local URL editor input, 1–600s selected M4A/AAC interval, full existing MP3 track copy, source/audio hash checks, save/credits and cancellation. No AAC/Opus to MP3 encoding, multi-track selection or speed/effects in audio extraction. Device validation pending.

B074: URL editor six color presets, three bounded manual adjustments, reset, live preview, permanent MP4 color effects, combined local speed/trim/geometry, source credits. No LUT import, AI effects or new multi-scene transitions. Device validation pending.

B075: local WebM/Matroska/MPEG-TS input picker, header/track/probe validation, H.264/AAC MP4 full conversion, progress/cancellation, verified save and source credits, existing creative editor. One video, at most one audio track, 1–600 seconds, 256 MiB input/output each, supported device codecs only. No subtitles/attachments, multiple audio track selection, additional native codec library or arbitrary URL format extraction. Device validation pending.
