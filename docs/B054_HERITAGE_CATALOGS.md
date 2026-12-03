# B054 — Cultural heritage discovery

B053 CI run 47166737369 (#65) passed. B054 adds API-driven discovery of images, video and audio from Europeana and Library of Congress. All items are review-only, no direct playback/download or Studio ingestion.

## Official sources consulted
- https://europeana.atlassian.net/wiki/spaces/EF/pages/2385739812 — Search API, query, qf, media, reusability, rows/start, standard profile and result metadata.
- https://europeana.atlassian.net/wiki/spaces/EF/pages/2462351393/Accessing%2Bthe%2BAPIs — preferred X-Api-Key header; personal keys for development/exploration, project keys for service use.
- https://www.europeana.eu/en/how-to-register-for-and-manage-an-api-key
- https://www.europeana.eu/en/rights/terms-of-use — metadata rights statements and media-specific conditions.
- https://www.loc.gov/apis/json-and-yaml/requests/endpoints/ and https://www.loc.gov/apis/json-and-yaml/requests/parameters/
- https://www.loc.gov/apis/json-and-yaml/responses/search-results/ and https://www.loc.gov/apis/json-and-yaml/responses/item-and-resource/
- https://www.loc.gov/legal/security-copyright-and-privacy/understanding-copyright/

LoC live JSON retrieval was attempted but inaccessible in the web environment. No Europeana credential supplied, so no authenticated live search was performed. Fixtures reflect documented fields; real payload/endpoint compatibility and exact format labels require device testing. No claim of public deployment permission.

## Implementation
Explore > Culture & history collections > Explore, default LoC. Choose provider and images/videos/audio. LoC uses /photos/, /film-and-videos/, /audio/, q, fo=json, c/sp, at=results,pagination. Requires item URL from exact loc.gov/www.loc.gov host and /item/{id} path, expected online_format and no explicit access_restricted flag. LoC optional item metadata refresh, at=item; incomplete metadata may be rejected, search record remains review-only. Europeana uses /record/v2/search.json, TYPE, media=true, rows=12 and start offset, standard profile. Default open reusability filter plus exact CC0/PDM/BY/BY-SA URI evidence; optionally all rights statements for research. NC/ND canonical claims flagged, missing and conflicting claims require review, no clearance promotion. Europeana search summary metadata only; full nested Record API not parsed, official item page required. Both providers 100-page cap, no arbitrary pagination URLs or media URLs followed. Explicit searches only. Fixed official source link construction, plain-text reference copy. No thumbnail requests. User sees item title, contributor, institution, date and rights text.
Settings > API connections > Europeana: add/replace/remove encrypted key using existing AES-GCM CredentialStore; input masked, not saved in Compose state; preferred header X-Api-Key only to exact HTTPS API host. No key embedded in code or URLs, error bodies never shown, no redirects, bounded 1 MiB JSON, immediate 429 for both new hosts. Existing credential names and storage unchanged. Connection test explicitly queries landscape image metadata. Use personal key only for individual exploration and development; service/project use requires applicable project key. No API key needed for LoC.
## Acceptance
CI and parser/request fixtures for path, kind, page, rights, credential separation and source links. Actual Android search with personal key and LoC, pagination, filters, metadata refresh, rate-limit/error, browser, copy source reference, themes and existing workflows require verification. No direct download, in-app playback, full image import, source-linked asset persistence or export attribution automation. No new dependencies/permissions/signing changes. B055 conditional on Coverr permission; public release gates remain open.
