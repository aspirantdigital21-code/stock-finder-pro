package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
import com.techwadh.stockfinderpro.core.designsystem.ThemeMode

@Composable
internal fun SettingsPreview(theme: ThemeMode) {
    PremiumSectionHeader("Settings", description = "Your workspace · local", pageTitle = true)
    PremiumSurface(emphasized = true) {
        PremiumSectionHeader("Appearance", description = "Choose your workspace theme.")
        FixtureChoices(ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(theme))
        Text("Theme shown is a review parameter, not a saved preference.", style = MaterialTheme.typography.bodySmall)
    }
    PremiumSurface {
        PremiumSectionHeader("API connections", description = "Encrypted on this device")
        FixtureField("Provider credential", "••••••••")
        FixtureActions("Save", "Test connection", "Remove")
    }
    PremiumSurface {
        PremiumSectionHeader("Discovery diagnostics")
        FixtureActions("Test catalog")
    }
    PremiumSurface {
        PremiumSectionHeader("Storage & backup")
        FixtureActions("Backup", "Restore", "Storage tools")
    }
    PremiumSurface {
        PremiumSectionHeader("About", description = "StockFinder Pro · v0.75.0")
        Text("Media & attribution · Review source licenses and preserve creator credits.")
    }
}
