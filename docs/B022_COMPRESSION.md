# B022 — local compression and export controls

Development Preview, not stable. Library > Edit, on a verified MP4/WebM. Existing B021 trim, orientation, fit/crop, resolution, audio, preview and save remain. Auto preserves previous Media3 behavior; Small/Balanced/High choose resolution-specific H.264 video bitrate targets; Custom accepts 250–20000 kbps. Media3 1.5.1 DefaultEncoderFactory requested video settings force encoding even with unchanged dimensions. Encoder fallback may adjust the bitrate; no guaranteed exact size or savings. No change to Studio rendering defaults.

| Short edge | Small | Balanced | High |
|---|---:|---:|---:|
| 480 | 800 kbps | 1500 kbps | 2500 kbps |
| 720 | 1500 kbps | 2500 kbps | 5000 kbps |
| 1080 | 3000 kbps | 5000 kbps | 9000 kbps |

Estimate uses duration, requested video bitrate, assumed 128 kbps audio if retained and present, and nominal overhead. Actual total average bitrate includes audio and container overhead. Original file size is the entire source, not a same-duration baseline. Output stays temporary until exported; adjust/discard clears the temporary edit only. Free-space check estimates working room; device encoder, duration and dimensions still require real testing. No new permissions or AI/network APIs.

Device acceptance: compare Auto, Small and High on identical source, range, resolution and audio; custom invalid/valid bounds; actual file size and output playback; same-dimension MP4 compression; WebM conversion; keep/mute audio; cancel/retry; save credits and original preservation. Check Studio render regression, portrait and landscape.

Roadmap proposal after B022: B023 advanced editing/conversion; B024 multi-clip/audio; B025 matching; B026 storage/project/library; B027 UI; B028 optimization; B029 regression; B030 RC. Gate each build on device verification; not an unconditional release commitment. Provider policy and legacy migration remain separately tracked.
