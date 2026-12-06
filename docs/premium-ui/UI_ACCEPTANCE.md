# Premium UI acceptance gates

Status: planning checklist only. No new compilation, CI, emulator, device, media or accessibility pass is claimed by this document.

## Phase 1A integrity
- [ ] Compare exact new commit to approved parent 4fbd7072e269958d02d75b3a52503d742c3159af.
- [ ] Tree diff contains exactly 11 new Kotlin files under core/designsystem/premium/ and 3 new docs here; zero modified, deleted or renamed existing paths.
- [ ] Verify original blob SHA and mode for every existing path, and develop/main refs unchanged.
- [ ] No changes to Gradle, manifest, signing, version, resources, CI, tests, domain logic or existing wiring.
- [ ] Report compile/test status independently of tree verification.

## Future integration and device gates (not run)
- [ ] Six tabs in original order; selection, back, share, overlays and all original actions.
- [ ] 320/360/411 dp portrait; compact landscape; rail only at width >=720 dp and height >=400 dp; compact height below 520 dp, preserve existing landscape rule.
- [ ] System/Dark/Light/AMOLED; font scales 1.0/1.3/2.0; contrast, semantic headings, selected semantics, >=48 dp action targets; no text clipping.
- [ ] TalkBack focus and announcements; safe drawing insets, IME, scrolling, selected editor section visibility; original native player and WebView behavior.
- [ ] Real media thumbnails and state; truthful unknown/loading/error/progress; cancel/retry and existing rights/consent gates.
- [ ] No new network jobs, extra decoder instances, or changed state restoration.
- [ ] Explore search/paging; URL progressive/HLS/DASH, range, speed, audio extraction, color effects and conversion contracts unchanged.
- [ ] Studio projects, matching, scene timing, mixed media, audio, effects, captions and render unchanged.
- [ ] Library notes, tags, favourites, vault ownership and deletion, transfer records, backup and migration unchanged.
- [ ] All 37 baseline mandatory regression suites retained; 125 B075 manual acceptance scenarios remain NOT RUN until actual execution.
- [ ] Build/test/lint and artifact evidence tied to exact commit; verify package/version/signature without changing CI.
- [ ] Device records include model/OS, fixture, expected/actual results, screenshots and failures.

No checkboxes above represent a test pass merely because a file exists. Existing workflow is scoped to develop/main; isolated branch build status may be unavailable. Do not change workflow or merge to obtain a build.
