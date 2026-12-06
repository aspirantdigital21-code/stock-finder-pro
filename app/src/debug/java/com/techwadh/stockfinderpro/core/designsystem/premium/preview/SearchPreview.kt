package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
@Composable
internal fun SearchPreview() {
    PremiumSectionHeader("Search", description = "Authorized URL media workspace", pageTitle = true)
    PremiumSurface {
        PremiumSectionHeader("Format converter", description = "WebM / MKV / TS → verified H.264 MP4", eyebrow = "LOCAL MEDIA TOOLS")
        FixtureActions("Open converter")
    }
    PremiumSurface(emphasized = true) {
        PremiumSectionHeader("Find a video", description = "Paste or share an authorized public page or direct video link.", eyebrow = "URL WORKSPACE")
        FixtureField("Search web or enter video/page URL")
        FixtureConsent("I own this video or have permission to access, download and edit it directly.")
        FixtureActions("Find video", "Paste", "Open source browser")
    }
    PremiumEmptyState("No media loaded", "Results, validation and source information belong here.")
}
