# Screen inventory and future visual integration

This is a planning inventory, not a production wiring change. Paths below are relative to app/src/main/java/com/techwadh/stockfinderpro/. Every listed existing file is frozen. Preserve destination order Explore, Search, Studio, Library, Transfers, Settings.

| Existing surface / candidate call site | Proposed appearance | Protected contract |
| --- | --- | --- |
| feature/workspace/PremiumWorkspaceChrome.kt — WorkspaceHeader, WorkspaceBottomNav; Workspace.kt — StockFinderWorkspace | Compact brand/version, selected pill, safe insets, existing rail | Routes, back, share, restoration, overlays, player lifetime |
| feature/explore/Explore.kt — Explore; SourceDirectoryPanel.kt; AssetRightsPanel.kt; existing catalog screens | Search-first, adaptive real media grid, source/filter/recent controls and rights information | SearchSession, paging, provider selection, cache, preview, rights, download eligibility |
| feature/urlsearch/UrlSearchScreen.kt — UrlSearchScreen | Existing converter, URL input, rights consent, browser and result groups | Validation, supported source types, callbacks, progress, range limits |
| feature/urlsearch/SourceBrowserPanel.kt — SourceBrowserPanel; existing browser/player panels | Compact chrome, readable native controls and true status | WebView lifecycle, existing network and access policies, browser state, playback; no detection or advertising policy changes |
| feature/urlsearch/DashWorkspace.kt; UrlVideoPlayer.kt; HlsVodPlayer.kt; feature/player/ClipPreview.kt — ClipPreview | Media-first viewport, quality, trim and native controls | Exact timestamps, range rules, player ownership, fullscreen, source checks |
| feature/urlsearch/UrlCreativeEditor.kt; UrlFilterPanel.kt | Existing seven-section editor, preview, speed and filters, review | Media source contract, validation, export behavior and consent |
| feature/urlsearch/AudioExtractionPanel.kt; LocalConversionPanel.kt | Format/range, actual track metadata; choose/validate/convert/save | M4A range, MP3 track copy only, picker, validation, cancellation, credits |
| feature/studio/StudioScreen.kt; StudioReadinessHeader.kt; StudioOverlayHost.kt | Project, script, scene cards, real readiness | Project schema, autosave, matching, ordering, overlays |
| feature/studio/StudioTimelineDialog.kt; TimelineFilmstrip.kt | Real scene filmstrip, timing, selected state, reorder control | Timing, drag/reorder, selection, playback and media ownership |
| feature/studio/NarrationPanel.kt; AudioMixerPanel.kt; VideoEffectsPanel.kt; CaptionsPanel.kt | Distinct recording, tracks, effect and caption groups | Microphone, audio levels, transitions and caption timing |
| feature/studio/ExportSettingsPanel.kt; StudioRenderDialog.kt; RenderSectionNav.kt | Output metadata, readiness, existing render/cancel actions | Encoder capability, preparation, effects, render engine, reports |
| feature/library/Library.kt — LibraryScreen; MediaVaultPanel.kt; AssetReferencePanel.kt | Search, favourites, actual local metadata, vault and reference controls | Records, tags, notes, ownership, deletion and import |
| feature/library/LocalClipEditor.kt; LocalMergeEditor.kt; ImageVideoEditor.kt; EditorSections.kt | Consistent section hierarchy and real preview | Separate editor contracts, exact controls and ranges |
| feature/transfers/Transfers.kt — TransferScreen, DownloadChoice | Actual progress, filters, queue, existing grouping and state | Workers, retries, cancellation, verification, records |
| feature/workspace/PremiumSettings.kt; StorageTools.kt; feature/settings/ApiSettings.kt; CatalogDiagnosticsPanel.kt | Theme tiles, readable provider/storage sections, destructive action hierarchy | Credential masking, encryption, persistence, diagnostics, backup |
| Existing dialogs and overlays | Adaptive headers, close and action hierarchy | Exact dismissal, back, cancel, consent, lifecycle |

All placements are proposals within the existing routes, not permission to move actions or change callback/state ownership. Current develop has known Search duplicate composition and transfer/URL compilation issues: do not repair, bypass or revert during UI work. Reinspect actual call sites and approve exact file allowlist before each integration. No production mock controls.
