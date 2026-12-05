# Native architecture decisions
- App ID com.techwadh.stockfinderpro; min SDK 26, target/compile 35, Java 17.
- Conservative compatible toolchain baseline, not a claim of latest versions. Reassess target SDK and dependencies before public release.
- Compose Material 3; use unidirectional UI state and ViewModels.
- Keep a single Gradle app module initially; split packages by core/network, storage, designsystem, providers, and feature. Extract Gradle modules only when boundaries justify it.
- Domain models and provider interfaces remain independent of Android views.
- Planned Room, DataStore, OkHttp/Retrofit, Coil, Media3, WorkManager; add only in the phase that uses them.
- API keys encrypted using Android Keystore-backed encryption; no secrets in commits, artifacts or logs.
- Downloads use scoped storage and user-selected legacy folder migration; retain credit and license provenance.
- Main is not advanced until verified; develop is integration branch. All features need tests, CI and device acceptance.
- Build 1 is a launchable foundation candidate, not functional feature parity. Debug signing is temporary. Configure stable development/release signing before upgrade tests.

## B040 review
Single app Gradle module remains intentional; package-level boundaries are in place (77 Kotlin source files and 31 test files at B039, before B040). StudioScreen.kt (~36 KB) and StudioRenderDialog.kt (~26 KB) still coordinate many responsibilities; further extraction is desirable, but avoid broad behavior-changing refactors in the release candidate. Feature UI and caption, export, audio, timeline, and matching policies already live in separate files. Manifest disables backups and cleartext traffic; CredentialStore uses AndroidKeyStore AES-GCM with provider AAD; SecureHttp disables redirects and bounds response size/timeouts. This is a targeted source review, not a comprehensive penetration test or dependency vulnerability scan. B040 adds private-cache orphan cleanup and CI test-result accounting. Existing development signing remains pinned; public release is not authorized.

## B046 render separation
StudioRenderDialog coordinates UI state and jobs; StudioRenderPipeline owns immutable render request/outcome, source pieces, storage checks, final timing validation and intermediate cleanup. RenderInputs owns local verified media inspection, StudioRenderEngine owns Media3 composition and validated output metadata, StudioRenderReport owns credits, StudioSourceRanges owns range cards. Single Gradle app module retained; StudioScreen remains a substantial coordinator. No broad module migration or dependency changes. See B046_ARCHITECTURE_PERFORMANCE.md.

## B048 provider foundation
core/assets holds AssetIdentity, MediaKind, MediaAsset, rights provenance and license policy. providers/MediaProviderAdapter.kt holds generic provider contract, existing video adapters and registry. Explore and Studio video search use the same adapters; existing typed Footage, Provider enum, TransferRecord and StudioCodec remain unchanged. New provider-specific parsers, host policies, durable asset schema, rights enforcement and media-type UI must be integrated in subsequent builds rather than pretending the legacy video path supports all assets.

## B049 source review boundary
ScienceCatalogAdapter implements the B048 typed adapter contract for ScienceItem (discovery metadata only), separate from Footage/MediaAsset transferable variants. No legacy Provider enum changes. ScienceCatalogScreen uses explicit paginated user requests and validated official source links; cannot enter transfer or composition path. Reuse this isolation for sources without reliable rights evidence.

## B050 archive discovery
ArchiveCatalogAdapter uses the typed B048 contract; globally scoped Archive identity is distinct from collection membership. Search and partial item metadata requests are bounded and use exact archive.org HTTPS endpoint; ArchiveItem is review-only and never enters the persisted Footage model. ArchiveCatalogScreen refreshes item rights on user request and opens validated source links. Existing provider registry and legacy storage unchanged.

## B051 image discovery
OpenverseImageAdapter follows the typed provider contract; OpenverseImage is review-only metadata. A dedicated OpenverseThumbnailClient restricts host/path, redirects, body size, raster MIME and pixel dimensions. Separate Coil loader does not alter existing video thumbnail policies. No raw upstream image URLs enter transfer or Studio storage. Image-to-video import is subsequent work.

## B052 local image pipeline
ImageVideoPolicy, LocalImageImport, ImageVideoEngine, ImageVideoEditor and ImageVideoPlayer separate policy, normalization, Media3 still-image rendering, UI and playback. Existing geometry, visual effects, encoder capability checks and output probe reused; no fake provider or transfer record. Session-only local inputs/output, user-chosen document export. Existing Studio footage pipeline unchanged.

