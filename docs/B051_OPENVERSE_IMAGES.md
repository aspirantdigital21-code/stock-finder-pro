# B051 — Openverse image discovery

B050 CI run 47142683623 (#62) passed. B051 provides key-free image discovery, actual thumbnail gallery when the documented endpoint serves compatible raster images directly, metadata/attribution review and official Openverse item link. Does not download full source images or integrate images into Studio.

## Official references reviewed
- https://api.openverse.org/v1/ : images search/detail/thumb endpoints, comma-separated license filter, pagination and anonymous authentication.
- https://docs.openverse.org/api/reference/search_algorithm.html : mature results excluded by default.
- https://docs.openverse.org/api/reference/made_with_ov.html : license accuracy not guaranteed; verify original source.
- https://docs.openverse.org/terms_of_service : comply with rate limits and no scraping/circumvention.

Live search JSON was inaccessible to the implementation web environment. Tests use documented schema and synthetic fixtures; real endpoint, thumbnails and mobile layout remain unverified.

## Implementation
Explore > Openverse image collections > Explore. Adaptive grid, explicit search, filters CC0+CC BY (default), CC0, CC BY, and include BY-SA/public-domain mark. Only matching exact supported CC license code/version/official canonical HTTPS URL, explicit mature=false, valid UUID, HTTPS source landing page, and nonblank creator for BY/SA pass the parser. This conservative filter can exclude valid items with noncanonical URLs/metadata. Public-domain mark and share-alike are review-only; CC0/BY metadata is not verified clearance. Search page size 12, maximum min(page_count,100), no auto paging or harvesting. Existing SecureHttp bounded JSON and exact host; Openverse HTTP429 returned immediately rather than retried. No authentication token or secrets. Original landing URL displayed as text; browser opens canonical openverse.org/image/{uuid} only. Copy attribution to clipboard explicitly. No direct original URLs are fetched; detail adapter present but not called in UI. Separate Coil loader requests only constructed api.openverse.org/v1/images/{uuid}/thumb/ URLs, no redirects/auth/cookies; MIME JPEG/PNG/WebP, compressed byte limit 2 MiB, dimensions <=4096 each and <=16,777,216 pixels, no disk cache. Thumbnail failures show placeholder. No changes to existing video transport or persisted data. No dependency/permission/signing change.

## Acceptance
CI fixtures for query, scope, mature flag, license consistency, UUID, creator, source safety, pagination and thumbnail path. Device test live search, quota/cancel, unavailable thumbnail, copied credits, source page, themes, grid and existing catalog/video regression. Verify current API thumbnail redirect behavior; direct-only policy may block some thumbnails. B052 safe full-image import and image-to-video are pending; no copyright-claim-free guarantee. Existing public release gates remain open.
