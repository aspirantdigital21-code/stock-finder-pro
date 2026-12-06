package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
internal enum class FixtureStudioPanel { TIMELINE, NARRATION, MIXER, EFFECTS, CAPTIONS, EXPORT, RENDER }

@Composable
internal fun StudioPanelPreview(kind: FixtureStudioPanel) {
    val title = when (kind) {
        FixtureStudioPanel.TIMELINE -> "Timeline"
        FixtureStudioPanel.NARRATION -> "Voiceover"
        FixtureStudioPanel.MIXER -> "Audio mixer"
        FixtureStudioPanel.EFFECTS -> "Transitions & effects"
        FixtureStudioPanel.CAPTIONS -> "Text & subtitles"
        FixtureStudioPanel.EXPORT -> "Export profile"
        FixtureStudioPanel.RENDER -> "Render"
    }
    PremiumOverlayHeader(title, "Close", false, {}, description = "Studio review fixture")
    when (kind) {
        FixtureStudioPanel.TIMELINE -> {
            FixtureViewport("Timeline preview placeholder")
            PremiumSurface {
                PremiumSectionHeader("Scene track", description = "Example scene order; no drag or playback")
                FixtureChoices(listOf("Scene 1", "Scene 2", "Scene 3"))
                FixtureField("Length (s)", "5")
                FixtureField("Source IN (s)", "0")
                FixtureActions("Apply range")
            }
        }
        FixtureStudioPanel.NARRATION -> PremiumSurface {
            PremiumSectionHeader("Voiceover", description = "No microphone access in preview")
            PremiumStatusRow("Fixture · idle", detail = "No audio recorded")
            FixtureActions("Record", "Import", "Remove")
        }
        FixtureStudioPanel.MIXER -> {
            listOf("Original footage", "Voiceover", "Background music").forEach { track ->
                PremiumSurface {
                    PremiumSectionHeader(track)
                    Slider(value = 0.5f, onValueChange = {}, enabled = false)
                    FixtureField("Fade in / out", "Fixture")
                }
            }
        }
        FixtureStudioPanel.EFFECTS -> PremiumSurface {
            PremiumSectionHeader("Scene transitions")
            FixtureChoices(listOf("None", "Dip to black", "Cross dissolve"))
            FixtureField("Effect intensity", "Fixture")
        }
        FixtureStudioPanel.CAPTIONS -> PremiumSurface {
            PremiumSectionHeader("Script-derived captions", description = "No speech recognition")
            FixtureViewport("Example caption layout")
            FixtureConsent("Burn in subtitles")
            FixtureActions("Caption style")
        }
        FixtureStudioPanel.EXPORT -> PremiumSurface {
            PremiumSectionHeader("Export profile")
            FixtureChoices(listOf("16:9", "9:16", "1:1"))
            FixtureField("Resolution", "1080p")
            FixtureField("Codec", "MP4 / AAC")
            FixtureField("FPS cap", "Fixture")
        }
        FixtureStudioPanel.RENDER -> {
            PremiumSurface {
                PremiumSectionHeader("Source readiness")
                PremiumStatusRow("Fixture · 1 / 2 scenes", detail = "No preparation or render executed")
                FixtureActions("Recheck", "Prepare", "Render")
            }
            PremiumProgressPanel("Fixture · render idle", active = false, cancel = fixtureAction("Cancel"))
        }
    }
}
