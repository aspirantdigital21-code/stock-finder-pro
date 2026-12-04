# B061 — Mixed Studio image / video timeline

Baseline corrected B060 2a9a2436dc1b6d26e8f3c9dbbe51c3b8512a864a; Actions 47285980614 completed success. B061 0.61.0 / 61.

## Workflow
Studio: split script or Add blank scene (max 12). Expand scene > Choose image from Media vault, verify local SHA-256 before linking. Image replaces video selection only; choosing a video replaces image. 1–30 seconds for images, video source IN and duration unchanged. Filmstrip and storyboard show verified still previews; reorder and edit timing as before. Image-only and mixed projects can use Prepare / render and combined rendered preview. Raw local mixed playlist is intentionally disabled; use rendered preview. Image timelines require original source audio muted; voice/music still available under existing mix pipeline. Cross-dissolve blocked for image timelines, use Cut or Fade through black. No fake provider ID, no image remote preparation, no relaxed duration checks.

## Persistence and ownership
StudioImageRef is local vault UUID, SHA-256, bounded title. v1 video-only projects continue encoding v1; image projects v2 with optional image field; v1/v2 decoder validates mutually exclusive media and image timing. Existing backup envelope v1 accepts v2 projects and stores references only, not image bytes. Restore on another device may require reselecting an image. Source credits are read from the verified vault at render, not trusted from imported project JSON. Media vault deletion checks saved project/draft preference records under same-process ownership lock; malformed project metadata blocks deletion. Workspace save, duplicate, import and delete serialized with removal. New image link disallowed when no project slot. No project media automatically deleted. No cross-process synchronization guarantee. Existing app ID, signing, keys, local media and project audio unchanged.

## Rendering
RenderInputs checks local file hash and identity for image scenes; Segment carries one video record or still metadata. Media3 1.5.1 still input sets MIME, imageDurationMs, durationUs and frame rate (30 or lower selected cap); existing video clipping and geometry effects reused. Image output is silent source, existing voice/music mix permitted. Mixed preview uses same render pipeline; image-first output uses local player without synthetic provider. Existing validated output duration, geometry, codec and storage checks retained; no device renderer claims. Source report includes creator/license/credit/normalization provenance and SHA-256. No universal audio/video ingestion or full media backup.

## Evidence
MixedTimelineTest covers v1/v2 roundtrip, image timing, reordering, backup, blocked transitions/audio, identity/hash resolution and ownership callback. 23 mandatory suites, 61 manual scenarios NOT RUN. CI pending at commit. Real Android mixed render, encoder behavior, source availability, UI layout, playback and deletion protection across restart must be verified; no live API or device testing in this turn. No public release.

Source review follow-up: use explicit labeled returns in synchronized expression-body workspace methods; no behavior or version change. Corrected CI remains required.
