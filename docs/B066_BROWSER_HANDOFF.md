# B066 — browser share handoff

Baseline B065 9368447a163968b46275b2b7d3fac345aab9c8a4, Actions 47496164860 success. Version 0.66.0 / 66.

## Scope
Adds a user-initiated official source browser action and Android Sharesheet intake for a single eligible public HTTPS URL. This is a bounded alternative to the proposed WebView sniffer: it does not detect arbitrary dynamic media, intercept traffic, inject JavaScript, capture cookies/headers, skip source ads, or bypass a required embedded player. The user's earlier example was not accessed, tested, or newly supported for native extraction. No HLS/DASH, speed export, audio extraction or new effects in this build.

## Workflow
Search > enter eligible source page > Open source in browser. Android ACTION_VIEW chooser delegates playback/navigation to the selected handler; external history, privacy, ads and cookies remain under that handler's control. If the publisher explicitly offers a direct authorized media link, share the link via Android Share > StockFinder Pro. Single text/plain URL only; shared titles with URLs, multiple URLs, tokens, credentials, unsupported schemes and existing blocked hosts are rejected. MainActivity accepts share at cold launch or onNewIntent (singleTop). The untrusted share payload is normalized and kept transiently; no automatic network request. User confirms replacing temporary Search session, then sees prefilled link with authorization unchecked. Only after explicit authorization and Find video does the existing discovery/probe pipeline run. The original browser page alone may still fail native discovery. Native play, full-file download, selected remote range and creative editing retain B065 compatibility and limits.

## Implementation and verification
SharedMediaLink, BrowserHandoff, MainActivity, Workspace and Search screen updated. Android ACTION_SEND text/plain intent filter; no additional permissions or dependencies. Existing app ID, signing, keys, providers, saved projects unchanged. No public release or main merge. SharedMediaLinkTest covers single URL and rejects malformed/multiple/unsafe links. 27 mandatory suites, 86 manual scenarios NOT RUN. CI pending at commit. Browser Share lifecycle and codec/device compatibility still require real-device tests.

References: https://developer.android.com/develop/ui/compose/sharing/receive and https://developer.android.com/guide/components/intents-common .
