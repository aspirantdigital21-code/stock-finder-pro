# B065 — publisher-declared media handoff

Baseline B064 5d17d7f61403a0bdfc7ea39f522f9a1eaddaf081, Actions 47495055721 success. Version 0.65.0 / 65.

This is an explicit opt-in integration for dynamic pages whose publisher exposes direct progressive media. It does not inspect runtime browser traffic, execute JavaScript, bypass a required player, skip ads, use accessibility or Shizuku, or extract hidden media from an arbitrary third-party page. The user's previously supplied embedded page was not tested or newly supported.

## Publisher contract
The requested public HTTPS HTML page may advertise exactly one X-StockFinder-Media-Manifest response header containing a same-origin absolute path ending .json. No token, credentials, redirects or external origin. The endpoint returns application/json with version (integer 1), page (exact normalized page URL), and videos (1–6 unique entries). Each entry contains url, mime, play=true, download=true and edit=true. These are publisher declarations, not independent proof of rights. The client checks source eligibility and user authorization as before; then probes each media URL for actual MIME, size and range support. Invalid declarations fail closed rather than falling back to hidden extraction. The manifest is limited to 64 KiB. Existing static pages and direct links remain supported. Existing 256 MiB source limit and range export checks retained.

Search labels publisher-declared candidates and uses existing play, prepare download, remote trim, save and edit tools. No new dependencies, app permissions, signing changes, project changes, provider changes or main merge. No site-specific adapters. No new playback protocol.

## Validation
PublisherMediaManifestTest covers declaration endpoint validation, exact page binding, explicit permissions, MIME, external host and token rejection, duplicate candidates and continued embedded-player rejection. 26 mandatory suites. 81 manual scenarios NOT RUN. CI pending at commit. A real compatible publisher fixture and Android device verification are still required. This build is partial progress on generic authorized dynamic source support, not completion of the requested specific URL.
