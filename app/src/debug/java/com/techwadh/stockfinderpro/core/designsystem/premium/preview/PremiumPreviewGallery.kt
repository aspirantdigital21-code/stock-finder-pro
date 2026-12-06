package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
import com.techwadh.stockfinderpro.core.designsystem.ThemeMode
import com.techwadh.stockfinderpro.feature.workspace.Destination

/** Explicit review entry points only. No launcher, navigation graph or Preview tooling dependency. */
internal enum class PremiumPreviewCase(val destination: Destination, val overlay: Boolean = false) {
    EXPLORE(Destination.EXPLORE), SEARCH(Destination.SEARCH), STUDIO(Destination.STUDIO),
    LIBRARY(Destination.LIBRARY), TRANSFERS(Destination.TRANSFERS), SETTINGS(Destination.SETTINGS),
    URL_EDITOR(Destination.SEARCH, true), LOCAL_EDITOR(Destination.LIBRARY, true),
    MERGE(Destination.LIBRARY, true), IMAGE_VIDEO(Destination.LIBRARY, true),
    COLOR(Destination.SEARCH, true), SPEED(Destination.SEARCH, true), CLIP_PREVIEW(Destination.EXPLORE, true),
    AUDIO(Destination.SEARCH, true), CONVERSION(Destination.SEARCH, true), BROWSER(Destination.SEARCH, true),
    REMOTE_TRIM(Destination.SEARCH, true), DASH(Destination.SEARCH, true), HLS(Destination.SEARCH, true),
    TIMELINE(Destination.STUDIO, true), NARRATION(Destination.STUDIO, true), MIXER(Destination.STUDIO, true),
    EFFECTS(Destination.STUDIO, true), CAPTIONS(Destination.STUDIO, true), EXPORT(Destination.STUDIO, true),
    RENDER(Destination.STUDIO, true)
}

@Composable
internal fun PremiumPreviewGallery(
    screen: PremiumPreviewCase,
    widthDp: Int = 360,
    heightDp: Int = 800,
    theme: ThemeMode = ThemeMode.DARK,
    fontScale: Float = 1f
) {
    require(widthDp > 0 && heightDp > 0 && fontScale.isFinite() && fontScale > 0)
    PremiumPreviewFrame(screen.destination, widthDp, heightDp, theme, fontScale, screen.overlay) {
        when (screen) {
            PremiumPreviewCase.EXPLORE -> ExplorePreview()
            PremiumPreviewCase.SEARCH -> SearchPreview()
            PremiumPreviewCase.STUDIO -> StudioPreview()
            PremiumPreviewCase.LIBRARY -> LibraryPreview()
            PremiumPreviewCase.TRANSFERS -> TransfersPreview()
            PremiumPreviewCase.SETTINGS -> SettingsPreview(theme)
            PremiumPreviewCase.URL_EDITOR -> EditorPreview(FixtureEditor.URL)
            PremiumPreviewCase.LOCAL_EDITOR -> EditorPreview(FixtureEditor.LOCAL)
            PremiumPreviewCase.MERGE -> EditorPreview(FixtureEditor.MERGE)
            PremiumPreviewCase.IMAGE_VIDEO -> EditorPreview(FixtureEditor.IMAGE_VIDEO)
            PremiumPreviewCase.COLOR -> EditorPreview(FixtureEditor.COLOR)
            PremiumPreviewCase.SPEED -> EditorPreview(FixtureEditor.SPEED)
            PremiumPreviewCase.CLIP_PREVIEW -> EditorPreview(FixtureEditor.CLIP_PREVIEW)
            PremiumPreviewCase.AUDIO -> MediaToolPreview(FixtureMediaTool.AUDIO)
            PremiumPreviewCase.CONVERSION -> MediaToolPreview(FixtureMediaTool.CONVERSION)
            PremiumPreviewCase.BROWSER -> MediaToolPreview(FixtureMediaTool.BROWSER)
            PremiumPreviewCase.REMOTE_TRIM -> MediaToolPreview(FixtureMediaTool.REMOTE_TRIM)
            PremiumPreviewCase.DASH -> MediaToolPreview(FixtureMediaTool.DASH)
            PremiumPreviewCase.HLS -> MediaToolPreview(FixtureMediaTool.HLS)
            PremiumPreviewCase.TIMELINE -> StudioPanelPreview(FixtureStudioPanel.TIMELINE)
            PremiumPreviewCase.NARRATION -> StudioPanelPreview(FixtureStudioPanel.NARRATION)
            PremiumPreviewCase.MIXER -> StudioPanelPreview(FixtureStudioPanel.MIXER)
            PremiumPreviewCase.EFFECTS -> StudioPanelPreview(FixtureStudioPanel.EFFECTS)
            PremiumPreviewCase.CAPTIONS -> StudioPanelPreview(FixtureStudioPanel.CAPTIONS)
            PremiumPreviewCase.EXPORT -> StudioPanelPreview(FixtureStudioPanel.EXPORT)
            PremiumPreviewCase.RENDER -> StudioPanelPreview(FixtureStudioPanel.RENDER)
        }
    }
}
