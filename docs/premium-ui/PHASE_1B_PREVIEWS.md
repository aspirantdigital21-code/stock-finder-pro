# Premium UI Phase 1B — isolated debug screen fixtures

Parent: 841dfda0f9d98c8deae2ab23b74def87b9f692e1. Branch: ui/premium-phase-1. Existing production sources and Phase 1A are frozen. This commit adds 11 Kotlin files under app/src/debug/java/com/techwadh/stockfinderpro/core/designsystem/premium/preview/ and this document. Debug source set selected to keep review-only fixtures out of release sources; no Gradle edits.

## Review inventory (26 cases)

- Six destinations: Explore, Search, Studio, Library, Transfers, Settings.
- Seven editors: URL, local clip, merge, image-to-video, color, speed, clip preview.
- Six media tool layouts: audio extraction, format conversion, browser, remote trim, DASH, HLS.
- Seven Studio panels: timeline, narration, mixer, effects, captions, export, render.

Each case reuses Phase 1A components, existing StockFinderTheme and DestinationGlyph, with a prominent fixture banner. Controls intentionally disabled; no ViewModels, players, WebView, file pickers, storage, worker, network, credentials or real media. Fixture status and progress are explicitly marked. Placeholder surfaces are not generated thumbnails. No state persists except local visual scroll in composition. No new production destination or launcher.

## Review interface

PremiumPreviewGallery(screen, widthDp, heightDp, theme, fontScale) is an internal debug-only composable. For example, a separately authorized debug review host could call PremiumPreviewGallery(PremiumPreviewCase.EXPLORE, 360, 800, ThemeMode.DARK, 1f). No host or @Preview annotation is supplied: existing dependencies do not explicitly include ui-tooling-preview; adding dependencies or a host is outside this approval. Composables are source-level design fixtures, not rendered screenshots. Existing application cannot navigate to them.

Proposed review matrix: 320x720, 360x800, 411x900, 800x480, 800x1000 dp; System, Dark, Light, AMOLED; font scales 1.0, 1.3, 2.0. Test viewport must accommodate requested dimensions. Rail uses existing 720x400 threshold; preview-only two-row nav at width <360 or font scale >1.3 explores a label wrapping option, NOT an approved production navigation change. Actual safe insets, compact-height behavior, focus, lifecycle and keyboard remain integration test obligations. Editor controls and filter labels are representative visual layouts, not complete feature parity or approved action relocation. Some secondary controls deliberately omitted pending exact call-site review. The preview is inert and must not be interpreted as an operational screen.

## Verification gates

Compare every original path/blob SHA/mode with the exact parent and check develop/main refs. Confirm only new allowlisted debug files and this document are present. No compile, render, CI, screenshot, accessibility or device pass claimed here. Current develop compile blocker stays unresolved. Next phase requires explicit approval of minimal production UI call-site edits and an agreed integration baseline; no merge, rollback, version or signing change.
