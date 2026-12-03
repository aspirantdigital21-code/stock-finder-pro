package com.techwadh.stockfinderpro.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.transfer.*
import com.techwadh.stockfinderpro.feature.player.PreviewRequest
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.providers.FootageProviders
import com.techwadh.stockfinderpro.providers.Provider
import com.techwadh.stockfinderpro.feature.transfers.DownloadChoice
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun LibraryScreen(catalog:MediaCatalog,modifier:Modifier=Modifier,openPreview:(PreviewRequest)->Unit,openEditor:(TransferRecord)->Unit,openMerge:(List<TransferRecord>)->Unit,openImageVideo:()->Unit,openTransfers:()->Unit) {
    var vaultOpen by rememberSaveable{mutableStateOf(false)}
    if(vaultOpen){MediaVaultPanel(onClose={vaultOpen=false},modifier=modifier);return}
    var referencesOpen by rememberSaveable{mutableStateOf(false)}
    if(referencesOpen){AssetReferencePanel(false,"",onClose={referencesOpen=false},modifier=modifier);return}
    val context=LocalContext.current.applicationContext
    val store=catalog.store
    val snapshot=catalog.snapshot
    val records=remember(snapshot) { snapshot.records.filter { it.id in snapshot.complete } }
    var deleteTarget by remember { mutableStateOf<TransferRecord?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val loading=!snapshot.ready
    var query by rememberSaveable { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val providers=remember(context){FootageProviders(SecureHttp(),PixabayCache(context))}
    var repair by remember { mutableStateOf<Footage?>(null) }
    var repairBusy by remember { mutableStateOf(false) }
    var repairMessage by remember { mutableStateOf("") }
    var credits by remember { mutableStateOf<String?>(null) }
    val bytes=snapshot.bytes
    val prefs=remember(context){context.getSharedPreferences("library_preferences_v1",Context.MODE_PRIVATE)}
    var favourites by remember(prefs){mutableStateOf(prefs.getStringSet("favourites",emptySet()).orEmpty().toSet())}
    var onlyFavourites by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf("Newest") }
    var sortMenu by remember { mutableStateOf(false) }
    val matching=remember(records,onlyFavourites,favourites,query) { records.filter{(!onlyFavourites||it.id in favourites) &&
        (it.title.contains(query,true)||it.creator.contains(query,true)||it.provider.label.contains(query,true))} }
    val visible=remember(matching,sort) { when(sort) {
        "Oldest" -> matching.sortedBy{it.created}
        "Title" -> matching.sortedBy{it.title.lowercase(Locale.ROOT)}
        "Resolution" -> matching.sortedByDescending{it.width.toLong()*it.height}
        else -> matching.sortedByDescending{it.created}
    }
    }
    LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=20.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item("library-header") { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text("Saved footage",style=MaterialTheme.typography.titleLarge)
    OutlinedButton(onClick={referencesOpen=true},modifier=Modifier.fillMaxWidth()){Text("Saved references · Video / Images / Audio")}
    OutlinedButton(onClick={vaultOpen=true},modifier=Modifier.fillMaxWidth()){Text("Media vault · Local images")}
    Button(onClick=openImageVideo,modifier=Modifier.fillMaxWidth()){Text("Image to video")}
    OutlinedButton(enabled=records.count{PreviewPolicy.compatibleMime(it.mime)}>=2,onClick={openMerge(records.filter{PreviewPolicy.compatibleMime(it.mime)})},modifier=Modifier.fillMaxWidth()){Text("Merge clips / audio")}
    Text("${records.size} clips · "+String.format(Locale.US,"%.1f MiB",bytes/1048576.0),style=MaterialTheme.typography.bodySmall)
    OutlinedTextField(value=query,onValueChange={query=it.take(100)},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Find downloaded clips")})
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        FilterChip(selected=onlyFavourites,onClick={onlyFavourites=!onlyFavourites},label={Text("Favourites")})
        Box {
            OutlinedButton(onClick={sortMenu=true}){Text(sort)}
            DropdownMenu(expanded=sortMenu,onDismissRequest={sortMenu=false}) {
                listOf("Newest","Oldest","Title","Resolution").forEach{option ->
                    DropdownMenuItem(text={Text(option)},onClick={sort=option;sortMenu=false})
                }
            }
        }
    }
    if(loading||repairBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(repairMessage.isNotBlank()) Text(repairMessage,style=MaterialTheme.typography.bodySmall)
    if(!loading&&records.isEmpty()) WorkspaceCard {
        Text("No saved footage")
        Text("Completed downloads appear here automatically.")
        Button(onClick=openTransfers){Text("Open Transfers")}
    }
    if(!loading&&records.isNotEmpty()&&visible.isEmpty()) Text("No matching clips")
        } }
        items(visible,key={it.id},contentType={"library-clip"}) { r ->
        WorkspaceCard(compact=true) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                LibraryThumbnail(store.video(r))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(r.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(r.provider.label+" · ${r.width}×${r.height}",style=MaterialTheme.typography.bodySmall)
                    Text(r.license,style=MaterialTheme.typography.bodySmall,maxLines=2)
                }
                TextButton(onClick={
                    favourites=if(r.id in favourites) favourites-r.id else favourites+r.id
                    prefs.edit().putStringSet("favourites",favourites.toSet()).apply()
                },contentPadding=PaddingValues(4.dp)) {
                    Text(if(r.id in favourites)"★" else "☆",modifier=Modifier.semantics{contentDescription=if(r.id in favourites)"Remove favourite" else "Add favourite"},style=MaterialTheme.typography.titleLarge)
                }
                TextButton(enabled=!deleting,onClick={deleteTarget=r},contentPadding=PaddingValues(2.dp),modifier=Modifier.widthIn(min=48.dp)){
                    Text("×",modifier=Modifier.semantics{contentDescription="Delete saved video"},color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.titleLarge)
                }
            }
            if(!PreviewPolicy.compatibleMime(r.mime)) Text("Original archive · compatible copy available when supplied.",style=MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                val playable=PreviewPolicy.compatibleMime(r.mime)
                if(playable) Button(onClick={openPreview(PreviewRequest(r.asFootage(),localFile=store.video(r)))},modifier=Modifier.weight(1.35f),contentPadding=PaddingValues(horizontal=4.dp,vertical=8.dp)){Text("Play offline",maxLines=1,style=MaterialTheme.typography.labelMedium)}
                else if(r.provider==Provider.WIKIMEDIA) Button(enabled=!repairBusy,onClick={
                    val existing=records.firstOrNull{it.provider==r.provider&&it.clipId==r.clipId&&PreviewPolicy.compatibleMime(it.mime)}
                    if(existing!=null) openPreview(PreviewRequest(existing.asFootage(),localFile=store.video(existing)))
                    else scope.launch {
                        repairBusy=true;repairMessage=""
                        try {
                            val clip=providers.wikimediaById(r.clipId)
                            if(clip==null||TransferPolicy.options(clip).none{PreviewPolicy.compatibleMime(it.mime)})
                                repairMessage="No compatible downloadable rendition available. Original remains saved; export it from Transfers."
                            else repair=clip
                        } catch(e:CancellationException){throw e}
                        catch(_:Exception){repairMessage="Could not check compatible copy. Check connection and retry."}
                        finally{repairBusy=false}
                    }
                }){Text("Playable copy")}
                else Text("Archive format",style=MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick={credits=r.id},modifier=if(playable)Modifier.weight(1f) else Modifier,contentPadding=PaddingValues(horizontal=4.dp,vertical=8.dp)){Text("Credits",maxLines=1,style=MaterialTheme.typography.labelMedium)}
                if(playable) TextButton(onClick={openEditor(r)},modifier=Modifier.weight(0.7f),contentPadding=PaddingValues(4.dp)){Text("Edit",maxLines=1)}
            }
        }
    }
    if(records.isNotEmpty()) item("library-footer") { TextButton(onClick=openTransfers){Text("Export from Transfers")} }
    }
    deleteTarget?.let { r ->
        AlertDialog(onDismissRequest={if(!deleting)deleteTarget=null},title={Text("Delete saved video?")},
            text={Text(r.title+"\n\nRemoves this private video, its credits and transfer record. Other renditions and exported copies stay. Studio selections may still reference the source.")},
            confirmButton={TextButton(enabled=!deleting,onClick={
                deleting=true
                scope.launch {
                    try {
                        repairMessage=withContext(Dispatchers.IO){store.deleteInactive(r.id)}
                        favourites=prefs.getStringSet("favourites",emptySet()).orEmpty().toSet()
                        catalog.refresh()
                    }catch(e:CancellationException){throw e}catch(_:Exception){repairMessage="Delete failed. Try again."}
                    finally{deleting=false;deleteTarget=null}
                }
            }){Text("Delete",color=MaterialTheme.colorScheme.error)}},
            dismissButton={TextButton(enabled=!deleting,onClick={deleteTarget=null}){Text("Cancel")}})
    }
    repair?.let { clip ->
        DownloadChoice(clip,onClose={repair=null},onQueued={repair=null;openTransfers()},compatibleOnly=true)
    }
    records.firstOrNull{it.id==credits}?.let { r ->
        AlertDialog(onDismissRequest={credits=null},title={Text("Creator & license")},
            text={Text("Creator: ${r.creator}\nLicense: ${r.license}\nSource: ${r.source}\n${r.credit}\n${r.restrictions}",maxLines=12)},
            confirmButton={TextButton(onClick={credits=null}){Text("Close")}})
    }
}

@Composable
private fun LibraryThumbnail(file:File) {
    var frame by remember(file.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file.path) { frame=LocalThumbnail.load(file) }
    Box(Modifier.width(108.dp).aspectRatio(16f/9).clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) {
        val bitmap=frame
        if(bitmap!=null) Image(bitmap.asImageBitmap(),contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
        else Text("Video",style=MaterialTheme.typography.labelSmall)
    }
}

private fun TransferRecord.asFootage()=Footage(provider,clipId,title,creator,source,null,0.0,license,licenseUrl,credit,restrictions,
    listOf(Rendition(url,width,height,bytes,mime,sha1)),sha1)
