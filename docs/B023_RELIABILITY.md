# B023 — search and navigation reliability

B022 device feedback: Pixabay cache capacity reached; Library and Transfers pause when switching; Explore mixed footage scrolling needs improvement.

- Keep existing 24-hour response files and keys. Raise entry limit 128 to 2048, with 256 MiB total and 32 MiB free-space reserve plus one maximum response. Never evict fresh responses to bypass Pixabay's policy. Capacity/low-space limits may still apply.
- One activity-scoped media catalog collects WorkManager updates. Rescan private records on work-state changes or explicit mutations, not progress-only updates. Library and Transfers use lazy lists and saved screen state.
- Retain Explore's image loader across tab switches; stable item keys/content type, remembered image requests, no thumbnail crossfade, off-main provider parsing and result merging. Remove duplicate error notices.
- Preserve package ID, signing, data, provider policy, Studio and B022 compression. Advanced editing remains pending.
- Acceptance: verify upgrade without uninstall; search after prior 128 entries; repeat cached search; switch tabs repeatedly with existing clips and active transfers; scroll mixed gallery; retry/delete/export, favourites, offline play, editor/Studio regression; test rotation. CI does not prove real-device smoothness.
