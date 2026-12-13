package com.techwadh.stockfinderpro.feature.urlsearch

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import com.techwadh.stockfinderpro.feature.library.LocalEditPolicy
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import java.util.Locale

@Composable
internal fun DashWorkspace(plan:DashVodPlan,onClose:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    val folder=remember(plan){File(context.cacheDir,"local_edit_"+UUID.randomUUID())}
    var prepared by remember(plan){mutableStateOf<PreparedDashVideo?>(null)}
    var job by remember(plan){mutableStateOf<Job?>(null)}
    var busy by remember(plan){mutableStateOf(false)}
    var playing by remember(plan){mutableStateOf(false)}
    var editing by remember(plan){mutableStateOf(false)}
    var progress by remember(plan){mutableStateOf<Int?>(null)}
    var bytes by remember(plan){mutableLongStateOf(0L)}
    var message by remember(plan){mutableStateOf("")}
    fun mib(n:Long)=String.format(Locale.US,"%.1f MiB",n/1048576.0)
    DisposableEffect(folder){onDispose{
        val active=job
        if(active!=null&&!active.isCompleted){active.cancel();active.invokeOnCompletion{folder.deleteRecursively()}}
        else folder.deleteRecursively()
    }}
    fun run(label:String,block:suspend ()->Unit){
        if(busy)return
        busy=true;message=label;progress=null
        job=scope.launch{
            try{block()}
            catch(e:TimeoutCancellationException){message="Operation timed out."}
            catch(e:CancellationException){message="Cancelled";throw e}
            catch(_:Exception){message="DASH operation failed. Check source, codec and available storage."}
            finally{busy=false;job=null}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        val media=prepared
        if(uri!=null&&media!=null&&!busy)run("Saving MP4…"){
            withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(media.verified{operation.ensureActive()})
                val out=context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")
                out.use{target->media.file.inputStream().use{input->
                    val buffer=ByteArray(64*1024);var total=0L
                    while(true){ensureActive();val n=input.read(buffer);if(n<0)break;target.write(buffer,0,n);total+=n}
                    check(total==media.localBytes)
                }}
            }
            message="Converted MP4 saved."
        }
    }
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val media=prepared
        if(uri!=null&&media!=null&&!busy)run("Saving source credits…"){
            withContext(Dispatchers.IO){
                (context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")).use{it.write(media.credits().toByteArray(Charsets.UTF_8))}
            }
            message="Source credits saved."
        }
    }
    if(editing&&prepared!=null){
        UrlCreativeEditor(requireNotNull(prepared),onClose={editing=false})
        return
    }
    StudioPanel("DASH workspace","Back",onClose,!busy){
        Text("VALIDATED STATIC VOD",style=MaterialTheme.typography.labelSmall,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
        Text(plan.url.host+" · "+LocalEditPolicy.seconds(plan.durationMs)+"s",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
        Text(plan.resources.size.toString()+" resources · "+(if(plan.audio)"Video + audio" else "Video only"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(playing){
                DashVodPlayer(plan,Modifier.fillMaxWidth().height(240.dp))
                OutlinedButton(onClick={playing=false},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Close player")}
            }else Button(enabled=!busy,onClick={playing=true},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Play DASH stream")}
            val media=prepared
            if(media==null){
                OutlinedButton(enabled=!busy&&HlsExportPolicy.eligible(plan.durationMs),onClick={
                    playing=false;bytes=0L
                    run("Exporting full DASH VOD…"){
                        try{
                            withContext(Dispatchers.IO){check(folder.isDirectory||folder.mkdirs())}
                            prepared=DashExportEngine.prepare(context,plan,folder){p,n->progress=p;bytes=n}
                            message="MP4 verified. Save or edit."
                        }finally{
                            if(prepared==null)withContext(NonCancellable+Dispatchers.IO){folder.deleteRecursively()}
                        }
                    }
                },modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Prepare full MP4 download")}
                Text("Full export: 1–600 seconds · 512 MiB read / 256 MiB output. Playback only for longer sources.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
            }else{
                Text("Verified MP4 · "+mib(media.localBytes)+" · "+media.probe.width+" × "+media.probe.height,style=MaterialTheme.typography.titleSmall,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
                Button(enabled=!busy,onClick={playing=false;save.launch("StockFinder_DASH.mp4")},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Download · save MP4")}
                OutlinedButton(enabled=!busy,onClick={playing=false;editing=true},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Preview · Trim · Speed · Edit")}
                OutlinedButton(enabled=!busy,onClick={credits.launch("StockFinder_DASH_credits.txt")},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Save source credits")}
                TextButton(enabled=!busy,onClick={playing=false;run("Discarding MP4…"){
                    withContext(Dispatchers.IO){check(folder.deleteRecursively())}
                    prepared=null;message="Temporary MP4 removed."
                }},shape=MaterialTheme.shapes.medium){Text("Discard MP4")}
            }
            Text("Single video representation, optional single audio representation. Explicit SegmentList only. No live/adaptive playback or DRM support.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
        }
        if(busy){
            val p=progress
            if(p==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant) else LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
            Text("Export read: "+mib(bytes),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Cancel")}
        }
    }
}
