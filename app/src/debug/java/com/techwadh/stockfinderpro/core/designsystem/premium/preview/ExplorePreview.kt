package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
@Composable
internal fun ExplorePreview() {
    PremiumSectionHeader("Explore", description = "Discover footage", pageTitle = true)
    PremiumSurface(emphasized = true) {
        FixtureField("Search footage", "Example query")
        FixtureActions("Search", "Filters", "Recent")
        FixtureChoices(listOf("All", "Wikimedia", "Pixabay", "Pexels"))
    }
    PremiumSurface {
        PremiumSectionHeader("Media source directory", description = "Video · Images · Audio · Source access & rights")
        FixtureActions("Browse")
    }
    PremiumSectionHeader("Search results", description = "Layout samples only; no provider data")
    FixtureMediaGrid()
    PremiumEmptyState("Empty-state sample", "No actual search was performed.")
}
