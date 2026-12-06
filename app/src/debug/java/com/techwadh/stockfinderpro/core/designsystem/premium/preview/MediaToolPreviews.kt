package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
internal enum class FixtureMediaTool { AUDIO, CONVERSION, BROWSER, REMOTE_TRIM, DASH, HLS }

@Composable
internal fun MediaToolPreview(kind: FixtureMediaTool) {
    val title = when (kind) {
        FixtureMediaTool.AUDIO -> "Audio extraction"
        FixtureMediaTool.CONVERSION -> "Format converter"
        FixtureMediaTool.BROWSER -> "Source browser"
        FixtureMediaTool.REMOTE_TRIM -> "Remote trim"
        FixtureMediaTool.DASH -> "DASH workspace"
        FixtureMediaTool.HLS -> "HLS workspace"
    }
    PremiumOverlayHeader(title, "Close", false, {}, description = "Design fixture only")
    when (kind) {
        FixtureMediaTool.AUDIO -> PremiumSurface {
            PremiumSectionHeader("Audio only", description = "Original audio without video effects")
            FixtureChoices(listOf("M4A / AAC", "MP3 copy"))
            Text("MP3 copies an existing MP3 track only. M4A supports selected intervals.")
            FixtureField("IN (s)", "0")
            FixtureField("OUT (s)", "12")
            FixtureConsent("I have permission to extract and save this audio.")
            FixtureActions("Extract audio", "Save source credits")
        }
        FixtureMediaTool.CONVERSION -> PremiumSurface {
            PremiumSectionHeader("WebM / MKV / TS → MP4")
            FixtureActions("Choose local video")
            PremiumStatusRow("Fixture · source not selected", detail = "Original file remains unchanged.")
            Text("1–600 seconds · 256 MiB input/output · device codec support required.")
            FixtureConsent("I have permission to convert and save this video.")
            FixtureActions("Convert to MP4", "Save MP4", "Preview · Trim · Speed · Filters · Audio")
        }
        FixtureMediaTool.BROWSER -> {
            PremiumSurface {
                FixtureField("Search or URL")
                FixtureActions("Go", "Back", "Reload", "Home")
            }
            FixtureViewport("Webpage viewport placeholder · no WebView")
            PremiumStatusRow("No live page", detail = "Existing browser state and privacy policy remain unchanged.")
        }
        FixtureMediaTool.REMOTE_TRIM, FixtureMediaTool.DASH, FixtureMediaTool.HLS -> {
            FixtureViewport("Native player placeholder")
            PremiumSurface {
                if (kind == FixtureMediaTool.REMOTE_TRIM) {
                    PremiumSectionHeader("Selected range", description = "1–300 seconds; no full-file fallback")
                    FixtureField("IN", "Not set")
                    FixtureField("OUT", "Not set")
                    FixtureActions("Set IN", "Set OUT", "Prepare selected MP4")
                } else {
                    PremiumSectionHeader("Validated VOD", description = "Actual source metadata belongs here.")
                    FixtureActions(if (kind == FixtureMediaTool.DASH) "Play DASH stream" else "Play HLS stream", "Prepare full MP4 download")
                    Text("Full export: 1–600 seconds · 512 MiB read / 256 MiB output.")
                }
                PremiumProgressPanel("Fixture · idle", active = false, detail = "No operation running")
            }
        }
    }
}
