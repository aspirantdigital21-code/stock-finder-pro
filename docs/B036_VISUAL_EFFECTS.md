# B036 — Transitions & effects

B035 CI passed. User requested next stage in approved order; prior full device acceptance not independently confirmed.

Placement: Studio > Timeline & export > Prepare / render > Effects. Separate compact cards for transitions, motion and color, preset buttons and reset. Defaults are neutral; existing render path and Library editing remain unchanged. Session-only settings do not modify project schema or source files. Review & continue returns to output controls and license review. Render credits record settings. No new dependency or permission. Changes do not invalidate prepared ranges because effects are applied only to final composition.

Implementation: VisualEffectPolicy.kt owns bounded settings and timeline calculations; StudioVideoEffects.kt adapts those to version-pinned Media3 GL effects; VideoEffectsPanel.kt owns controls; renderer adds composition-level effects after per-item geometry. Cut or dip-to-black per boundary; optional fade from black at first frame and to black at end. Fade length is per side, capped at half each actual prepared scene duration. No overlap, duration change, inserted frames or audio changes. Motion is centered linear zoom in/out per scene, up to 30%, preserving output dimensions. Brightness/contrast bounded to +/-0.5 Media3 units, saturation +/-100, color presets Natural/Cinema/Mono. Black fade is applied after color. Composition timestamps are mapped using actual prepared range durations; frame/codec deviations can move effect boundaries slightly. GPU/device and timestamp behavior require actual rendered validation. Existing final dimension/audio/duration checks remain.

True overlapping cross-dissolve is NOT implemented. Media3 1.5.1 composition does not expose a simple crossfade between sequential video items; a separate compositor/overlap plan and audio/timeline changes are necessary. Do not confuse dip-to-black with cross-dissolve. No live processed preview in B036; use rendered MP4. No per-scene effect persistence or HDR quality claims. This is a development build, not production.

References:
- https://developer.android.com/media/media3/transformer/composition
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/RgbMatrix.java
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/GlMatrixTransformation.java
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/Brightness.java
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/Contrast.java
- https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/HslAdjustment.java
- https://github.com/androidx/media/blob/1.5.1/libraries/transformer/src/main/java/androidx/media3/transformer/Composition.java

Acceptance: signed CI, policy tests for short/long scenes, fade boundaries, zoom, defaults; device render with no effects, each effect alone, all together, cut and dip, first/last fades, nonzero source IN, prepared remote and local clips, mixed providers, portrait/landscape export geometry, audio mixer/voiceover regression, source preservation and credits. Check actual first/last and boundary frames visually; verify no unexpected duration change. Cross-dissolve remains backlog. Next B037 text/subtitles per declared order; track unresolved acceptance separately.
