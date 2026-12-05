# B063 — URL Search compatibility and diagnostics

Baseline B062 769da168c3055ecb180f4ab624777fd9a6cbdf37, Actions 47491349849 completed success. B063 version 0.63.0 / 63. Generic authorized source improvements only. No specific third-party site inspected or tested.

The strict static parser now skips closed inert title/style text instead of rejecting the whole page. Content is not parsed for media, executed, rendered or fetched. Missing closure fails closed. Active and embedded player tags, event handlers, redirects, raw malformed markup, cross-origin, tokenized and manifest sources remain unsupported. No script extraction, DRM, required ad removal, login or platform bypass. No changes to URL/host allow rules, DNS filtering, MIME/size bounds, byte budgets, app permissions, dependencies, storage or signing.

New fixed UrlIssue messages identify invalid URLs, access denied, HTTP failure, redirects, connection failures, HTML size/type, malformed/active markup, unsupported media route, absent static video, mismatching MIME, invalid size and response encoding. Media probe failures do not discard other successful candidates. Parser work moved to Default dispatcher. Total discovery timeout 145s covers bounded initial HTML plus six 20s probes. Existing cancellation retained. No raw response bodies or exception details shown. Existing player and local editor unchanged.

Regression tests extend UrlVideoPolicyTest for title/style acceptance, ignoring fake markup within CSS, malformed raw text, active player rejection, unsupported origin and status mapping. 24 mandatory suites remain. 72 manual acceptance scenarios NOT RUN. CI pending at commit; no live network or device validation. No promise that any particular webpage works. No public release.
