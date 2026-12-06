package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
@Composable
internal fun TransfersPreview() {
    PremiumSectionHeader("Transfers", description = "Downloads and queue status", pageTitle = true)
    PremiumSurface {
        FixtureChoices(listOf("All", "Active", "Completed", "Failed", "Browser"))
        Text("Illustrative filter layout; exact existing filter labels require integration review.",
            style = MaterialTheme.typography.bodySmall)
    }
    PremiumProgressPanel("Fixture · downloading", active = true, fraction = 0.42f,
        detail = "Illustrative 42% · no transfer running", cancel = fixtureAction("Pause / Cancel"))
    PremiumSurface {
        PremiumStatusRow("Fixture · completed", detail = "Example record · not verified media", tone = PremiumStatusTone.EMPHASIS)
        FixtureActions("Export video", "Export credits")
    }
    PremiumSurface {
        PremiumStatusRow("Fixture · failed", detail = "Example error only", tone = PremiumStatusTone.ERROR)
        FixtureActions("Resume / Retry", "Discard")
    }
    PremiumEmptyState("No transfers (sample)", "Search for footage and choose Download in clip details.")
}
