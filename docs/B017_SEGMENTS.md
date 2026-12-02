# B017 — timeline correction and selected range preparation

Development preview, not stable. B016 required a verified full local source for every scene. This correction keeps verified local copies as first choice, and permits explicitly approved, sequential remote clipping of missing selected ranges with Media3 1.5.1. No additional AI or external processing API.

- Root-hosted Timeline, Timing and Prepare & render panels use activity safe bounds; fixed footer, scrollable contents, two-column render layout at wide widths.
- Source IN/OUT and duration are displayed before preparation. Existing local copies are reused; remote clipping uses approved provider media URLs, authenticated metadata resolution, the existing media client and Media3 seeking.
- Remote output is a temporary H.264 MP4, validated for duration (150 ms tolerance), dimensions and mute. Network reads may exceed the selected segment; nonzero seek returning HTTP 200 is rejected. Read limits: 128 MiB per scene and 512 MiB per render session; no automatic full source fallback. Manual compatible download remains available in Studio.
- Completed segments survive individual failure/cancel while this panel stays open. Changing output settings or leaving the panel discards temporary segments. Final render uses selected scene order; source credits retained. Existing downloads and saved projects are unchanged.
- Rendering/preparation is foreground-only and depends on provider seekability, codec support and network conditions. Device verification required: portrait/reverse portrait, both landscape directions, edit source IN, prepare with one local and one remote scene, retry/cancel, verify output duration and credits, verify no additional full transfer record, export MP4.
