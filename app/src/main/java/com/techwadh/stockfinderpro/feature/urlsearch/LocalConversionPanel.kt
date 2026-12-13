package com.techwadh.stockfinderpro.feature.urlsearch

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.feature.library.LocalEditPolicy
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import java.util.Locale

@Composable
internal fun LocalConversionPanel(onClose:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    val folder=remember{File(context.cacheDir,"local_edit_"+UUID.randomUUID())}
    var source by remember{mutableStateOf<ConversionInput?>(null)}
    var result by remember{mutableStateOf<ConvertedLocalVideo?>(null)}
    var approved by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var editing by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var progress by remember{mutableStateOf<Int?>(null)}
    var readBytes by remember{mutableLongStateOf(0L)}
    var message by remember{mutableStateOf("")}
    fun mib(n:Long)=String.format(Locale.US,"%.1f MiB",n/1048576.0)
    DisposableEffect(folder){onDispose{
        val active=job
        if(active!=null&&!active.isCompleted){active.cancel();active.invokeOnCompletion{folder.deleteRecursively()}}
        else folder.deleteRecursively()
    }}
    fun run(label:String,block:suspend()->Unit){
        if(busy)return
        busy=true;progress=null;message=label
        job=scope.launch{
            try{block()}
            catch(e:TimeoutCancellationException){message="Operation timed out."}
            catch(e:CancellationException){message="Cancelled";throw e}
            catch(_:Exception){message="Operation failed. Check the file format, track support, codec and free storage."}
            finally{busy=false;job=null}
        }
    }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!busy&&source==null){
            approved=false;readBytes=0
            run("Reading and validating local video…"){
                source=LocalConversionEngine.prepareInput(context,uri,folder){readBytes=it}
                readBytes=requireNotNull(source).bytes
                message="Source validated. Ready to convert."
            }
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        val media=result
        if(uri!=null&&media!=null&&!busy)run("Saving verified MP4…"){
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
            message="MP4 saved."
        }
    }
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val media=result
        if(uri!=null&&media!=null&&!busy)run("Saving source credits…"){
            withContext(Dispatchers.IO){
                (context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")).use{it.write(media.credits().toByteArray(Charsets.UTF_8))}
            }
            message="Credits saved."
        }
    }
    if(editing&&result!=null){
        UrlCreativeEditor(requireNotNull(result),onClose={editing=false})
        return
    }
    StudioPanel("Format converter","Back",onClose,!busy){
        Text("LOCAL MEDIA · MP4",style=MaterialTheme.typography.labelSmall,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
        Text("WebM / MKV / TS → MP4",style=MaterialTheme.typography.titleLarge,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            val input=source
            if(input==null){
                Text("Select a video file using the system picker. The source is copied into a temporary private workspace; the original is unchanged.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurface)
                Button(enabled=!busy,onClick={pick.launch(arrayOf("*/*"))},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.medium){Text("Choose local video")}
            }else{
                Text(input.container.label+" · "+mib(input.bytes),style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(input.probe.width.toString()+" × "+input.probe.height+" · "+LocalEditPolicy.seconds(input.probe.durationMs)+"s",color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text(input.videoMime+" · "+(input.audioMime?:"No audio"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                val media=result
                if(media==null){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(approved,{approved=it},enabled=!busy)
                        Text("I have permission to convert and save this video.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
                    }
                    Button(enabled=approved&&!busy,onClick={
                        run("Converting to H.264 MP4…"){
                            result=LocalConversionEngine.convert(context,input,folder){progress=it}
                            message="Converted MP4 verified. Save or edit."
                        }
                    },modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Convert to MP4")}
                }else{
                    Text("Verified MP4 · "+mib(media.localBytes),style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
                    Text("H.264 · "+(if(media.probe.audio)"AAC audio" else "Silent video"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(enabled=!busy,onClick={save.launch("StockFinder_converted.mp4")},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Save MP4")}
                    OutlinedButton(enabled=!busy,onClick={editing=true},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Preview · Trim · Speed · Filters · Audio")}
                    OutlinedButton(enabled=!busy,onClick={credits.launch("StockFinder_conversion_credits.txt")},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Save source credits")}
                }
                TextButton(enabled=!busy,onClick={run("Clearing temporary files…"){
                    withContext(Dispatchers.IO){check(folder.deleteRecursively())}
                    source=null;result=null;approved=false;readBytes=0;message=""
                }},shape=MaterialTheme.shapes.medium){Text("Choose another file")}
            }
            Text("1–600s · 256 MiB input and output · one video, optional single audio track. Device codec support is required. Subtitles, extra audio tracks and attachments are not preserved.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
        }
        if(busy){
            val p=progress
            if(p==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)else LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
            if(source==null)Text("Read "+mib(readBytes),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Cancel")}
        }
    }
}
