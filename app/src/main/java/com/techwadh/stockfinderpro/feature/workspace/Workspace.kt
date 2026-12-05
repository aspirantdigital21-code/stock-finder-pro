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
import com.techwadh.stockfinderpro.feature.library.ImageVideoEditor
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import com.techwadh.stockfinderpro.feature.studio.LocalPanelBackEnabled
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.*

@Composable
fun StockFinderWorkspace(search: SearchSession, studio: com.techwadh.stockfinderpro.feature.studio.StudioWorkspace, mode: ThemeMode, onThemeChange: (ThemeMode) -> Unit, sharedLink:String?=null,onSharedLinkHandled:()->Unit={}) {
    var selectedName by rememberSaveable { mutableStateOf(Destination.EXPLORE.name) }
    var acceptedLink by remember { mutableStateOf<String?>(null) }
    var importId by remember { mutableIntStateOf(0) }
    val selected = Destination.restore(selectedName)
    val searchVisible = selected == Destination.SEARCH
    var retainBrowser by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(searchVisible) { if (!searchVisible && retainBrowser) focusManager.clearFocus(force = true) }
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
    val useRail=PremiumLayoutPolicy.useRail(config.screenWidthDp,config.screenHeightDp)
    val compact=landscape||PremiumLayoutPolicy.compactHeight(config.screenHeightDp)
    BackHandler(enabled = selected != Destination.EXPLORE) { selectedName = Destination.EXPLORE.name }
    var preview by remember { mutableStateOf<PreviewRequest?>(null) }
    var editRecord by remember { mutableStateOf<TransferRecord?>(null) }
    var imageVideoOpen by remember{mutableStateOf(false)}
    var mergeRecords by remember { mutableStateOf<List<TransferRecord>?>(null) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { WorkspaceHeader(selected,compact) },
        bottomBar = { if(!useRail) WorkspaceBottomNav(selected,compact){selectedName=it.name} }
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
        // Keep the browser at its normal size and position. Other tabs cover it rather than
        // moving, clipping, or recreating the Android WebView / PlayerView surface.
        if (searchVisible || retainBrowser) {
            val semanticsModifier = if (searchVisible) Modifier else Modifier.clearAndSetSemantics { }
            Box(Modifier.fillMaxSize().then(semanticsModifier), contentAlignment = Alignment.TopCenter) {
                CompositionLocalProvider(LocalPanelBackEnabled provides searchVisible) {
                    key(importId) {
                        com.techwadh.stockfinderpro.feature.urlsearch.UrlSearchScreen(
                            Modifier.widthIn(max=900.dp).fillMaxSize(), initialLink=acceptedLink,
                            onLinkConsumed={acceptedLink=null}, visible=searchVisible,
                            onBrowserSessionChanged={retainBrowser=it}
                        )
                    }
                }
            }
        }
        if (!searchVisible) {
        Box(Modifier.fillMaxSize().zIndex(1f).background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) { awaitPointerEvent() } }
            }, contentAlignment=Alignment.TopCenter) {
        if (selected == Destination.EXPLORE) {
            holder.SaveableStateProvider("explore") {
                Explore(search,loader,Modifier.fillMaxSize(),openTransfers={selectedName=Destination.TRANSFERS.name},openPreview={preview=it}) { selectedName = Destination.SETTINGS.name }
            }
        } else if(selected==Destination.LIBRARY||selected==Destination.TRANSFERS) {
            holder.SaveableStateProvider(selected.name) {
                val modifier=Modifier.widthIn(max=1000.dp).fillMaxSize()
                if(selected==Destination.LIBRARY) LibraryScreen(catalog,modifier,openPreview={preview=it},openEditor={editRecord=it},openMerge={mergeRecords=it},openImageVideo={imageVideoOpen=true}) { selectedName=Destination.TRANSFERS.name }
                else TransferScreen(catalog,modifier)
            }
        } else if(selected==Destination.SETTINGS) {
            holder.SaveableStateProvider("settings") { PremiumSettings(mode,onThemeChange,studio,catalog,Modifier.fillMaxSize()) }
        } else key(selected) {
            Column(Modifier.widthIn(max=1000.dp).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = PremiumTokens.pageGutter, vertical = PremiumTokens.sectionGap),
                verticalArrangement = Arrangement.spacedBy(if(selected==Destination.LIBRARY||selected==Destination.TRANSFERS) 8.dp else 12.dp)) {
                when (selected) {
                    Destination.EXPLORE, Destination.SEARCH -> Unit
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
        }
    }
    studioOverlay.content?.invoke()
    if(sharedLink!=null){
        AlertDialog(onDismissRequest=onSharedLinkHandled,title={Text("Open shared media link?")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(sharedLink,maxLines=3,overflow=TextOverflow.Ellipsis)
                Text("Load this address into Search. No network request runs until you confirm authorization and tap Find video. Replaces any current temporary Search session.")
            }
        },confirmButton={TextButton(onClick={acceptedLink=sharedLink;importId++;selectedName=Destination.SEARCH.name;onSharedLinkHandled()}){Text("Open in Search")}},dismissButton={TextButton(onClick=onSharedLinkHandled){Text("Cancel")}})
    }
    editRecord?.let { record -> LocalClipEditor(record,onClose={editRecord=null}) }
    mergeRecords?.let { records -> LocalMergeEditor(records,onClose={mergeRecords=null}) }
    if(imageVideoOpen)ImageVideoEditor(loader,onClose={imageVideoOpen=false})
    preview?.let { request ->
        ClipPreview(request.clip,localFile=request.localFile,
            onDownload=request.onDownload?.let { action -> { variant -> preview=null;action(variant) } },
            trim=request.trim,onClose={preview=null})
    }
    }
}