## B053 audio discovery
OpenverseMetadata centralizes existing image/audio rights parsing and license filters, with image compatibility typealias. OpenverseAudioAdapter implements typed audio discovery (no transferable URL), separate from persistent audio assets. CitizenDjCollections is an explicit allowlist of verified official browser destinations. AudioDiscoveryScreen separates source browsing from the existing local-file mixer. No storage schema, provider enum or network media policy migration.

## B054 heritage discovery
HeritageCatalogAdapter typed discovery contract supports three media kinds and two providers. HeritageParser validates fixed endpoints, scoped IDs and rights claims; EuropeanaConnection uses existing CredentialStore under a new independent key name. No Provider enum or legacy schema migration. HeritageCatalogScreen never transfers media or keys to source-page browser links.

## B055 source access directory
SourceDirectory separates catalog capabilities (creative, discovery, external links, inactive approval required) from the legacy Provider enum and rights classification. Explore uses one saveable route and a compact type-filtered directory; each route opens an existing collection browser, not unified search. CoverrApproval exposes fixed official links and requirements, no mutable approval flag or API adapter. LicensePolicy treats Coverr as provider-specific terms rather than CC clearance. B056 can build on this capability map.

## B056 asset references
AssetReference/Policy and AssetReferenceStore are independent versioned bookmark metadata, validated canonical provider URLs and kind-scoped identities. CombinedCatalogSearch uses existing discovery adapters, sequential explicit first pages with per-lane failure isolation. AssetReferenceMatcher reuses VisualMatcher concepts for local metadata relevance only. AssetReferencePanel supports source directory discovery and persistent reference browsing; no transfer or Studio schema migration.

## B057 regression boundary
CombinedCatalogSearch.runLanes isolates timeouts/provider errors, publishes completed lanes and propagates cancellation. Combined catalog ranking retains unmatched records with explicit review, while saved-reference search retains filtering. CI verifies critical JVM suite XML completeness and includes regression evidence and device checklist in the checksummed artifact. Not an instrumentation test or security scan.

## B058 catalog diagnostics
CatalogDiagnostics and CatalogCheckPolicy reuse the existing read-only discovery adapters and SecureHttp. Fixed error categories, elapsed time, and reviewable count only; no response body, URL, credential, or query from user in copyable report. CatalogDiagnosticsPanel is a separate Compose settings card, single active check, explicit cancellation, session-only state. Combined search retains progressive publication and uses sanitized failure categories. No transport allowlist, dependency or persistent schema change.

## B059 persistent media boundary
core/assets/StoredMedia, StoredMediaStore and MediaIngestionPolicy separate versioned local metadata, atomic directory storage and fail-closed remote route contract. MediaVaultPanel reuses LocalImageImport actual raster normalization, never a provider thumbnail as source. Local UUID and provenance independent of legacy Provider IDs. No project ownership links yet; introduce reference protection before Studio integration. New isolated filesDir/creative_media_v1; existing data unchanged.

## B060 reviewed source images
CommonsImageResolver refreshes Openverse and exact Commons imageinfo, CommonsOriginalClient fetches only the verified original URL with bounded size, MIME and source SHA-1; normalized vault copy has independent SHA-256. StoredMedia v1 local records remain readable, v2 adds optional reviewed Commons provenance. No legacy project schema changes. Source review is not legal clearance.

## B061 mixed Studio timeline
StudioImageRef separates immutable local UUID/hash from video provider IDs. v1 video projects preserved; v2 image scenes include only bounded reference fields, no paths. Vault ownership checks serialized with project writes. RenderInputs resolves and hashes local images; Segment has exactly one video record or still record. Media3 still input uses explicit duration and frame rate; existing local/remote video inputs remain unchanged. Rendered preview is available without synthetic provider identity. Image timelines require muted source audio and no cross-dissolve; raw mixed playlist is deferred. Attribution comes from verified stored metadata.

