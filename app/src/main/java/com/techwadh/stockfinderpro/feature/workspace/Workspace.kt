package com.techwadh.stockfinderpro.feature.workspace

import androidx.activity.compose.BackHandler
import com.techwadh.stockfinderpro.feature.player.PreviewRequest
import com.techwadh.stockfinderpro.feature.player.ClipPreview
import androidx.compose.ui.platform.LocalContext
import com.techwadh.stockfinderpro.feature.explore.Explore
import com.techwadh.stockfinderpro.feature.transfers.TransferScreen
import com.techwadh.stockfinderpro.feature.explore.SearchSession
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalConfiguration
import com.techwadh.stockfinderpro.feature.library.LibraryScreen
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.*

@Composable
fun StockFinderWorkspace(search: SearchSession, mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
    var selectedName by rememberSaveable { mutableStateOf(Destination.EXPLORE.name) }
    val selected = Destination.restore(selectedName)
    val holder=rememberSaveableStateHolder()
    val landscape=LocalConfiguration.current.screenWidthDp>LocalConfiguration.current.screenHeightDp
    BackHandler(enabled = selected != Destination.EXPLORE) { selectedName = Destination.EXPLORE.name }
    var preview by remember { mutableStateOf<PreviewRequest?>(null) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp, vertical = if(landscape) 4.dp else 12.dp)) {
                    if(!landscape) Text("TECHWADH / MEDIA", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                    Text(if (selected == Destination.EXPLORE) "StockFinder Pro" else selected.label,
                        style = MaterialTheme.typography.headlineSmall)
                    if(!landscape) Text(selected.subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 4.dp, vertical = 4.dp).selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically) {
                    Destination.entries.forEach { destination ->
                        val active = selected == destination
                        Column(Modifier.weight(1f).heightIn(min = if(landscape) 48.dp else 60.dp)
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
        if (selected == Destination.EXPLORE) {
            holder.SaveableStateProvider("explore") {
                Explore(search,Modifier.padding(padding).consumeWindowInsets(padding),openTransfers={selectedName=Destination.TRANSFERS.name},openPreview={preview=it}) { selectedName = Destination.SETTINGS.name }
            }
        } else key(selected) {
            Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (selected) {
                    Destination.EXPLORE -> Unit
                    Destination.STUDIO -> StudioScreen()
                    Destination.LIBRARY -> LibraryScreen(openPreview={preview=it}) { selectedName=Destination.TRANSFERS.name }
                    Destination.TRANSFERS -> TransferScreen()
                    Destination.SETTINGS -> SettingsScreen(mode, onThemeChange)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    preview?.let { request ->
        ClipPreview(request.clip,localFile=request.localFile,
            onDownload=request.onDownload?.let { action -> { variant -> preview=null;action(variant) } },
            onClose={preview=null})
    }
    }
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
        Text("Search, preview & transfers · Development preview",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
