package com.techwadh.stockfinderpro.feature.urlsearch

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.feature.library.LocalEditPolicy
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

@Composable
internal fun AudioExtractionPanel(media:PreparedLocalMedia,initialStart:Long?,initialEnd:Long?,onClose:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    val folder=remember{File(context.cacheDir,"local_edit_"+UUID.randomUUID())}
    var start by remember{mutableStateOf(LocalEditPolicy.seconds(initialStart?:0L))}
    var end by remember{mutableStateOf(LocalEditPolicy.seconds(initialEnd?:minOf(media.probe.durationMs,600000L)))}
    var track by remember{mutableStateOf<String?>(null)}
    var loading by remember{mutableStateOf(true)}
    var format by remember{mutableStateOf(AudioExportFormat.M4A)}
    var approved by remember{mutableStateOf(false)}
    var result by remember{mutableStateOf<ExtractedAudio?>(null)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var message by remember{mutableStateOf("")}
    var progress by remember{mutableStateOf<Int?>(null)}
    LaunchedEffect(media){
        track=withContext(Dispatchers.IO){runCatching{AudioExtractionEngine.sourceAudioMime(media.file)}.getOrNull()}
        loading=false
    }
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
            catch(e:TimeoutCancellationException){message="Audio operation timed out."}
            catch(e:CancellationException){message="Cancelled";throw e}
            catch(_:Exception){message="Audio operation failed. Check source, codec and storage."}
            finally{busy=false;job=null}
        }
    }
    fun save(uri:android.net.Uri?,expected:AudioExportFormat){
        val audio=result?:return
        if(uri==null||busy||audio.format!=expected)return
        run("Saving audio…"){
            withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(hashLocalMedia(audio.file,audio.bytes){operation.ensureActive()}==audio.sha256)
                val out=context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")
                out.use{target->audio.file.inputStream().use{input->
                    val buffer=ByteArray(64*1024);var total=0L
                    while(true){ensureActive();val n=input.read(buffer);if(n<0)break;target.write(buffer,0,n);total+=n}
                    check(total==audio.bytes)
                }}
            }
            message="Audio saved."
        }
    }
    val m4a=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")){save(it,AudioExportFormat.M4A)}
    val mp3=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mpeg")){save(it,AudioExportFormat.MP3)}
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val audio=result
        if(uri!=null&&audio!=null&&!busy)run("Saving audio credits…"){
            withContext(Dispatchers.IO){
                (context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")).use{it.write(audio.credits(media).toByteArray(Charsets.UTF_8))}
            }
            message="Credits saved."
        }
    }
    val a=LocalEditPolicy.parseSeconds(start);val b=LocalEditPolicy.parseSeconds(end)
    val valid=AudioExtractionPolicy.valid(format,a,b,media.probe.durationMs,track)
    val editable=!busy&&!loading&&result==null
    StudioPanel("Extract audio","Back",onClose,!busy){
        Text("AUDIO ONLY",style=MaterialTheme.typography.labelSmall,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
        Text(if(loading)"Inspecting audio track…" else track?:"No single supported audio track",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                FilterChip(format==AudioExportFormat.M4A,{format=AudioExportFormat.M4A},{Text("M4A / AAC")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
                FilterChip(format==AudioExportFormat.MP3,{format=AudioExportFormat.MP3;start="0";end=LocalEditPolicy.seconds(media.probe.durationMs)},{Text("MP3 copy")},enabled=editable&&track=="audio/mpeg",shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
            }
            Text("M4A supports selected audio intervals. MP3 copies an existing MP3 track only; AAC/Opus to MP3 conversion is not available.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedTextField(start,{start=it.take(12)},Modifier.weight(1f),label={Text("IN (s)")},enabled=editable&&format==AudioExportFormat.M4A,singleLine=true,shape=MaterialTheme.shapes.large,colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant))
                OutlinedTextField(end,{end=it.take(12)},Modifier.weight(1f),label={Text("OUT (s)")},enabled=editable&&format==AudioExportFormat.M4A,singleLine=true,shape=MaterialTheme.shapes.large,colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant))
            }
            Text("1–600 seconds · original source audio, without video edits, speed or effects.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
            if(!valid&&!loading)Text("Choose a supported audio track and valid range.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(approved,{approved=it},enabled=editable)
                Text("I have permission to extract and save this audio.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
            }
            result?.let{audio->
                Text(audio.format.label+" · "+LocalEditPolicy.seconds(audio.durationMs)+"s",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text("Verified audio only · "+audio.bytes+" bytes",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            }
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
        }
        if(busy){
            val p=progress
            if(p==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)else LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
            OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Cancel")}
        }else if(result!=null){
            Button(onClick={if(result?.format==AudioExportFormat.M4A)m4a.launch("StockFinder_audio.m4a")else mp3.launch("StockFinder_audio.mp3")},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Save audio")}
            OutlinedButton(onClick={credits.launch("StockFinder_audio_credits.txt")},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Save source credits")}
            TextButton(onClick={run("Discarding audio…"){withContext(Dispatchers.IO){check(result!!.file.delete())};result=null;message=""}},shape=MaterialTheme.shapes.medium){Text("Adjust extraction")}
        }else Button(enabled=editable&&approved&&valid,onClick={
            val from=requireNotNull(a);val to=requireNotNull(b)
            run("Extracting audio…"){
                result=AudioExtractionEngine.prepare(context,media,format,from,to,folder){progress=it}
                message="Audio verified. Save file."
            }
        },modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Extract audio")}
    }
}
