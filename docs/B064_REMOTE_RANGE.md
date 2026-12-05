# B064 — authorized remote range trim

Baseline B063 41547c2aa3230d39854c94590f46aa5ef21ec877; Actions 47492482834 success. 0.64.0 / 64.

## Scope and limits
Native range export for already eligible direct MP4/WebM links and static same-origin videos under the B063 authorization gate. No changes to active/embedded player rejection or host restrictions. No specific third-party page inspected or verified. No mandatory-ad removal, protected-source extraction, DRM, cookies, root, Shizuku or Accessibility. This is partial fulfillment of the requested workflow, not a solution for every webpage.

Search records actual byte range support from the existing 206 probe. Select eligible video > Trim without full download > seek native player > Set IN / Set OUT > Prepare selected MP4. 1–300 seconds, bounded duration. No full original written and no automatic fallback. Export response-body read budget min(128 MiB, source length minus one); preview and discovery have separate budgets and may independently read more data. Transport buffering can exceed bytes delivered to the app; this is not a wire-byte guarantee. Nonzero seek cannot fall back to HTTP 200; 206 validates requested start, response range, total and length. Same exact HTTPS source, public IPv4 DNS, existing MIME checks, no redirects or credentials.

Pinned Media3 remote asset loader uses clipping and H.264/AAC output, 5-minute export timeout, cancellation and storage checks. Existing SegmentPolicy duration tolerance (150 or 200 ms), local probe and SHA-256 of prepared clip before publication. Server layout, bitrate, device codec or insufficient budget may prevent export. Output can be saved as selected MP4 or edited via existing creative editor (trim, crop, resize, rotate, mirror, compression). Clip digest is not source digest; source rights not independently verified. Credit report retains source page, media URL, selected interval and export read count. Original full-file download remains separate. Private cache session cleanup on exit; SAF document provider may leave partial destination on save failure.

## Evidence
UrlRemoteRangePolicyTest covers time range, byte cap, 200 fallback rejection at nonzero seeks, malformed and mismatched 206 responses. Existing 24 suites retained, 25 mandatory now. 77 device scenarios NOT RUN. CI pending at commit. No live/device test or guaranteed compatibility with user example. App ID, signing, providers, keys and projects unchanged. No public release or main merge.
