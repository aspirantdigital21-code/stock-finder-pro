package com.techwadh.stockfinderpro.feature.library

import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.transfer.*
import com.techwadh.stockfinderpro.feature.player.ClipPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun LibraryScreen(openTransfers:()->Unit) {
    val context=LocalContext.current.applicationContext
    val store=remember(context){TransferStore(context)}
    val work by remember(store){store.manager.getWorkInfosByTagFlow(TransferStore.TAG)}.collectAsState(emptyList())
    var records by remember { mutableStateOf(emptyList<TransferRecord>()) }
    var loading by remember { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var credits by remember { mutableStateOf<String?>(null) }
    var bytes by remember { mutableLongStateOf(0L) }
    val prefs=remember(context){context.getSharedPreferences("library_preferences_v1",Context.MODE_PRIVATE)}
    var favourites by remember(prefs){mutableStateOf(prefs.getStringSet("favourites",emptySet()).orEmpty().toSet())}
    var onlyFavourites by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf("Newest") }
    var sortMenu by remember { mutableStateOf(false) }
    LaunchedEffect(work) {
        val snapshot=withContext(Dispatchers.IO){
            val all=store.records().filter{store.verified(it)}
            all to all.sumOf{store.video(it).length()}
        }
        records=snapshot.first;bytes=snapshot.second;loading=false
    }
    Text("Saved footage",style=MaterialTheme.typography.titleLarge)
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
    if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(!loading&&records.isEmpty()) WorkspaceCard {
        Text("No saved footage")
        Text("Completed downloads appear here automatically.")
        Button(onClick=openTransfers){Text("Open Transfers")}
    }
    val matching=records.filter{(!onlyFavourites||it.id in favourites) &&
        (it.title.contains(query,true)||it.creator.contains(query,true)||it.provider.label.contains(query,true))}
    val visible=when(sort) {
        "Oldest" -> matching.sortedBy{it.created}
        "Title" -> matching.sortedBy{it.title.lowercase(Locale.ROOT)}
        "Resolution" -> matching.sortedByDescending{it.width.toLong()*it.height}
        else -> matching.sortedByDescending{it.created}
    }
    if(!loading&&records.isNotEmpty()&&visible.isEmpty()) Text("No matching clips")
    visible.forEach { r -> key(r.id) {
        WorkspaceCard {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                LibraryThumbnail(store.video(r))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(r.title,style=MaterialTheme.typography.titleSmall,maxLines=2)
                    Text(r.provider.label+" · ${r.width}×${r.height}",style=MaterialTheme.typography.bodySmall)
                    Text(r.license,style=MaterialTheme.typography.bodySmall,maxLines=2)
                }
            }
            TextButton(onClick={
                favourites=if(r.id in favourites) favourites-r.id else favourites+r.id
                prefs.edit().putStringSet("favourites",favourites.toSet()).apply()
            }){Text(if(r.id in favourites)"★ Favourite" else "☆ Add favourite")}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(onClick={chosen=r.id}){Text("Play offline")}
                OutlinedButton(onClick={credits=r.id}){Text("Credits")}
            }
        }
    }
    }
    records.firstOrNull{it.id==chosen}?.let { r ->
        val clip=Footage(r.provider,r.clipId,r.title,r.creator,r.source,null,0.0,r.license,r.licenseUrl,r.credit,r.restrictions,
            listOf(Rendition(r.url,r.width,r.height,r.bytes,r.mime,r.sha1)),r.sha1)
        ClipPreview(clip,localFile=store.video(r)){chosen=null}
    }
    records.firstOrNull{it.id==credits}?.let { r ->
        AlertDialog(onDismissRequest={credits=null},title={Text("Creator & license")},
            text={Text("Creator: ${r.creator}\nLicense: ${r.license}\nSource: ${r.source}\n${r.credit}\n${r.restrictions}",maxLines=12)},
            confirmButton={TextButton(onClick={credits=null}){Text("Close")}})
    }
    if(records.isNotEmpty()) TextButton(onClick=openTransfers){Text("Export from Transfers")}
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
