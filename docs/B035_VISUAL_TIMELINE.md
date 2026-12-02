# B035 — Visual Timeline Editor

B034 CI passed; complete device/audio-mix acceptance not independently verified. User requested next stage in the declared order. Studio > Timeline & export now has a horizontal filmstrip with trusted provider thumbnails, start times, scene number/length, selected state and drag handle. Hold handle and drag within visible strip to reorder; accessible Move left/right and Previous/Next remain. Fixed-width cards are not a time-proportional ruler. No drag-edge auto-scroll in this build. Scene selection displays timing and selected clip with a separate numeric timing panel, source-IN slider and existing visual trim/player route. Opening an online clip exits the timeline to the existing Studio player workflow; reopen Timeline & export to continue. Existing JSON/SRT/export actions retained.

Play timeline starts at selected scene and plays only when all requested clips have verified local files with readable matching ranges (Play scene checks just selected clip). No automatic downloads, remote bulk fetching or skipped scenes. One lifecycle-aware ExoPlayer uses clipped MediaItems, sequential playback, play/pause/restart, original audio mute toggle and global scrub (local time for single-scene mode). Media3 clip timestamps and keyframes may differ slightly from planned positions. Missing/invalid local ranges show diagnostics; user can save clips or use individual online preview. Preview does not apply final audio mixer, narration, crop or export effects, and does not persist session audio. Final rendered MP4 remains authority.

Architecture: TimelineFilmstrip.kt handles thumbnail cards and gestures; TimelinePlayback.kt handles verified local preview and playlist lifecycle; TimelineLayoutPolicy.kt holds pure reorder/seek calculations; StudioTimeline.kt remains persistent project/order/timing logic; StudioTimelineDialog.kt composes controls. StudioScreen.kt changes only the timeline callbacks. No project schema, provider restrictions, signing, credentials or existing saved media changes.

References:
- https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures
- https://developer.android.com/media/media3/exoplayer/playlists
- https://github.com/androidx/media/blob/1.5.1/libraries/common/src/main/java/androidx/media3/common/MediaItem.java
- https://github.com/androidx/media/blob/1.5.1/libraries/common/src/main/java/androidx/media3/common/Player.java

Acceptance: CI tests, lint/signature; drag one/multiple positions, boundary/cancel, move left/right, repeated identical scene refs, thumbnail host validation and missing image, project order/trim persistence, JSON and SRT order, preview local full/single range, scrub across boundaries, pause/resume/restart/background, missing or changed media, online trim route, all three providers, small screen/landscape/large text, B034 final mixer render regression. No claim of frame-accurate or fully mixed live preview. Next B036 transitions/effects.