## B062 URL video boundary
feature/urlsearch/ holds bounded static markup parser, exact-origin anonymous HTTP, public IPv4 DNS gate, progressive playback byte budget, session-owned SHA-256 copy, Search screen, native player and local creative editor. Source identity independent of legacy transfers; RenderInputs.LocalVideo is a distinct render-only input type, never fabricated provider records. Existing stock provider clients and project schemas unchanged. Six destinations support existing adaptive rail/bottom nav. No WebView or injected ads. No ad filtering or DRM configuration. Explicit user authorization required before discovery and before edited output. Session files use existing named private cache cleanup.

## B063 URL diagnostics
UrlSearchDiagnostics defines fixed safe issue codes and resolution results. UrlVideoPolicy.inspect skips closed inert title/style content, rejects active/embedded markup, and separates malformed/no-video/unsupported-route outcomes. Network resolution reports sanitized HTTP/MIME/size/encoding issues and retains successful candidates. Parsing runs on Dispatchers.Default. Existing network and local editor boundaries remain unchanged.

## B064 URL range preparation
UrlRemoteRangePolicy validates duration and HTTP range responses; UrlRemoteRangeEngine reuses pinned Media3 ExoPlayerAssetLoader/Transformer with the exact URL client and bounded response-body reads. UrlVideo records range support from the existing 0-0 probe. PreparedUrlVideo distinguishes selected output metadata and digest from original bytes/format; source attribution retains requested interval and export read count. Player provides seek-based IN/OUT marks. No provider identity fabrication, no full-file fallback, no change to source discovery policy. Temporary output is independently probed and hashed before being shown. Existing download and editor retained.

## B065 publisher handoff
PublisherMediaManifest validates a single same-origin manifest endpoint advertised by the page response, bounded JSON, exact page binding, explicit per-video direct play/download/edit flags, unique same-origin progressive URLs and matching MIME. UrlVideoNetwork probes each candidate through existing public HTTPS DNS/MIME/size checks. UI labels publisher declarations, not independently verified rights. No WebView script execution or interception, cookies, external hosts, DRM, ad bypass, or new permissions.

## B066 browser integration
BrowserHandoff uses ACTION_VIEW with a chooser for official playback and ACTION_SEND text/plain for explicit link intake. SharedMediaLink reuses the URL policy, rejects tokens, credentials, multiple URLs and non-HTTPS input. MainActivity singleTop handles a share at creation or onNewIntent, retains only a transient normalized URL, and clears the Activity intent payload. Workspace requests confirmation before replacing the temporary Search session. Search starts with a prefilled address, authorization unchecked and no automatic HTTP request. The browser retains control of its own player, cookies, navigation and history. Existing native tools only operate on eligible direct or publisher-declared sources. No new permissions, dependencies, WebView bridge or extraction.

## B067 HLS VOD
HlsVodPolicy validates a direct URL and bounded playlist subset. HlsVodNetwork supplies the exact snapshot to HlsMediaSource and restricts segment requests to listed same-origin .ts routes, public IPv4 DNS, known video/mp2t lengths and body-read budget. No playlist reload, key fetching or tag/segment filtering. HlsVodPlayer pauses on stop and releases on disposal. Progressive pipeline separate. Media3 HLS 1.5.1 matches existing version.

## B068 HLS MP4 export
HlsExportEngine uses the validated HlsVodPlan snapshot and restricted HlsVodNetwork with a new per-export read budget and completed segment route tracking. Media3 ExoPlayerAssetLoader and Transformer produce progressive MP4. Full duration and all distinct segment route reads are checked alongside output size, local video probe and SHA-256. PreparedLocalMedia provides a shared verified input interface; PreparedHlsVideo retains playlist provenance distinct from PreparedUrlVideo original and range sources. Search owns the temporary HLS copy, cancellable foreground job, save through SAF and existing local editor. No source digest is fabricated; no new dependencies or privileges.

## B069 HLS remote range
HlsClipRange and HlsRangePolicy validate one contiguous interval against the declared and observed seekable timeline. HlsExportEngine shares its bounded HLS Transformer pipeline for full or range output, uses original playlist snapshot unchanged, and tracks distinct requested routes plus completed routes. Range requests fail before the final distinct route is fetched; output requires partial route coverage, completed route evidence, duration, size and hash validation. This is conservative and may fail for short playlists, seeks or player prefetch. HlsVodPlayer adds optional IN/OUT controls; Search has a dedicated range panel and selected clip save/edit workflow. Preview and export have separate read budgets. No new permissions or dependencies.

