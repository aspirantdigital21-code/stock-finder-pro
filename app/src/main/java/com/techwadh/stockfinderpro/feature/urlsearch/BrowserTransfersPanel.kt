package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun BrowserTransfersPanel(modifier:Modifier=Modifier) {
    val context=LocalContext.current
    val app=context.applicationContext
    val scope=rememberCoroutineScope()
    val entries by BrowserTransferBridge.transfers.collectAsState()
    var collapsed by remember { mutableStateOf(emptySet<String>()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<BrowserTransferItem?>(null) }
    var rename by remember { mutableStateOf<BrowserTransferItem?>(null) }
    var name by remember { mutableStateOf("") }
    var delete by remember { mutableStateOf<BrowserTransferItem?>(null) }
    var editing by remember { mutableStateOf<PreparedLocalMedia?>(null) }
    LaunchedEffect(app){ withContext(Dispatchers.IO){BrowserTransferBridge.load(app)} }
    fun operate(action:suspend ()->Unit) {
        if(busy)return
        busy=true
        scope.launch {
            try { action() }
            catch(cancel:CancellationException){throw cancel}
            catch(error:Exception){message=error.message ?: "Operation failed"}
            finally { busy=false }
        }
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/*")){ uri ->
        val item=pending;pending=null
        if(uri!=null && item!=null) operate {
            withContext(Dispatchers.IO){
                val file=requireNotNull(item.file)
                check(hashLocalMedia(file,item.bytes)==item.sha256) { "Media integrity check failed" }
                context.contentResolver.openOutputStream(uri,"w")!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            }
            message="Export complete"
        }
    }
    val editor=editing
    if(editor!=null){
        Box(modifier){UrlCreativeEditor(editor,onClose={editing=null})}
        return
    }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Browser transfers",style=MaterialTheme.typography.titleMedium)
        Text("Private clips grouped by original video. Export only when needed.",style=MaterialTheme.typography.bodySmall)
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
        if(entries.isEmpty()) WorkspaceCard { Text("No browser clips yet");Text("Open a detected video and use Set IN / Set OUT / Clip MP4.") }
        val groups=entries.groupBy{it.sourceKey}.entries.toList()
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(groups,key={it.key}) { group ->
                WorkspaceCard {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(group.value.first().sourceLabel,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text("${group.value.size} clips · ${group.value.count{it.state==DownloadTaskState.COMPLETED}} saved",style=MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick={collapsed=if(group.key in collapsed)collapsed-group.key else collapsed+group.key}) {Text(if(group.key in collapsed)"Open" else "Collapse")}
                    }
                    if(group.key !in collapsed) group.value.forEach { item ->
                        HorizontalDivider()
                        Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
                        if(item.clipLabel.isNotBlank()){
                            val marks=item.clipLabel.split("-").mapNotNull{it.toLongOrNull()}
                            if(marks.size==2) Text(String.format(Locale.US,"IN %.2fs · OUT %.2fs",marks[0]/1000.0,marks[1]/1000.0),style=MaterialTheme.typography.labelSmall)
                        }
                        Text(item.status,style=MaterialTheme.typography.bodySmall)
                        when(item.state) {
                            DownloadTaskState.QUEUED,DownloadTaskState.RUNNING -> {
                                val pct=Regex("(\\d{1,3})%").find(item.status)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                if(pct!=null)LinearProgressIndicator(progress={pct.coerceIn(0,100)/100f},modifier=Modifier.fillMaxWidth())
                                else LinearProgressIndicator(Modifier.fillMaxWidth())
                                TextButton(onClick={BrowserTransferBridge.cancel(item.id);message="Cancellation requested"}){Text("Cancel")}
                            }
                            DownloadTaskState.FAILED -> Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Button(onClick={message=if(BrowserTransferBridge.requestRetry(item.id))"Retry queued" else "Open source again to retry"}){Text("Retry")}
                                TextButton(onClick={BrowserTransferBridge.discardFailed(item.id)}){Text("Dismiss")}
                            }
                            DownloadTaskState.COMPLETED -> {
                                Text(String.format(Locale.US,"%.1f MB",item.bytes/1048576.0),style=MaterialTheme.typography.labelSmall)
                                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                    Button(enabled=!busy,onClick={operate{editing=withContext(Dispatchers.IO){item.editorInput()}}}){Text("Preview / Edit")}
                                    OutlinedButton(enabled=!busy,onClick={pending=item;export.launch(BrowserTransferPolicy.fileName(item.title,item.extension))}){Text("Export")}
                                    TextButton(enabled=!busy,onClick={rename=item;name=item.title}){Text("Rename")}
                                    TextButton(enabled=!busy,onClick={operate{
                                        val local=requireNotNull(item.file)
                                        val uri=FileProvider.getUriForFile(context,context.packageName+".browserfiles",local)
                                        val intent=Intent(Intent.ACTION_SEND).setType(item.mime).putExtra(Intent.EXTRA_STREAM,uri)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        intent.clipData=ClipData.newUri(context.contentResolver,"Browser clip",uri)
                                        context.startActivity(Intent.createChooser(intent,"Share clip"))
                                    }}){Text("Share")}
                                    TextButton(enabled=!busy,onClick={delete=item}){Text("Delete",color=MaterialTheme.colorScheme.error)}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    rename?.let{item->
        AlertDialog(onDismissRequest={rename=null},title={Text("Rename clip")},text={OutlinedTextField(name,{name=it},singleLine=true,label={Text("Clip name")})},
            confirmButton={TextButton(enabled=name.isNotBlank(),onClick={rename=null;operate{withContext(Dispatchers.IO){BrowserTransferBridge.rename(item.id,name)};message="Renamed"}}){Text("Save")}},
            dismissButton={TextButton(onClick={rename=null}){Text("Cancel")}})
    }
    delete?.let{item->
        AlertDialog(onDismissRequest={delete=null},title={Text("Delete private clip?")},text={Text("Only this clip is removed. Exported files and other clips are unchanged.")},
            confirmButton={TextButton(onClick={delete=null;operate{withContext(Dispatchers.IO){BrowserTransferBridge.delete(item.id)};message="Clip deleted"}}){Text("Delete",color=MaterialTheme.colorScheme.error)}},
            dismissButton={TextButton(onClick={delete=null}){Text("Cancel")}})
    }
}
