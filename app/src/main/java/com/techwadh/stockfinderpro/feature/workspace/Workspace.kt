package com.techwadh.stockfinderpro.feature.workspace

import androidx.activity.compose.BackHandler
import com.techwadh.stockfinderpro.feature.studio.StudioOverlayHost
import com.techwadh.stockfinderpro.feature.studio.StudioScreen
import com.techwadh.stockfinderpro.feature.player.PreviewRequest
import com.techwadh.stockfinderpro.feature.player.ClipPreview
import androidx.compose.ui.platform.LocalContext
import com.techwadh.stockfinderpro.core.transfer.MediaCatalog
import com.techwadh.stockfinderpro.core.media.MediaClient
import coil.ImageLoader
import coil.disk.DiskCache
import java.util.concurrent.TimeUnit
import com.techwadh.stockfinderpro.feature.explore.Explore
import com.techwadh.stockfinderpro.feature.transfers.TransferScreen
import com.techwadh.stockfinderpro.feature.explore.SearchSession
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalConfiguration
import com.techwadh.stockfinderpro.feature.library.LibraryScreen
import com.techwadh.stockfinderpro.feature.library.LocalClipEditor
import com.techwadh.stockfinderpro.feature.library.LocalMergeEditor
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.*

@Composable
fun StockFinderWorkspace(search: SearchSession, studio: com.techwadh.stockfinderpro.feature.studio.StudioWorkspace, mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
    var selectedName by rememberSaveable { mutableStateOf(Destination.EXPLORE.name) }
    val selected = Destination.restore(selectedName)
    val holder=rememberSaveableStateHolder()
    val app=LocalContext.current.applicationContext
    val catalog=remember(app){MediaCatalog(app)}
    LaunchedEffect(catalog){catalog.observe()}
    val loader=remember(app){ImageLoader.Builder(app)
        .okHttpClient(MediaClient.create(thumbnails=true).newBuilder().callTimeout(18,TimeUnit.SECONDS).build())
        .diskCache { DiskCache.Builder().directory(app.cacheDir.resolve("footage_thumbs")).maxSizeBytes(32L*1024*1024).build() }
        .build()}
    DisposableEffect(loader){onDispose{loader.shutdown()}}
    val studioOverlay=remember{StudioOverlayHost()}
    val config=LocalConfiguration.current
    val landscape=config.screenWidthDp>config.screenHeightDp
    val useRail=config.screenWidthDp>=720&&config.screenHeightDp>=400
    BackHandler(enabled = selected != Destination.EXPLORE) { selectedName = Destination.EXPLORE.name }
    var preview by remember { mutableStateOf<PreviewRequest?>(null) }
    var editRecord by remember { mutableStateOf<TransferRecord?>(null) }
    var mergeRecords by remember { mutableStateOf<List<TransferRecord>?>(null) }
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
                    if(!landscape) Text(selected.subtitle+" · v"+BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            if(!useRail) Surface(color = MaterialTheme.colorScheme.surface,tonalElevation=3.dp) {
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
        Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if(useRail) NavigationRail(containerColor=MaterialTheme.colorScheme.surface) {
                Destination.entries.forEach { destination ->
                    NavigationRailItem(selected=selected==destination,onClick={selectedName=destination.name},
                        icon={DestinationGlyph(destination,if(selected==destination)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)},
                        label={Text(destination.label,maxLines=1,style=MaterialTheme.typography.labelSmall)})
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(),contentAlignment=Alignment.TopCenter) {
        if (selected == Destination.EXPLORE) {
            holder.SaveableStateProvider("explore") {
                Explore(search,loader,Modifier.fillMaxSize(),openTransfers={selectedName=Destination.TRANSFERS.name},openPreview={preview=it}) { selectedName = Destination.SETTINGS.name }
            }
        } else if(selected==Destination.LIBRARY||selected==Destination.TRANSFERS) {
            holder.SaveableStateProvider(selected.name) {
                val modifier=Modifier.widthIn(max=1000.dp).fillMaxSize()
                if(selected==Destination.LIBRARY) LibraryScreen(catalog,modifier,openPreview={preview=it},openEditor={editRecord=it},openMerge={mergeRecords=it}) { selectedName=Destination.TRANSFERS.name }
                else TransferScreen(catalog,modifier)
            }
        } else if(selected==Destination.SETTINGS) {
            holder.SaveableStateProvider("settings") { PremiumSettings(mode,onThemeChange,studio,catalog,Modifier.fillMaxSize()) }
        } else key(selected) {
            Column(Modifier.widthIn(max=1000.dp).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if(selected==Destination.LIBRARY||selected==Destination.TRANSFERS) 8.dp else 12.dp)) {
                when (selected) {
                    Destination.EXPLORE -> Unit
                    Destination.STUDIO -> StudioScreen(workspace=studio,loader=loader,openPreview={preview=it},openTransfers={selectedName=Destination.TRANSFERS.name},overlayHost=studioOverlay)
                    Destination.LIBRARY, Destination.TRANSFERS -> Unit
                    Destination.SETTINGS -> Unit
                }
                Spacer(Modifier.height(8.dp))
            }
        }
            }
        }
    }
    studioOverlay.content?.invoke()
    editRecord?.let { record -> LocalClipEditor(record,onClose={editRecord=null}) }
    mergeRecords?.let { records -> LocalMergeEditor(records,onClose={mergeRecords=null}) }
    preview?.let { request ->
        ClipPreview(request.clip,localFile=request.localFile,
            onDownload=request.onDownload?.let { action -> { variant -> preview=null;action(variant) } },
            trim=request.trim,onClose={preview=null})
    }
    }
}