## B070 local speed
SpeedExportPolicy defines integer-percent presets and bounded adjusted duration. LocalSpeedEffects uses pinned Media3 1.5.1 linked audio/video speed effects for retained audio, or SpeedChangeEffect for silent/muted media. Existing renderMovie accepts optional speedPercent default 100; non-default rate restricted to one local video, neutral composition and no extra audio/caption/visual/profile timeline. Geometry effects follow speed transformation. Expected duration and output audio track checked. InlineEditPreview changes player rate only for unrendered preview; rendered file played at normal speed. Existing Studio and Library callers default to 1x. No dependency or privilege changes.

## B071 source browser
SourceBrowserPanel hosts a lifecycle-managed WebView with inline official playback, same-origin top-level navigation checks, no file/content access, no mixed content, denied popups/permission/file picker, TLS error cancellation and renderer failure handling. BrowserMediaPolicy validates an explicit dynamically inserted publisher meta declaration, bound to the currently committed eligible page. User invokes the DOM query, then confirms handoff; native Search requires authorization and re-fetches public page/manifest using existing guarded network client, enforcing agreement if an HTTP header is also present. No JavascriptInterface, traffic interception, credentials transfer, hidden video detection or source ad filtering. Native URL policy is not a complete WebView network sandbox: browser subresources and site storage follow WebView behavior. Initial DNS preflight is not pinning. Existing Android share import remains. No new permissions or dependencies.

## B072 direct DASH and privacy
DashVodPolicy parses bounded static MPD XML, rejects DTD/entity syntax and unknown elements/attributes, limits to one Period with one video representation and optional one audio representation, explicit SegmentList and unique public same-origin resources. DashVodNetwork supplies original snapshot and restricted MIME/length/body-read checks. DashVodPlayer and DashExportEngine use pinned Media3 DASH 1.5.1 and existing verified local media/editor conventions. DashWorkspace owns cancellable foreground export/save and cleanup. SourceBrowserPanel explicitly disables third-party cookies and exposes session-local opt-in analytics domain filter via shouldInterceptRequest, without recording URLs or headers; no source ad filter or native traffic sniffer. Browser interception is not a full network sandbox.

## B073 audio-only export
AudioExtractionPanel, AudioExtractionPolicy and AudioExtractionEngine work with the existing PreparedLocalMedia interface. MediaExtractor inspects a single audio track, the source hash and local probe are revalidated before export. Media3 Transformer removes video and requests AAC for M4A selected intervals; existing MP3 tracks may be copied as complete raw access units with encrypted sample rejection. Output must contain one correct audio track, no video, expected duration, bounded size and SHA-256. Separate temporary session, foreground cancellation, SAF save and source credits. No new dependencies or permissions, no speed/effect application to audio extraction.

## B074 local video color effects
LocalFilterSettings and LocalFilterPreset define bounded, immutable color adjustments. UrlFilterPanel owns the controls; LocalColorEffects builds identical constant Media3 Brightness/Contrast/HslAdjustment lists for InlineEditPreview and renderMovie, after geometry. Neutral settings produce no effects. Non-neutral localFilters restricted to single local-video input; separate from existing Studio timeline effects, allowing B070 constant speed composition without changing its neutral Studio constraint. Rendered preview uses no extra filter. Credits include actual adjustment values. No new permissions or dependencies.

## B075 local format converter
LocalConversionPolicy recognizes bounded EBML DocType (webm/matroska) or 188-byte TS sync patterns, then LocalConversionEngine independently probes a private local file and enumerates source tracks with MediaExtractor. Accepted inputs are one video and at most one supported audio track. No DRM init data, untrusted file names or raw filesystem paths. Source size and SHA-256 checked before Media3 1.5.1 full Transformer export. Output validated for duration, geometry, audio presence, H.264/AAC tracks, bounded size and hash. ConvertedLocalVideo implements PreparedLocalMedia; LocalConversionPanel owns SAF picker/save, cancellation, cleanup, credits and editor integration. No additional decoder dependency, no new Android permissions. Local-only workflow distinct from browser/stream detection.
