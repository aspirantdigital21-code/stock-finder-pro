# B073 — audio-only extraction

Baseline B072 b0beb76493a953ef2b3bf5ce4fe7b8df01fbe74f; Actions 47504423652 success. Version 0.73.0 / 73.

## Scope
From the existing verified local URL creative editor input (progressive source copy, selected clip, HLS/DASH prepared MP4), open Extract original audio. This is independent of video speed, trim effects and mute settings; initial interval follows selected source trim and is separately editable for M4A. Explicit authorization required. M4A/AAC supports one audio track and selected interval 1–600 seconds, using Media3 1.5.1 Transformer with removeVideo and AAC request. MP3 is a full original MP3 track copy only, using MediaExtractor; no MP3 encoding from AAC/Opus, no MP3 trimming, no arbitrary multi-track selection. Android does not guarantee an MP3 encoder, and no unreviewed native dependency was added. For most prepared HLS/DASH AAC outputs, MP3 copy is unavailable. Source with no audio or multiple audio tracks is rejected. No changes to native webpage detection or source permissions.

## Verification and storage
Recheck source SHA-256, length, local probe and single audio track before export. MP3 copy rejects encrypted samples, bounds sample buffer and output, and copies original access units without re-encoding. Audio output must contain one track of expected MIME, no video, duration within 750 ms of requested interval, positive size <=64 MiB, SHA-256. Duration/metadata checks do not prove sample-accurate audio or gapless MP3 playback. 5-minute export timeout, 64 MiB free space reserve (plus full audio cap before start). M4A periodic checks can briefly overshoot before cancellation. Output kept in private session, cancellable, discarded on exit. Save verifies local hash and copies via SAF; destination provider may leave partial file on failure. Credits retain source and selected interval and output hash. No background exports, no new permissions or dependencies, app ID/signing/projects unchanged.

## Evidence
AudioExtractionPolicyTest covers format eligibility, source range, actual MIME and duration/size limits. 35 required suites. 116 manual scenarios NOT RUN. CI pending at commit. Real AAC/MP3 extraction, decoder/encoder and device verification still required. B074 effects and B075 local conversion remain separate sequential builds.

Reference: https://developer.android.com/media/platform/supported-formats ; https://developer.android.com/media/media3/transformer/transformations
