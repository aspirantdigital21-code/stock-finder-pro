package com.techwadh.stockfinderpro.feature.transfers

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.transfer.*
import com.techwadh.stockfinderpro.providers.Provider
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

private fun size(n:Long):String=if(n<=0) "Unknown size" else String.format(Locale.US,"%.1f MB",n/1048576.0)

@Composable
fun DownloadChoice(clip:Footage,onClose:()->Unit,onQueued:()->Unit,preferredUrl:String?=null,compatibleOnly:Boolean=false) {
    val context=LocalContext.current.applicationContext
    val store=remember(context){TransferStore(context)}
    val options=remember(clip,compatibleOnly){TransferPolicy.options(clip).filter{!compatibleOnly||PreviewPolicy.compatibleMime(it.mime)}}
    var choice by remember(clip,preferredUrl,compatibleOnly){mutableStateOf(TransferPolicy.preferred(clip,preferredUrl)?.takeIf{it in options})}
    var expanded by remember { mutableStateOf(false) }
    var acknowledged by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    AlertDialog(onDismissRequest={if(!busy) onClose()},title={Text(if(clip.provider==Provider.PEXELS)"Save creative asset" else "Download clip")},
        text={
            Column(Modifier.heightIn(max=(LocalConfiguration.current.screenHeightDp.dp-145.dp).coerceIn(76.dp,340.dp)).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(clip.license)
                if(clip.restrictions.isNotBlank()) Text(clip.restrictions,maxLines=3)
                if(options.isEmpty()) Text("No supported file within the 512 MiB download limit.")
                else {
                    Box {
                        OutlinedButton(enabled=!busy,onClick={expanded=true}) {
                            Text(choice?.let { "${it.width}×${it.height} · "+size(it.bytes) } ?: "Select quality")
                        }
                        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                            options.forEach { option ->
                                DropdownMenuItem(text={Text("${option.width}×${option.height} · ${TransferPolicy.extension(option.mime)} · "+size(option.bytes)+(if(PreviewPolicy.compatibleMime(option.mime))"" else " · archive only"))},
                                    onClick={choice=option;expanded=false})
                            }
                        }
                    }
                    if(choice?.let{!PreviewPolicy.compatibleMime(it.mime)}==true)
                        Text("Original OGV: may not play in this app. Export for use in a compatible player.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                    Row {
                        Checkbox(checked=acknowledged,onCheckedChange={acknowledged=it},enabled=!busy)
                        Text("I will review the source license and use this clip only as permitted.",style=MaterialTheme.typography.bodySmall)
                    }
                }
                Text(if(clip.provider==Provider.PEXELS)"Private Library asset for editing and projects. Original video export is disabled; retain Pexels credits." else "Saved privately first. Export the file and credits from Transfers.",style=MaterialTheme.typography.bodySmall)
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton={TextButton(enabled=choice!=null&&acknowledged&&!busy,onClick={
            val selected=choice ?: return@TextButton
            busy=true
            scope.launch {
                try { withContext(Dispatchers.IO){store.add(clip,selected)};onQueued() }
                catch(e:CancellationException){throw e}
                catch(_:Exception){message="Could not queue download. Check storage or transfer limit."}
                finally {busy=false}
            }
        }){Text(if(clip.provider==Provider.PEXELS)"Save asset" else "Queue download")}},
        dismissButton={TextButton(enabled=!busy,onClick=onClose){Text("Close")}})
}

@Composable
fun TransferScreen(catalog:MediaCatalog,modifier:Modifier=Modifier) {
    val context=LocalContext.current
    val store=catalog.store
    val infos=catalog.infos
    val snapshot=catalog.snapshot
    val records=snapshot.records
    val complete=snapshot.complete
    val infoById=remember(infos){infos.associateBy{it.id}}
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<File?>(null) }
    var filter by rememberSaveable { mutableStateOf("All") }
    val browserItems = com.techwadh.stockfinderpro.feature.urlsearch.BrowserTransferBridge.items
    } else {
        val visible=records.filter { r ->
            val state=infoById[r.workId]?.state
            val done=r.id in complete
            (showHidden||r.id !in hidden||!done)&&when(filter){
                "Active" -> !done&&state!=null&&!state.isFinished
                "Completed" -> done
                "Failed / paused" -> !done&&(state==null||state.isFinished)
                else -> true
            }
        }
        LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=20.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            item("transfer-header") { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Downloads",style=MaterialTheme.typography.titleLarge)
        Text("One clip per confirmation · Pexels originals stay in the private creative Library.",style=MaterialTheme.typography.bodySmall)
        if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall)
        if(!snapshot.ready) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(snapshot.ready&&records.isEmpty()) WorkspaceCard {
            Text("No transfers yet",style=MaterialTheme.typography.titleMedium)
            Text("Search for footage and choose Download in clip details.")
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            listOf("All","Browser","Active","Completed","Failed / paused").forEach { option ->
                FilterChip(selected=filter==option,onClick={filter=option},label={Text(option,style=MaterialTheme.typography.labelSmall)})
            }
        }
        if(hidden.isNotEmpty())TextButton(onClick={showHidden=!showHidden}){Text(if(showHidden)"Hide archived history" else "Show hidden history ("+hidden.size+")")}
        if(records.isNotEmpty()&&visible.isEmpty())Text("No transfers in this view.")
            } }
            items(visible,key={it.id},contentType={"transfer-clip"}) { r ->
            val info=infoById[r.workId]
            val done=r.id in complete
            val active=info!=null && !info.state.isFinished && !done
            val downloaded=info?.progress?.getLong("done",0) ?: 0L
            val total=info?.progress?.getLong("total",0) ?: 0L
            val speed=info?.progress?.getLong("speed",0) ?: 0L
            WorkspaceCard(compact=true) {
                Text(r.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(r.provider.label+" · ${r.width}×${r.height} · "+r.extension,style=MaterialTheme.typography.bodySmall)
                Text(when {
                    done -> "Completed · integrity checked"
                    info?.state==WorkInfo.State.RUNNING -> "Downloading"
                    info?.state==WorkInfo.State.ENQUEUED -> "Queued / waiting for network"
                    info?.state==WorkInfo.State.CANCELLED -> "Paused or cancelled"
                    info?.state==WorkInfo.State.FAILED -> info.outputData.getString("message") ?: "Failed"
                    else -> "Not active · retry available"
                },style=MaterialTheme.typography.bodyMedium,color=if(done)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                if(active) {
                    if(total>0) LinearProgressIndicator(progress={ (downloaded.toDouble()/total).toFloat().coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(downloaded>0) Text(size(downloaded)+(if(total>0)" / "+size(total) else ""),style=MaterialTheme.typography.bodySmall)
                    if(speed>0) Text("${speed/1024} KB/s"+if(total>downloaded) " · ~${(total-downloaded)/speed}s remaining" else "",style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled=!busy,onClick={operate {withContext(Dispatchers.IO){store.cancel(r)};"Paused · retry to continue when supported"}}){Text("Pause / Cancel")}
                } else if(done) {
                    if(!PreviewPolicy.compatibleMime(r.mime)) Text("Original archive format · in-app playback not supported",style=MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    if(TransferPolicy.canExportOriginal(r.provider)) Button(enabled=!busy,onClick={
                        pending=store.video(r);busy=true
                        when(r.extension) { "mp4"->mp4.launch(r.filename); "webm"->webm.launch(r.filename); else->ogv.launch(r.filename) }
                    }){Text("Export video")}
                    OutlinedButton(enabled=!busy,onClick={pending=store.credits(r);busy=true;credits.launch(r.filename.substringBeforeLast('.')+"_credits.txt")}){Text("Export credits")}
                    }
                    if(r.provider==Provider.PEXELS)Text("Creative asset · open Library to edit. No original export.",style=MaterialTheme.typography.labelSmall)
                    TextButton(enabled=!busy,onClick={
                        hidden=if(r.id in hidden)hidden-r.id else hidden+r.id
                        prefs.edit().putStringSet("hidden",hidden.toSet()).apply()
                    }){Text(if(r.id in hidden)"Restore history" else "Hide history · keep file",style=MaterialTheme.typography.labelSmall)}
                } else {
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        Button(enabled=!busy,onClick={operate {withContext(Dispatchers.IO){store.retry(r)}}}){Text("Resume / Retry")}
                        TextButton(enabled=!busy,onClick={discard=r}){Text("Discard",color=MaterialTheme.colorScheme.error)}
                    }
                }
            }
        } }
    }
    val prefs=remember(context.applicationContext){context.getSharedPreferences("transfer_visibility_v1",android.content.Context.MODE_PRIVATE)}
    var hidden by remember { mutableStateOf(prefs.getStringSet("hidden",emptySet()).orEmpty().toSet()) }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var discard by remember { mutableStateOf<TransferRecord?>(null) }
    val scope=rememberCoroutineScope()
    fun export(uri:Uri?) {
        val file=pending
        pending=null
        if(uri==null || file==null) {busy=false;return}
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output=context.contentResolver.openOutputStream(uri,"w") ?: error("No output stream")
                    output.use { out -> file.inputStream().use { input -> input.copyTo(out) } }
                }
                message="Export complete"
            } catch(e:CancellationException){throw e}
            catch(_:Exception){message="Export failed. Remove any incomplete destination file."}
            finally {busy=false}
        }
    }
    val mp4=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){export(it)}
    val webm=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/webm")){export(it)}
    val ogv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/ogg")){export(it)}
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){export(it)}
    fun operate(action:suspend ()->String) {
        if(busy)return
        busy=true
        scope.launch {
            try { message=action();catalog.refresh() }
            catch(e:CancellationException){throw e}
            catch(_:Exception){message="Operation failed. Please retry."}
            finally {busy=false}
        }
    }
    val visible=records.filter { r ->
        val state=infoById[r.workId]?.state
        val done=r.id in complete
        (showHidden||r.id !in hidden||!done)&&when(filter){
            "Active" -> !done&&state!=null&&!state.isFinished
            "Completed" -> done
            "Failed / paused" -> !done&&(state==null||state.isFinished)
            else -> true
        }
    }
    LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=20.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item("transfer-header") { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text("Downloads",style=MaterialTheme.typography.titleLarge)
    Text("One clip per confirmation · Pexels originals stay in the private creative Library.",style=MaterialTheme.typography.bodySmall)
    if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall)
    if(!snapshot.ready) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(snapshot.ready&&records.isEmpty()) WorkspaceCard {
        Text("No transfers yet",style=MaterialTheme.typography.titleMedium)
        Text("Search for footage and choose Download in clip details.")
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        listOf("All","Browser","Active","Completed","Failed / paused").forEach { option ->
            FilterChip(selected=filter==option,onClick={filter=option},label={Text(option,style=MaterialTheme.typography.labelSmall)})
        }
    }
    if(hidden.isNotEmpty())TextButton(onClick={showHidden=!showHidden}){Text(if(showHidden)"Hide archived history" else "Show hidden history ("+hidden.size+")")}
    if(records.isNotEmpty()&&visible.isEmpty())Text("No transfers in this view.")
        } }
        items(visible,key={it.id},contentType={"transfer-clip"}) { r ->
        val info=infoById[r.workId]
        val done=r.id in complete
        val active=info!=null && !info.state.isFinished && !done
        val downloaded=info?.progress?.getLong("done",0) ?: 0L
        val total=info?.progress?.getLong("total",0) ?: 0L
        val speed=info?.progress?.getLong("speed",0) ?: 0L
        WorkspaceCard(compact=true) {
            Text(r.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(r.provider.label+" · ${r.width}×${r.height} · "+r.extension,style=MaterialTheme.typography.bodySmall)
            Text(when {
                done -> "Completed · integrity checked"
                info?.state==WorkInfo.State.RUNNING -> "Downloading"
                info?.state==WorkInfo.State.ENQUEUED -> "Queued / waiting for network"
                info?.state==WorkInfo.State.CANCELLED -> "Paused or cancelled"
                info?.state==WorkInfo.State.FAILED -> info.outputData.getString("message") ?: "Failed"
                else -> "Not active · retry available"
            },style=MaterialTheme.typography.bodyMedium,color=if(done)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            if(active) {
                if(total>0) LinearProgressIndicator(progress={ (downloaded.toDouble()/total).toFloat().coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
                if(downloaded>0) Text(size(downloaded)+(if(total>0)" / "+size(total) else ""),style=MaterialTheme.typography.bodySmall)
                if(speed>0) Text("${speed/1024} KB/s"+if(total>downloaded) " · ~${(total-downloaded)/speed}s remaining" else "",style=MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled=!busy,onClick={operate {withContext(Dispatchers.IO){store.cancel(r)};"Paused · retry to continue when supported"}}){Text("Pause / Cancel")}
            } else if(done) {
                if(!PreviewPolicy.compatibleMime(r.mime)) Text("Original archive format · in-app playback not supported",style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                if(TransferPolicy.canExportOriginal(r.provider)) Button(enabled=!busy,onClick={
                    pending=store.video(r);busy=true
                    when(r.extension) { "mp4"->mp4.launch(r.filename); "webm"->webm.launch(r.filename); else->ogv.launch(r.filename) }
                }){Text("Export video")}
                OutlinedButton(enabled=!busy,onClick={pending=store.credits(r);busy=true;credits.launch(r.filename.substringBeforeLast('.')+"_credits.txt")}){Text("Export credits")}
                }
                if(r.provider==Provider.PEXELS)Text("Creative asset · open Library to edit. No original export.",style=MaterialTheme.typography.labelSmall)
                TextButton(enabled=!busy,onClick={
                    hidden=if(r.id in hidden)hidden-r.id else hidden+r.id
                    prefs.edit().putStringSet("hidden",hidden.toSet()).apply()
                }){Text(if(r.id in hidden)"Restore history" else "Hide history · keep file",style=MaterialTheme.typography.labelSmall)}
            } else {
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Button(enabled=!busy,onClick={operate {withContext(Dispatchers.IO){store.retry(r)}}}){Text("Resume / Retry")}
                    TextButton(enabled=!busy,onClick={discard=r}){Text("Discard",color=MaterialTheme.colorScheme.error)}
                }
            }
        }
    } }
    discard?.let{r->
        AlertDialog(onDismissRequest={discard=null},title={Text("Discard incomplete transfer?")},
            text={Text("Removes this job and any private partial file. Exported files are not affected.")},
            confirmButton={TextButton(onClick={discard=null;operate{withContext(Dispatchers.IO){store.deleteInactive(r.id,incompleteOnly=true)}}}){Text("Discard",color=MaterialTheme.colorScheme.error)}},
            dismissButton={TextButton(onClick={discard=null}){Text("Cancel")}})
    }
}
