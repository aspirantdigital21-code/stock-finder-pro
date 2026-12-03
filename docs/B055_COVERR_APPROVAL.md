# B055 — Coverr approval gate and source directory

B054 CI run 47168969066 (#66) completed successfully. B055 is deliberately not a live Coverr integration.

## Current terms reviewed 2026-12-03
- https://coverr.co/license — updated November 4, 2026. Allows commercial products and editor integrations on API tiers, but prohibits competing stock libraries/marketplaces/AI-generation services, standalone redistribution, bulk downloading and AI training. Demo API attribution includes Coverr and creator where listed. Video selection/download tracking required using PATCH /videos/:id/stats/downloads; not preview. Premium watermarked previews are not usable content; sponsored items have separate licenses. AI-generated content must be distinguished and reviewed.
- https://coverr.co/api/docs/start — Demo 50 requests/hour, Production 2000 requests/hour with active Pro/Ultimate subscription; Enterprise custom limits.
- https://coverr.co/developers/ — current API offering for creative tools.
- https://coverr.co/contact-us/ — contact form; FAQ contains broader redistribution restrictions than updated license. Request written clarification of hybrid stock-finder/editor use before enabling. Contact team@coverr.co.

StockFinder Pro's standalone stock search and transfer workflow could overlap the competing-library restriction. The updated license is not a blanket ban on editors, but no provider-specific permission, credential or confirmation for this app was supplied. No application registered or approval requested on user's behalf. Do not activate an API based solely on a saved key, a local checkbox, or general availability. Future implementation should be editor-scoped if approved, exclude unauthorized premium/sponsored assets, preserve provenance, handle AI flags, implement exact event reporting and bounded secure media retrieval; validate terms again. No guarantee of copyright clearance.

## Implemented
Explore > Media source directory > Browse. Replaces five stacked catalog cards with a single directory, filter All/Video/Images/Audio. Lists 13 catalog entries (including Prelinger as a collection and Openverse image/audio separately, not 13 independent providers). Distinguishes existing creative workflow (3), API discovery (8), external collection links (1), approval-required inactive (1). Directory rows route to existing browser groups, not individual provider preselection or federated search; video rows return to existing video search and its source filter. Existing search session retained. Back returns to directory; route saved as one string. Coverr details and Settings > API connections show review date, quota, requirements and official license/developer/contact links. No API key field, API client, request, media download, or Studio entry for Coverr. No user-controlled unlock. LicensePolicy categorizes Coverr as provider-specific review. No permission/dependency/legacy data/signing change.

## Tests and acceptance
Directory tests for unique catalog entries, media filters, active capability mapping, Coverr inactivity and exact official URL allowlist. Existing tests and CI pending; real Android navigation, rotation, themes, large font, all source browsers and saved search regression pending. B056 universal asset library remains next; device, provider and public release gates remain open.
