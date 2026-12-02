# B034 — Advanced Audio Mixer

B033 corrected CI passed. User requested next stage; full B033 device acceptance was not explicitly reported. B034 remains development preview.

Placement: Studio > Timeline > Prepare & render > Audio mixer. Three stacked cards with original source toggle, independent 0–100% volume and fade in/out menus (off, 0.25, 0.5, 1, 2, 5 s), voiceover management link, local music import/listen/remove and optional loop. Music default 25%, 0.5s fades, loop off. Original remains muted by default; voiceover no longer forces mute if user elects original. Original audio toggle invalidates prepared remote ranges because their audio inclusion changes; volume/fade changes do not. License acknowledgement resets on attachment; no new permission or network/upload.

Media3 1.5.1 source references:
- https://github.com/androidx/media/blob/1.5.1/libraries/common/src/main/java/androidx/media3/common/audio/BaseAudioProcessor.java
- https://github.com/androidx/media/blob/1.5.1/libraries/common/src/main/java/androidx/media3/common/audio/AudioProcessor.java
- https://github.com/androidx/media/blob/1.5.1/libraries/transformer/src/main/java/androidx/media3/transformer/Effects.java
- https://github.com/androidx/media/blob/1.5.1/libraries/transformer/src/main/java/androidx/media3/transformer/Composition.java
- https://github.com/androidx/media/blob/1.5.1/libraries/transformer/src/main/java/androidx/media3/transformer/EditedMediaItemSequence.java

Each track uses PCM16 audio processor, frame-count-based linear envelope with no timestamp changes; sum of enabled track peak gains conservatively normalized to <=1. This is not loudness normalization, limiter or ducking. Unsupported PCM format fails explicitly. Original fades apply per scene, music fades per loop (last loop may end mid-fade); voice never loops. One-shot music and narration clipped to actual prepared video duration. Force audio track for mixed presence where needed. Original mute/voice-only/no-audio modes retained. Existing Library merge renderer defaults unchanged. Output validation still checks video dimensions, duration and expected audio presence; this does not prove audible quality. Credits include mix settings and local audio label.

Music uses the same bounded 128 MiB/10 minute audio import and session cleanup as voiceover; both temporary, no project backup of audio. Solo listen is not synchronized mixed preview and does not apply fades; use final MP4 to hear full mix. No background recording. No change to app ID/signing, saved assets, API keys or provider restrictions.

Acceptance: CI unit/lint/signing; device test three tracks simultaneously, source with/without audio, no narration/music, mute and zero levels, shorter/longer music with loop on/off, audible fade/gain, voice recording and import, cancellation/background, portrait/landscape/font scale, B032 eight-scene mixed provider project, actual final duration and audio, source preservation and credits. No claim of actual mix quality until device verification. Next B035 visual timeline editor.
