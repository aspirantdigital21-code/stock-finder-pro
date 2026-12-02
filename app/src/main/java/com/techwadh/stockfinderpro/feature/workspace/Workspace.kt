package com.techwadh.stockfinderpro.feature.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.*

@Composable
fun StockFinderWorkspace(mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
    var selectedName by rememberSaveable { mutableStateOf(Destination.EXPLORE.name) }
    val selected = Destination.restore(selectedName)
    BackHandler(enabled = selected != Destination.EXPLORE) { selectedName = Destination.EXPLORE.name }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text("TECHWADH / MEDIA", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                    Text(if (selected == Destination.EXPLORE) "StockFinder Pro" else selected.label,
                        style = MaterialTheme.typography.headlineSmall)
                    Text(selected.subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                Destination.entries.forEach { destination ->
                    val active = selected == destination
                    NavigationBarItem(
                        selected = active,
                        onClick = { selectedName = destination.name },
                        icon = { DestinationGlyph(destination, if (active) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = { Text(destination.label, maxLines = 1) },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer)
                    )
                }
            }
        }
    ) { padding ->
        key(selected) {
            Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (selected) {
                    Destination.EXPLORE -> ExploreScreen { selectedName = Destination.STUDIO.name }
                    Destination.STUDIO -> StudioScreen()
                    Destination.LIBRARY -> LibraryScreen()
                    Destination.TRANSFERS -> TransferScreen()
                    Destination.SETTINGS -> SettingsScreen(mode, onThemeChange)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ExploreScreen(openStudio: () -> Unit) {
    WorkspaceCard {
        Text("CREATIVE WORKSPACE", color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium)
        Text("Find your next visual.", style = MaterialTheme.typography.headlineMedium)
        Text("Three footage providers. One creative workflow. Search will be enabled after the API engine is integrated.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = openStudio) { Text("Explore Studio") }
    }
    Text("Footage sources", style = MaterialTheme.typography.titleMedium)
    WorkspaceCard {
        PlannedRow("Wikimedia Commons", "Open-license media · integration pending")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PlannedRow("Pixabay", "Video API · integration pending")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PlannedRow("Pexels", "Permitted creative scenes · integration pending")
    }
    EmptyWorkspace(Destination.EXPLORE, "Your gallery starts here", "No sample footage is shown. Live search and filters arrive with the search engine.")
}

@Composable
private fun StudioScreen() {
    EmptyWorkspace(Destination.STUDIO, "Start with a story", "Script-to-footage projects will support Hindi, Hinglish and English.")
    WorkspaceCard {
        Text("Planned workflow", style = MaterialTheme.typography.titleMedium)
        PlannedRow("01  Write", "Split a script into editable scenes.")
        PlannedRow("02  Match", "Review relevant footage for each scene.")
        PlannedRow("03  Create", "Approve clips, organize timing and export credits.")
        Text("Project creation is not enabled in this build.", color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LibraryScreen() {
    EmptyWorkspace(Destination.LIBRARY, "Media library", "No files are imported in this build. Your existing AutoJs6 files are untouched.")
    WorkspaceCard {
        PlannedRow("Collections & favourites", "Organize downloaded assets.")
        PlannedRow("License records", "Keep source and creator credits with each clip.")
        PlannedRow("Legacy import", "User-approved storage migration is a future phase.")
    }
}

@Composable
private fun TransferScreen() {
    EmptyWorkspace(Destination.TRANSFERS, "No active transfers", "The background transfer engine is not installed yet.")
    WorkspaceCard {
        PlannedRow("Persistent queue", "Track pending, running, failed and completed jobs.")
        PlannedRow("Integrity checks", "Validate file signatures and available checksums.")
        PlannedRow("Recovery", "Retry and resume when the server supports it.")
    }
}

@Composable
private fun SettingsScreen(mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
    Text("Appearance", style = MaterialTheme.typography.titleMedium)
    WorkspaceCard {
        ThemeMode.entries.forEach { option ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = mode == option, onClick = { onThemeChange(option) })
                Text(option.label, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text("Theme is saved on this device.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text("Connections", style = MaterialTheme.typography.titleMedium)
    WorkspaceCard {
        PlannedRow("API settings", "Secure credentials and connection diagnostics arrive in the next phase.")
        PlannedRow("Storage", "No storage access is requested by the UI foundation.")
    }
    WorkspaceCard {
        Text("StockFinder Pro", style = MaterialTheme.typography.titleMedium)
        Text("Version ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}")
        Text("Native UI foundation · Development preview",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
