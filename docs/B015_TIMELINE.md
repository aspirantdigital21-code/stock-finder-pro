# B015 — Studio timeline and editing handoff (development preview)
- Local editable scene order, duration and source in/out planning; source duration persisted for new selections and refreshed on selected-clip preview.
- Missing, unknown and too-short timing states; no false readiness. Reordering preserves selected clips and invalidates index-based batch candidates.
- UTF-8 SRT narration subtitles, JSON timeline with timing and provenance, existing text export preserved. No video rendering, trimming of source files, or automatic downloads.
- Backward-compatible optional fields in existing version-1 projects. No AI API, Pexels search, signing, transfer, or library changes.
- Unit tests cover timing, reordering, persistence, old records and exports. CI and device acceptance required.
