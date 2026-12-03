# B050 — Internet Archive and Prelinger discovery

B049 CI run 47139103930 (#61) passed. Scope is actual catalog search and item-level metadata review, not automatic copyright clearance or media transfer.

## Official references reviewed
- https://archive.org/advancedsearch.php — advanced search supports JSON, selected fields, result count and page.
- https://archive.org/developers/md-read.html — item metadata read and partial reads using /metadata/{identifier}/metadata, response result.
- https://archive.org/developers/metadata-schema/index.html — identifier constraints, licenseurl, rights, possible-copyright-status and runtime fields.
- https://help.archive.org/help/rights/ — Archive does not guarantee copyright status; uploader statements must be reviewed.
- https://help.archive.org/help/prelinger-archive/ — suggested archival source credit and source access conditions.

Live JSON search and metadata endpoint requests were attempted but not accessible from this environment. Search request parameters and response shape use the conventional advancedsearch JSON contract and synthetic fixtures; device/API testing required. Full public distribution terms and commercial integration clearance not established.

## Implementation
Explore > Archive & heritage collections > Explore. Default Prelinger scope, optional all Internet Archive movies. Key-free explicit search, movie-only query, literal keyword phrase with punctuation sanitized, Prelinger collection constraint, 12 rows per page, max 100 pages, previous/next and cancellation. No background harvesting. Strict ASCII identifier validation (max 100 chars), canonical official item links built from ID, globally scoped provider identity, dedup by ID. Parser rechecks mediatype and Prelinger membership. Search fields accept scalar or repeated values; bounded strings and page sizes. Item details refresh via partial metadata endpoint only (no large file array); require matching identity/type/collection. Search and refreshed metadata are distinguished. Missing or changed metadata remains review-only. Creator, date, runtime, uploader license URLs, rights text and possible copyright status are shown; no untrusted metadata URLs opened. Suggested Prelinger credit shown in details. Only exact canonical CC host can be normalized from historic HTTP for classification; NC/ND and SA/PDM flagged by existing policy. No candidate promotion from uploader metadata. Multiple licenses remain review required. No media URLs, file downloads, playback or Studio export; redirects and file-level restrictions need separate safe retrieval implementation. No new permissions, dependencies, legacy Provider enum, storage format or signing changes. Existing SecureHttp exact host, 1 MiB response, cancellation and timeout limits retained.

## Acceptance
CI, fixture tests for escaping, pagination, scope/type/ID, partial metadata mismatch, unsafe links and license evidence. Actual Android search both scopes, metadata refresh, empty/error/cancel, official link, themes and narrow screens. Existing three video providers and NASA catalogs regression. No claim of blanket public-domain or copyright-free status. B051 Openverse images next; direct NASA and Archive creative ingestion remain open. Public release gates remain open.
