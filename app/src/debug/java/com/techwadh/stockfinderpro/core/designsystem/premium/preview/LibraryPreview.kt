package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
@Composable
internal fun LibraryPreview() {
    PremiumSectionHeader("Library", description = "Saved footage and local creative assets", pageTitle = true)
    PremiumSurface {
        PremiumSectionHeader("Creative tools")
        FixtureActions("Image to video", "Saved references", "Media vault", "Merge clips")
    }
    PremiumSurface {
        FixtureField("Find downloaded clips")
        FixtureChoices(listOf("All", "Favourites"))
        FixtureField("Sort", "Newest")
    }
    FixtureAsset("Example saved clip")
    PremiumSurface {
        PremiumSectionHeader("Media details")
        PremiumStatusRow("Fixture metadata", detail = "Tags, notes, favourites and ownership remain caller-provided.")
        FixtureActions("Play", "Edit", "Credits", "Delete")
    }
    PremiumEmptyState("No matching clips (sample)", "Completed downloads appear here automatically.")
}
