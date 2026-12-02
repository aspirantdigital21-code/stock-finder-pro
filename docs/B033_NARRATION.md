# B033 — Voiceover & Narration

## Placement and scope
Studio > timeline > Prepare & render > Voiceover. Dedicated responsive card with record/import, listen/remove, timer, optional script and planned-duration comparison. Review & continue returns to existing source preparation. Attaching narration mutes original audio (reprepare only when mute changes), resets license acknowledgement; user confirms audio rights. B034 owns music/levels/fades; B035 owns full synchronized timeline playback. B033 voiceover begins at 0; longer audio clipped to sum of prepared ranges, shorter audio ends without looping; video remains duration authority. No automatic retiming or speech recognition. Preview listens to audio alone; final MP4 preview verifies combined playback. Actual prepared segment timing may deviate within B032 bounds.

## Implementation references
- https://developer.android.com/media/platform/mediarecorder — foreground microphone capture and release.
- https://developer.android.com/reference/android/media/MediaRecorder — AAC/MPEG4, permission, max duration, API31 context constructor.
- https://developer.android.com/training/data-storage/shared/documents-files — system audio picker, no broad storage permission.
- https://developer.android.com/media/media3/transformer/composition — multi-sequence composition.
- https://github.com/androidx/media/blob/1.5.1/libraries/transformer/src/main/java/androidx/media3/transformer/EditedMediaItemSequence.java — pinned API, non-looping sequence.

Session-private copy, max 128 MiB and 10 minutes, 64 MiB free reserve, audio-only probe. Recording only after user presses Record and grants runtime permission. On background/disposal discard unfinished take and release recorder/player. Previous valid asset retained on failed replacement. No upload, background recording, API key changes or source mutations. Narration is session-only, not stored in project JSON/backup, and must be reattached after leaving render dialog. Import/record original can be reused independently if retained by user; in-app recording is temporary. Final video/credits exported through existing UI. No production release.

## Acceptance
B032 CI passed; B033 CI/device testing pending. Test permission allow/deny, no mic device, import MP3/M4A/WAV supported by device, reject video and excessive size/duration, short recording, cancel/background, listen/replace/remove, shorter/equal/longer narration, mixed provider storyboard, output duration/audio and original mute, repeated renders and no narration regression. Test portrait/landscape, large font, theme, and script visibility. Android hardware recording/encoding must be verified on device; no claims of measured sync accuracy. Phase 2 order remains B033–B040.
