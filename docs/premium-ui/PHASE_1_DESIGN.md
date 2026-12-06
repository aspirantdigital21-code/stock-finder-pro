# Premium UI Phase 1A — isolated presentation foundation

Owner-approved branch: `ui/premium-phase-1`. Exact parent: `4fbd7072e269958d02d75b3a52503d742c3159af` (Actions #99). Current production development is not being rolled back or repaired. App version remains 0.75.0 / 75. This is not B081, a release, or an APK.

## Scope and rules

Only the 11 new Kotlin files under `core/designsystem/premium/` and the three documents under `docs/premium-ui/` are authorized. No existing file or call site is modified. No app wiring, new feature, permission, dependency, signing, version, build workflow or engine change. No merge. The new components are intentionally unused by the running application.

## Visual system

Emerald Creative Studio: retain Material 3, system typography and the existing System, Dark, Light, AMOLED modes. Theme.kt remains the color authority; do not create a second palette. Existing dark primary #70E2B2, secondary #A9C8F5 and background #0B1018; light primary #006B4C and background #F6F8FC; AMOLED black. Reuse existing card radius 18 dp, gutter 16 dp and section gap 12 dp; add 8/24 dp spacing, 48 dp touch target, 24 dp icon size and 1 dp border. Native typography roles: headlineSmall for page, titleMedium for sections, titleSmall for media, bodyMedium/bodySmall for descriptions and metadata. No fixed font scale, fake media, gradient-heavy chrome or synthetic status.

## Component contracts

| File | Responsibility |
| --- | --- |
| PremiumPresentationTokens.kt | Reuse existing tokens; additive presentation constants |
| PremiumSectionHeader.kt | Semantic heading, optional description/eyebrow |
| PremiumSurface.kt | Non-clickable Material surface with border and content slot |
| PremiumMediaCard.kt | Caller-provided real thumbnail, metadata, rights and action slot |
| PremiumStatusRow.kt | Actual label/detail and visual tone only |
| PremiumActionRow.kt | Caller labels, enablement, and exact callbacks; stacked for wrapping |
| PremiumEmptyState.kt | Real caller-provided empty or unavailable message and optional action |
| PremiumProgressPanel.kt | Actual active state and optional real fraction; indeterminate only for active unknown progress |
| PremiumEditorSectionStrip.kt | Controlled selected index; local visual scroll only |
| PremiumOverlayHeader.kt | Header and explicit existing close callback; no dismissal ownership |
| PremiumResponsiveLayout.kt | Single content slot and existing rail/compact policy; width hint |

No component owns a ViewModel, network call, preference, media decoder, file operation, job, dialog lifecycle, business state or navigation route. No fabricated status, media thumbnail or progress. Labels are supplied by caller; the caller must supply existing localization and content descriptions. The action arrangement is intentionally vertical in this phase for narrow widths and font scaling. Selected-section auto-reveal, adaptive side-by-side editor layout, real media viewport integration and actual screen previews are deferred to separately approved work. Existing editor scrolling is not replaced. No Compose Preview dependency is added.

## Next approval boundaries

Phase 1B: isolated previews only, with clearly marked fixtures. Phase 2: shell integration only after approval of exact existing call sites. Phase 3: screen slices in declared order, preserving state ownership, keys, handlers and policies. The latest develop HEAD has an existing compile blocker; recover only with separate authorization. Do not use this branch to overwrite develop or main. Phase 4: compile, test, lint, accessibility and device verification. No new build number or publication without approval.
