package com.techwadh.stockfinderpro.feature.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.techwadh.stockfinderpro.feature.settings.ApiSettings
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
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp).selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically) {
                    Destination.entries.forEach { destination ->
                        val active = selected == destination
                        Column(Modifier.weight(1f).heightIn(min = 60.dp)
                            .selectable(selected = active, role = Role.Tab, onClick = { selectedName = destination.name }),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Surface(shape = RoundedCornerShape(20.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                                    DestinationGlyph(destination, if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(destination.label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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
        Text("Three footage providers. One creative workflow. Test provider connections in Settings. Search arrives in the next phase.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = openStudio) { Text("Explore Studio") }
    }
    Text("Footage sources", style = MaterialTheme.typography.titleMedium)
    WorkspaceCard {
        PlannedRow("Wikimedia Commons", "Open-license media · connection test available")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PlannedRow("Pixabay", "Video API · connection test available")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PlannedRow("Pexels", "Permitted creative scenes · connection test available")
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
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("Theme: " + mode.label) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ThemeMode.entries.forEach { option ->
                    DropdownMenuItem(text = { Text(option.label) }, onClick = {
                        onThemeChange(option); expanded = false
                    })
                }
            }
        }
        Text("Theme is saved on this device.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ApiSettings()
    WorkspaceCard {
        Text("StockFinder Pro", style = MaterialTheme.typography.titleMedium)
        Text("Version ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}")
        Text("API diagnostics · Development preview",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
