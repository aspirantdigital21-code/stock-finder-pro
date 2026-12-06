package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
internal enum class FixtureEditor { URL, LOCAL, MERGE, IMAGE_VIDEO, COLOR, SPEED, CLIP_PREVIEW }

@Composable
internal fun EditorPreview(kind: FixtureEditor) {
    val title = when (kind) {
        FixtureEditor.URL -> "URL Creative Editor"
        FixtureEditor.LOCAL -> "Local Clip Editor"
        FixtureEditor.MERGE -> "Merge clips"
        FixtureEditor.IMAGE_VIDEO -> "Image to video"
        FixtureEditor.COLOR -> "Color studio"
        FixtureEditor.SPEED -> "Permanent playback speed"
        FixtureEditor.CLIP_PREVIEW -> "Clip preview"
    }
    PremiumOverlayHeader(title, "Close", false, {}, description = "Review fixture; no media or export session")
    FixtureViewport("Native preview placeholder · no player")
    when (kind) {
        FixtureEditor.URL, FixtureEditor.LOCAL, FixtureEditor.CLIP_PREVIEW -> {
            if (kind != FixtureEditor.CLIP_PREVIEW) {
                val labels = if (kind == FixtureEditor.URL) listOf("Trim", "Size", "Rotate", "Quality", "Speed", "Filters", "Review")
                    else listOf("Trim", "Size", "Rotate", "Quality", "Review")
                FixtureChoices(labels)
            }
            PremiumSurface {
                PremiumSectionHeader("Source range")
                FixtureField("IN (s)", "0")
                FixtureField("OUT (s)", "12")
                FixtureActions("Set IN", "Set OUT", "Play range")
                if (kind == FixtureEditor.CLIP_PREVIEW) FixtureActions("Apply range", "Retry")
                else FixtureActions("Review export")
            }
        }
        FixtureEditor.MERGE -> {
            FixtureChoices(listOf("Clips", "Output", "Audio", "Review"))
            PremiumSurface {
                PremiumSectionHeader("Ordered local clips", description = "Fixture · 2 / 12")
                PremiumStatusRow("Clip 1", detail = "Example only")
                PremiumStatusRow("Clip 2", detail = "Example only")
                FixtureActions("Add clip", "Previous", "Next", "Review")
            }
        }
        FixtureEditor.IMAGE_VIDEO -> {
            PremiumSurface {
                PremiumSectionHeader("Photo motion studio", description = "JPEG / PNG / WebP · up to 8 images")
                FixtureViewport("Image placeholder", ratio = 4f / 3f)
                FixtureField("Duration (s)", "5")
                FixtureActions("Choose images", "Render")
            }
        }
        FixtureEditor.COLOR -> {
            PremiumSurface {
                PremiumSectionHeader("Choose a look")
                FixtureChoices(listOf("Original", "Mono", "Vivid", "Soft", "Cinema", "Bright"))
                listOf("Brightness", "Contrast", "Saturation").forEach {
                    Text(it, style = MaterialTheme.typography.labelLarge)
                    Slider(value = 0.5f, onValueChange = {}, enabled = false)
                }
                FixtureActions("Reset filters", "Review")
            }
        }
        FixtureEditor.SPEED -> {
            PremiumSurface {
                PremiumSectionHeader("Exported video speed", description = "Source and output each 1–600 seconds; codec and A/V validation required.")
                FixtureField("Speed preset", "1×")
                Text("Nine existing presets · 0.25×–4×", style = MaterialTheme.typography.bodySmall)
                FixtureActions("Reset to 1×", "Review")
            }
        }
    }
}
