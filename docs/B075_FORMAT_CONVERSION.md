# B075 — local advanced format conversion

Baseline B074 c4a6dacf43fd0816b4eca66b6afe87eaff7afbac; Actions 47506391017 success. Version 0.75.0 / 75.

## Workflow
Search > Local media tools > Convert local video > Android system document picker > validate input > authorize conversion > Convert to MP4 > Save MP4 / Preview, Trim, Speed, Filters, Audio / Save source credits. The selected content URI is read into a session-owned private cache file; original not modified. System picker accepts all file types because TS/MKV providers can use generic MIME; actual container recognition is required. No new storage permission or persistent URI grant.

## Supported profile and limits
WebM and Matroska recognized using bounded EBML header and DocType; MPEG-TS recognized from five 188-byte sync positions (not M2TS/192-byte or 204-byte variants). Header recognition is preliminary, not proof of complete container integrity. Platform MediaMetadataRetriever and MediaExtractor must independently report a usable video, 1–600 second duration, display dimensions 2–4096 pixels each, exactly one video track and at most one audio track. Input MIME allowlist: AVC/HEVC/VP8/VP9/AV1 video; AAC/Opus/Vorbis/MPEG audio. Actual device decoder/encoder and container support required, including TS metadata availability. Reject declared DRM init data; encrypted/malformed samples may fail decoder/export. Extra subtitles/attachments and non-audio/video metadata are not preserved. Multiple audio/video tracks rejected, no track selection. Full source conversion, no remote MKV/TS extraction.

Input and output each capped at 256 MiB. 180-second import timeout and 20-minute Transformer timeout (blocking content-provider reads and platform probes may not immediately respond to cancellation). Free-space reserve 64 MiB, plus full output cap at export start. Periodic output checks may briefly overshoot before cancellation. Hash input at import and recheck before full Media3 Transformer conversion. H.264/AVC and AAC requested; compatible samples may be transmuxed, other supported codecs transcoded. Require a readable video, duration within 750 ms, same display geometry and expected audio presence, exact H.264 and optional AAC track MIME, positive bounded output size and SHA-256 before result is available. These checks are not frame-level, synchronization, HDR/color or codec compatibility proof.

ConvertedLocalVideo implements shared PreparedLocalMedia for existing editor. Save through SAF with verified hash, progress/cancellation and source/output hashes in credits; destination provider can leave partial file if save fails. Session cleanup on close/cancel and stale-session policy; no background tasks. Source file remains unchanged. No new library, permission, signing or app ID changes. Existing progressive/HLS/DASH, browser and Studio paths remain separate.

## Evidence
LocalConversionPolicyTest covers actual container signatures, malformed headers, supported track counts/codecs, duration/size limits and output MIME expectations. 37 mandatory suites; 125 manual scenarios NOT RUN. CI pending at commit, no on-device conversion evidence. No universal MKV/TS compatibility promise, no new MP3 encoder or automatic webpage detection.

References: https://developer.android.com/media/media3/exoplayer/progressive ; https://developer.android.com/media/media3/transformer/supported-formats ; https://developer.android.com/media/media3/transformer/transformations . Existing pinned Media3 1.5.1 retained.
