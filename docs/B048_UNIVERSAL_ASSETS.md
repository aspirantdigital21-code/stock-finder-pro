# B048 — Universal media provider and license foundation

B047 CI #59 (run 47134438783) passed. Phase 4 starts with a backward-compatible foundation, not a new source release.

## Architecture
- core/assets/MediaAsset.kt: typed VIDEO, IMAGE, AUDIO; provider-scoped opaque identity (not URL or file path); variants, rights evidence, creator, source, credit, restrictions, thumbnail and optional duration. In-memory model only. Future adapters must validate URLs against their own allowlists, mime, size and provider rules before constructing assets. Existing Footage mapping included; no universal persisted store or renderer migration.
- providers/MediaProviderAdapter.kt: typed search and resolve contract, supported kinds, key requirement and provider-specific cursor/filter/response types. VideoProviderRegistry routes current Wikimedia/Pixabay/Pexels Explore and Studio search through their existing API implementations. Same credentials, cache, pagination and dedup. Existing by-ID calls unchanged; resolve contract ready for later migration. No new Provider enum member, API calls, permissions, dependencies, download, storage or project format changes.
- core/assets/LicensePolicy.kt: distinct rights class and commercial-edit eligibility. Strict candidate requires exact supported CC0 or CC BY label and matching canonical HTTPS creativecommons.org license URI, trusted Wikimedia source, no explicit restrictions and known creator for CC BY. No substring matching or arbitrary URL trust; NC and ND block strict commercial editing; SA/public-domain claims/provider-specific terms and incomplete/conflicting evidence require review. Public-domain mark is an assertion, not a waiver. A candidate is not verified ownership or clearance for trademarks, privacy, publicity, music rights or Content ID. Only Wikimedia parser provenance recognized for strict candidates at this stage. Future source adapters must implement verified source-specific evidence and enforce fail-closed access to commercial workflows; do not simply label all assets public domain.

## UI
Explore > License > Open rights · strict: optional filter, excludes unknown/review/blocked items, existing default All unchanged and existing CC BY/BY-SA/CC0 filter retained. Explore clip details show rights assessment, attribution and share-alike review. Legacy download/Studio export paths and existing provider restrictions unchanged; this is not a mandatory global export gate. Pixabay/Pexels remain under their own terms and are excluded from strict filter. Unknown rights not silently promoted. No promise of copyright-free output. Provider app/distribution approval still required.

## References
- https://creativecommons.org/share-your-work/cclicenses/
- https://creativecommons.org/faq/
- https://creativecommons.org/Public%20Domain/
- https://www.pexels.com/terms-of-service/
- https://pixabay.com/service/license-summary/

Creative Commons references and Pexels terms reviewed for the distinction between attribution, NC, ND, SA and provider restrictions. Pixabay link retained from existing parser; no new approval claimed. Policy intentionally stricter than general copyright law for this workflow. Noncanonical legacy URLs may require manual review. No legal assurance.

## Acceptance
Automated tests for exact CC labels/URLs, hostile domains, conflicting/missing evidence, NC/ND, SA, public-domain claims, stock terms, provenance/creator/restrictions, legacy strict filter and video mapping. Device regression for old searches, all three providers, strict filter, detail assessment, pagination and Studio rendering. New NASA/SVS integration is B049 only after official API, host and item rights review; other Phase 4 sources remain proposals. CI/device acceptance pending. B047 device, security and public distribution gates remain open.
