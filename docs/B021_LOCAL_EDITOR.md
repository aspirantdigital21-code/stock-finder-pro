# B021 — standalone local Creative Editor

Development preview only. Entry: Library > Edit on a compatible verified download. Originals and transfer records remain unchanged. Uses existing local Media3 render engine; no AI, network, external FFmpeg dependency, new permission, or provider integration.

- Probe actual local source duration and geometry. Numeric IN/OUT accepts up to 3 decimal places; minimum one second, maximum ten minutes. Existing visual trim player also available, with whole-second scene length. The output is encoded and probed; timestamps are not claimed to be frame-exact.
- 16:9, 9:16, 1:1; 480/720/1080 short edge; fit or center crop; mute or retain audio. H.264 MP4 / AAC where audio is present. No custom bitrate, animated transitions, narration, burn-in subtitles or archive decoding.
- Require source license review. Preview result, export MP4 and separate credit/change report with Storage Access Framework. Temporary output removed on closing; save before leaving. Existing timeline and segment recovery unchanged.
- Tests: decimal parsing, invalid/overlong ranges, limit boundaries. Device: edit one existing MP4, one WebM; verify 2.125–6.250s, crop 9:16, 720p, muted output; try audio on an audible clip; rotate while previewing; cancel export and retry; save MP4/credits; compare original file and verify Studio/Transfers/Explore unchanged.
