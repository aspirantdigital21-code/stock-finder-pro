package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
@Composable
internal fun StudioPreview() {
    PremiumSectionHeader("Studio", description = "Script-to-footage", pageTitle = true)
    PremiumSurface(emphasized = true) {
        PremiumSectionHeader("Project workspace")
        FixtureField("Project title", "Example project")
        FixtureField("Your script", "Example script for layout review only.")
        FixtureActions("Split scenes", "New", "Projects", "Duplicate", "Export plan")
    }
    PremiumSurface {
        PremiumSectionHeader("Storyboard", description = "Scene selection and source readiness")
        PremiumStatusRow("Fixture · 1 / 2 scenes selected", detail = "Timing is not validated")
        FixtureActions("Find all scenes", "Review next", "Retry missing")
    }
    FixtureMediaGrid()
    PremiumSurface {
        PremiumSectionHeader("Creative tools")
        FixtureActions("Timeline", "Voiceover", "Audio mixer", "Transitions & effects", "Text & subtitles", "Export")
    }
}
