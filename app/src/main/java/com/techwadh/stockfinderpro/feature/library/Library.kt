package com.techwadh.stockfinderpro.feature.library

import androidx.compose.foundation.layout.*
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
    if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(!loading&&records.isEmpty()) WorkspaceCard {
        Text("No saved footage")
        Text("Completed downloads appear here automatically.")
        Button(onClick=openTransfers){Text("Open Transfers")}
    }
    val visible=records.filter{it.title.contains(query,true)||it.creator.contains(query,true)||it.provider.label.contains(query,true)}
    if(!loading&&records.isNotEmpty()&&visible.isEmpty()) Text("No matching clips")
    visible.forEach { r ->
        WorkspaceCard {
            Text(r.title,style=MaterialTheme.typography.titleMedium,maxLines=2)
            Text(r.provider.label+" · ${r.width}×${r.height} · "+r.extension,style=MaterialTheme.typography.bodySmall)
            Text(r.license,style=MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(onClick={chosen=r.id}){Text("Play offline")}
                OutlinedButton(onClick={credits=r.id}){Text("Credits")}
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
