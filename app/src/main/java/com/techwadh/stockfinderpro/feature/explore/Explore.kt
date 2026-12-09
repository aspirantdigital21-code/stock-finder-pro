package com.techwadh.stockfinderpro.feature.explore

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.techwadh.stockfinderpro.feature.player.PreviewRequest
import androidx.compose.ui.platform.LocalConfiguration
import com.techwadh.stockfinderpro.feature.transfers.DownloadChoice
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import coil.request.ImageRequest
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumPresentationTokens
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumSurface
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import com.techwadh.stockfinderpro.core.assets.SourceRoute

@Composable
fun Explore(session:SearchSession,loader:ImageLoader,modifier:Modifier=Modifier,openTransfers:()->Unit,openPreview:(PreviewRequest)->Unit,openSettings:()->Unit) {
    val context=LocalContext.current
    var routeName by rememberSaveable{mutableStateOf("VIDEO")}
    val route=SourceRoute.entries.firstOrNull{it.name==routeName}
    fun backToDirectory(){routeName="DIRECTORY"}
    if(routeName=="DIRECTORY"){
        SourceDirectoryPanel(onClose={routeName="VIDEO"},onRoute={routeName=it.name},modifier=modifier);return
    }
    when(route){
        SourceRoute.HERITAGE->{HeritageCatalogScreen(session.query,onClose={backToDirectory()},onSettings=openSettings,modifier=modifier);return}
        SourceRoute.AUDIO->{AudioDiscoveryScreen(session.query,onClose={backToDirectory()},modifier=modifier);return}
        SourceRoute.IMAGES->{OpenverseImagesScreen(session.query,onClose={backToDirectory()},modifier=modifier);return}
        SourceRoute.ARCHIVE->{ArchiveCatalogScreen(session.query,onClose={backToDirectory()},modifier=modifier);return}
        SourceRoute.SCIENCE->{ScienceCatalogScreen(session.query,onClose={backToDirectory()},modifier=modifier);return}
        else->Unit
    }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var preferredUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var downloadKey by rememberSaveable { mutableStateOf<String?>(null) }
    var compact by rememberSaveable { mutableStateOf(true) }
    var recentOpen by remember { mutableStateOf(false) }
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    if(!session.ready) {
        Box(modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
        return
    }
    val gridState=rememberLazyGridState()
    LazyVerticalGrid(columns=GridCells.Adaptive(if(compact) 150.dp else 300.dp),state=gridState,
        modifier=modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=PremiumPresentationTokens.gutter,vertical=PremiumPresentationTokens.sectionGap),
        verticalArrangement=Arrangement.spacedBy(14.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        item(span={ GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.sectionGap)) {
                OutlinedTextField(value=session.query,onValueChange=session::changeQuery,enabled=!session.busy,
                    singleLine=true,modifier=Modifier.fillMaxWidth().onFocusChanged{if(it.isFocused)recentOpen=true},label={Text("Search footage")},
                     shape=MaterialTheme.shapes.large,
                     colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface,
                         unfocusedContainerColor=MaterialTheme.colorScheme.surface,
                         disabledContainerColor=MaterialTheme.colorScheme.surface,
                         unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant),
                    trailingIcon={TextButton(enabled=!session.busy,onClick={recentOpen=!recentOpen}){Text("Recent",style=MaterialTheme.typography.labelSmall)}})
                if(recentOpen && !session.busy) {
                    WorkspaceCard(compact=true) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Text("Recent searches",style=MaterialTheme.typography.titleSmall)
                            Row { TextButton(enabled=session.history.isNotEmpty(),onClick=session::clearHistory){Text("Clear")}; TextButton(onClick={recentOpen=false}){Text("Close")} }
                        }
                        if(session.history.isEmpty()) Text("No recent searches yet. Search to add a keyword.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            session.history.take(5).forEach { keyword ->
                                AssistChip(onClick={session.changeQuery(keyword);recentOpen=false;focus.clearFocus();keyboard?.hide();filtersOpen=false;session.start()},
                                    label={Text(keyword,maxLines=1,overflow=TextOverflow.Ellipsis)},modifier=Modifier.widthIn(max=160.dp),shape=MaterialTheme.shapes.medium)
                            }
                        }
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap),verticalAlignment=Alignment.CenterVertically) {
                    Button(onClick={recentOpen=false;focus.clearFocus();keyboard?.hide();filtersOpen=false;session.start()},enabled=!session.busy && session.query.isNotBlank(),modifier=Modifier.weight(1f).heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium) { Text("Search") }
                    if(session.busy) OutlinedButton(onClick=session::cancel,modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium) { Text("Cancel") }
                    else OutlinedButton(onClick={filtersOpen=!filtersOpen},modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium) { Text("Filters") }
                }
                PremiumSurface(modifier=Modifier.fillMaxWidth(),emphasized=true){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Column(Modifier.weight(1f)){
                            Text("Media source directory",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface)
                            Text("Video · Images · Audio · Source access & rights",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(enabled=!session.busy,onClick={focus.clearFocus();keyboard?.hide();routeName="DIRECTORY"}){Text("Browse")}
                    }
                }
                Text(session.filters.source.label+" · "+session.filters.quality.label+" · "+session.filters.orientation.label,
                    color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                if(filtersOpen) {
                    WorkspaceCard(compact=true) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { Choice("Source",Source.entries,session.filters.source,{it.label},!session.busy) { session.changeFilters(session.filters.copy(source=it)) } }
                            Box(Modifier.weight(1f)) { Choice("Orientation",Orientation.entries,session.filters.orientation,{it.label},!session.busy) { session.changeFilters(session.filters.copy(orientation=it)) } }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { Choice("Quality",Quality.entries,session.filters.quality,{it.label},!session.busy) { session.changeFilters(session.filters.copy(quality=it)) } }
                            Box(Modifier.weight(1f)) { Choice("Duration",DurationFilter.entries,session.filters.duration,{it.label},!session.busy) { session.changeFilters(session.filters.copy(duration=it)) } }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { Choice("License",LicenseFilter.entries,session.filters.license,{it.label},!session.busy) { session.changeFilters(session.filters.copy(license=it)) } }
                            Box(Modifier.weight(1f)) { Choice("Sort (new results)",Sort.entries,session.filters.sort,{it.label},!session.busy) { session.changeFilters(session.filters.copy(sort=it)) } }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            TextButton(enabled=!session.busy,onClick={session.changeFilters(Filters())}) {Text("Reset")}
                            TextButton(onClick={filtersOpen=false}){Text("Done")}
                        }
                        Text("Applies on next search.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if(session.busy) LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                Text(session.status,style=MaterialTheme.typography.titleMedium)
                session.notices.distinct().forEach { Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                if(session.filters.source in listOf(Source.ALL,Source.PEXELS)||session.results.any{it.provider==Provider.PEXELS}) TextButton(onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.pexels.com")))}}){Text("Videos provided by Pexels · Creative use") }
                if(!session.started || session.notices.any { it.contains("API key") }) TextButton(onClick=openSettings) {Text("API settings")}
                if(session.providerSummary.isNotBlank()) Text(session.providerSummary,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(session.results.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        Text(Provider.entries.joinToString(" · "){p->p.label+" "+session.results.count{it.provider==p}},Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick={compact=!compact}) { Text(if(compact) "List" else "Grid") }
                    }
                }
            }
        }
        items(session.results,key={it.key},contentType={"footage"}) { clip ->
            Card(onClick={detailKey=clip.key},shape=PremiumPresentationTokens.cardShape,
                 border=BorderStroke(PremiumPresentationTokens.borderWidth,MaterialTheme.colorScheme.outlineVariant),
                colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f/9).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) {
                    var thumbState by remember(clip.thumbnail) { mutableStateOf("Loading preview…") }
                    Text(if(clip.thumbnail==null) "No thumbnail supplied" else thumbState,
                        style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(clip.thumbnail!=null) AsyncImage(model=remember(context,clip.thumbnail){ImageRequest.Builder(context).data(clip.thumbnail).crossfade(false).build()},
                        imageLoader=loader,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit,
                        onState={ state -> thumbState=when(state) {
                            is AsyncImagePainter.State.Error -> "Thumbnail unavailable"
                            is AsyncImagePainter.State.Success -> ""
                            else -> "Loading preview…"
                        } })
                }
                Column(Modifier.padding(horizontal=10.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(clip.title,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(clip.provider.label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Medium)
                    Text("${clip.best?.let { "${it.width}×${it.height}" } ?: "Size unknown"} · ${if(clip.duration>0) "${clip.duration.toInt()}s" else "Duration unknown"}",
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(clip.license,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text("By "+clip.creator,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        if(session.started) item(span={GridItemSpan(maxLineSpan)}) {
            Column(verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap)) {
                if(session.busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                    Text(session.status,style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick=session::cancel){Text("Cancel")}
                } else if(session.windowFull) {
                    Text("Gallery memory limit reached. More provider pages remain. Continue in a fresh gallery window; saved downloads are unaffected.",style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick=session::nextWindow,modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium) {Text("Next result window (clear gallery)")}
                } else if(session.canLoad) {
                    OutlinedButton(onClick=session::more,modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium) {Text(if(session.failedPage)"Retry / Load more" else "Load more")}
                } else Text("No more accessible pages for this search and filters. Try a different keyword.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val shortWindow=LocalConfiguration.current.screenHeightDp<420
    session.results.firstOrNull{it.key==detailKey}?.let { clip ->
        AlertDialog(onDismissRequest={detailKey=null},shape=MaterialTheme.shapes.extraLarge,
             containerColor=MaterialTheme.colorScheme.surface,title={Text(clip.title,maxLines=if(shortWindow)1 else 2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)},
            text={
                Column(Modifier.heightIn(max=(LocalConfiguration.current.screenHeightDp.dp-160.dp).coerceIn(72.dp,300.dp)).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(clip.provider.label+" · "+clip.creator,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    Text("License: "+clip.license,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium)
                    AssetRightsPanel(clip)
                    if(clip.credit.isNotBlank()) Text("Credit: "+clip.credit,style=MaterialTheme.typography.bodyMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                    if(clip.restrictions.isNotBlank()) Text("Restrictions: "+clip.restrictions,style=MaterialTheme.typography.bodyMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                    Text("Available renditions: "+clip.renditions.joinToString { "${it.width}×${it.height}" }.take(250),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick={runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }}) {Text("Open source")}
                    Button(onClick={detailKey=null;preferredUrl=null;downloadKey=clip.key},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium) {Text(if(clip.provider==Provider.PEXELS)"Save creative asset" else "Download")}
                    Text("Review the source license before reuse.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton={TextButton(onClick={detailKey=null;openPreview(PreviewRequest(clip,onDownload={ variant -> preferredUrl=variant.url;downloadKey=clip.key }))}) {Text("Preview")}},
            dismissButton={TextButton(onClick={detailKey=null}) {Text("Close")}})
    }
    session.results.firstOrNull{it.key==downloadKey}?.let { DownloadChoice(it,onClose={downloadKey=null;preferredUrl=null},onQueued={downloadKey=null;preferredUrl=null;openTransfers()},preferredUrl=preferredUrl) }
}

@Composable
private fun <T> Choice(label:String,options:List<T>,selected:T,display:(T)->String,enabled:Boolean,onSelect:(T)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton(enabled=enabled,onClick={expanded=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium,contentPadding=PaddingValues(horizontal=8.dp,vertical=6.dp)) {Text(display(selected),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)}
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                options.forEach { value -> DropdownMenuItem(text={Text(display(value),style=MaterialTheme.typography.bodyMedium)},onClick={onSelect(value);expanded=false}) }
            }
        }
    }
}
