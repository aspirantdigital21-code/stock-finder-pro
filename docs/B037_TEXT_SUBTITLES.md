# B037 — Text & subtitles

B036 CI passed; real-device effects acceptance not independently verified. User requested next build in approved order.

Placement: Studio > Timeline & export > Prepare / render > Text. RenderSectionNav replaces growing boolean-based panel navigation with a scrollable section selector (Ranges, Voiceover, Audio mixer, Effects, Text). Text panel offers burn-in switch, cue layout sample, previous/next cue, font (system sans, serif, mono), white/yellow/black, 3–8% of frame height, bold, optional contrasting background, bottom/center/top positioning and optional opening title up to 100 characters for 1–10s. Title goes top except when captions use top, then bottom. Defaults off, settings session-only; no source or project schema modifications. Sample is not live footage.

CaptionPolicy splits script scene text at whitespace/Unicode character boundaries (target 72 character clusters), allocates equal duration per chunk inside each scene, leaves empty scenes blank and exposes SRT generation. Actual prepared ranges determine burn-in timing and additional post-render SRT, not original source IN or planned timeline. Original planned JSON/SRT unchanged. Reading speed warning for cues under one second. Not speech recognition, word-level alignment or a guarantee of exact muxer timestamps. Text is derived from user script; review scene timing and wording before export.

StudioCaptionEffects uses Android StaticLayout and Media3 BitmapOverlay/OverlayEffect after visual effects to keep text readable. Bounded bitmap area 88% width and <=28% height; font shrinks to fit. Bitmap rebuilt only on text change, no whole-timeline bitmap cache. Unsupported extreme text layout fails rather than silently cropping. Native fonts/fallback and GPU behavior require device testing (especially Hindi conjuncts, RTL, emoji and vertical video). Captions and title remain visible during video fades. Title is not included in SRT. SRT uses actual prepared lengths, not measured frame-level cues; final duration validation retained. Existing original audio/mixer/effects and provider rules unchanged. No new permissions, dependencies, network or upload.

Pinned references:
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/BitmapOverlay.java
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/OverlayEffect.java
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/OverlaySettings.java
- https://developer.android.com/reference/android/text/StaticLayout.Builder

Acceptance: signed CI, cue policy tests; actual rendered English/Hindi/RTL/emoji, long/unbroken text, blank scenes, title-only and caption-only, top/center/bottom, portrait/square/landscape, mixed-provider prepared ranges with slight duration deviation, effects and audio mixer regression, SRT and source/credits preservation, no-caption regression. Validate text pixels and timing on real hardware. True overlapping cross-dissolve from B036 remains open. Next B038 contextual matching.
