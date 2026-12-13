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
import com.techwadh.stockfinderpro.feature.library.*
import com.techwadh.stockfinderpro.feature.studio.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

/** Local URL copy editor uses the same validated Media3 engine as the stock library. */
@Composable
internal fun UrlCreativeEditor(media:PreparedLocalMedia,onClose:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    val p=media.probe
    var start by remember{mutableStateOf("0")}
    var end by remember{mutableStateOf(LocalEditPolicy.seconds(minOf(p.durationMs,LocalEditPolicy.MAX_LENGTH_MS)))}
    var ratio by remember{mutableStateOf(if(p.width==p.height)"1:1" else if(p.height>p.width)"9:16" else "16:9")}
    var edge by remember{mutableIntStateOf(if(minOf(p.width,p.height)>=720)720 else 480)}
    var fill by remember{mutableStateOf(false)}
    var mute by remember{mutableStateOf(false)}
    var rotation by remember{mutableIntStateOf(0)}
    var mirror by remember{mutableStateOf(false)}
    var quality by remember{mutableStateOf(CompressionPolicy.Mode.BALANCED)}
    var speedPercent by remember{mutableIntStateOf(SpeedExportPolicy.NORMAL)}
    var filters by remember{mutableStateOf(LocalFilterSettings())}
    var approved by remember{mutableStateOf(false)}
    var audioOpen by remember{mutableStateOf(false)}
    var section by remember{mutableIntStateOf(0)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var progress by remember{mutableStateOf<Int?>(null)}
    var message by remember{mutableStateOf("")}
    var result by remember{mutableStateOf<RenderInputs.Probe?>(null)}
    val folder=remember{File(context.cacheDir,"local_edit_"+UUID.randomUUID())}
    val output=remember(folder){File(folder,"edited.mp4")}
    DisposableEffect(folder){onDispose{
        val active=job
        if(active!=null&&!active.isCompleted){active.cancel();active.invokeOnCompletion{folder.deleteRecursively()}}
        else folder.deleteRecursively()
    }}
    val a=LocalEditPolicy.parseSeconds(start)
    val b=LocalEditPolicy.parseSeconds(end)
    val validRange=LocalEditPolicy.valid(a,b,p.durationMs)
    val sourceLength=if(validRange)requireNotNull(b)-requireNotNull(a) else 0L
    val outputLength=SpeedExportPolicy.durationMs(sourceLength,speedPercent)
    val valid=validRange&&SpeedExportPolicy.valid(sourceLength,speedPercent)
    val (w,h)=RenderGeometry.size(edge,ratio)
    val bitrate=CompressionPolicy.bitrate(quality,edge,"2500")
    val editable=!busy&&result==null
    fun render(){
        if(!valid||!approved||!editable)return
        val from=requireNotNull(a);val to=requireNotNull(b)
        busy=true;message="Rendering MP4…";progress=null
        job=scope.launch{
            try{
                val actual=withContext(Dispatchers.IO){
                    val operation=currentCoroutineContext()
                    check(media.verified{operation.ensureActive()})
                    check(folder.isDirectory||folder.mkdirs())
                    val estimate=bitrate?.let{CompressionPolicy.estimateBytes(it,requireNotNull(outputLength),!mute&&p.audio)}
                    check(folder.usableSpace>=CompressionPolicy.requiredFreeBytes(estimate))
                    check(!output.exists()||output.delete())
                    RenderInputs.probe(media.file)
                }
                check(LocalEditPolicy.valid(from,to,actual.durationMs))
                renderMovie(context,listOf(RenderInputs.Segment(media.file,null,from,to,actual,
                    localVideo=RenderInputs.LocalVideo(media.sha256))),output,w,h,fill,mute,videoBitrate=bitrate,
                    rotation=rotation,mirror=mirror,speedPercent=speedPercent,localFilters=filters){progress=it}
                result=withContext(Dispatchers.IO){RenderInputs.probe(output)}
                message="Edit ready · preview and save"
            }catch(e:TimeoutCancellationException){message="Render timed out; try a shorter range."}
            catch(e:CancellationException){message="Render cancelled";throw e}
            catch(_:Exception){message="Render failed. Check source integrity, codec and storage."}
            finally{if(result==null)output.delete();busy=false;job=null}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        if(uri!=null&&result!=null&&!busy){
            busy=true;job=scope.launch{
                try{
                    withContext(Dispatchers.IO){
                        val size=output.length();check(size>0)
                        val out=context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")
                        out.use{target->output.inputStream().use{input->
                            val buffer=ByteArray(64*1024);var copied=0L
                            while(true){ensureActive();val n=input.read(buffer);if(n<0)break;target.write(buffer,0,n);copied+=n}
                            check(copied==size)
                        }}
                    }
                    message="MP4 saved."
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Save failed; private result retained."}
                finally{busy=false;job=null}
            }
        }
    }
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null&&result!=null&&!busy){
            busy=true;job=scope.launch{
                try{
                    val report=media.credits()+"\nChanges: trim "+start+"–"+end+"s; "+w+"x"+h+"; crop="+fill+
                        "; rotation="+rotation+"; mirror="+mirror+"; mute="+mute+"; speed="+SpeedExportPolicy.label(speedPercent)+"; "+filters.report()+"; bitrate target="+bitrate
                    withContext(Dispatchers.IO){
                        (context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")).use{it.write(report.toByteArray(Charsets.UTF_8))}
                    }
                    message="Credits saved."
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Credits save failed"}
                finally{busy=false;job=null}
            }
        }
    }
    if(audioOpen){
        AudioExtractionPanel(media,a,b,onClose={audioOpen=false})
        return
    }
    StudioPanel("URL creative editor",if(result!=null)"Discard / back" else "Back",onClose,!busy){
        Text(p.width.toString()+" × "+p.height+" · "+LocalEditPolicy.seconds(p.durationMs)+"s",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(result==null)OutlinedButton(enabled=editable&&p.audio,onClick={audioOpen=true},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Extract original audio · M4A / MP3 copy")}
        if(result==null)EditorSections(listOf("Trim","Size","Rotate","Quality","Speed","Filters","Review"),section,!busy){section=it}
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(result==null)when(section){
                0->{
                    Text("Source range",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedTextField(start,{start=it.take(12)},modifier=Modifier.weight(1f),label={Text("IN (s)")},enabled=editable,singleLine=true,shape=MaterialTheme.shapes.large,colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant))
                        OutlinedTextField(end,{end=it.take(12)},modifier=Modifier.weight(1f),label={Text("OUT (s)")},enabled=editable,singleLine=true,shape=MaterialTheme.shapes.large,colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedContainerColor=MaterialTheme.colorScheme.surface,unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant))
                    }
                    if(p.durationMs in 1000L..86_400_000L){
                        Text("Start",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(value=(a?:0L).coerceIn(0,p.durationMs).toFloat(),onValueChange={start=LocalEditPolicy.seconds(it.toLong())},valueRange=0f..p.durationMs.toFloat(),enabled=editable)
                        Text("End",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(value=(b?:p.durationMs).coerceIn(0,p.durationMs).toFloat(),onValueChange={end=LocalEditPolicy.seconds(it.toLong())},valueRange=0f..p.durationMs.toFloat(),enabled=editable)
                    }
                    Text(if(validRange)"Selected range · "+LocalEditPolicy.seconds(sourceLength)+"s" else "Choose a valid 1–600 second range.",color=if(validRange)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                }
                1->{
                    Text("Output geometry",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("16:9","9:16","1:1").forEach{v->FilterChip(ratio==v,{ratio=v},{Text(v)},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))}}
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(480,720,1080).forEach{v->FilterChip(edge==v,{edge=v},{Text(v.toString()+"p")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))}}
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(!fill,{fill=false},{Text("Fit")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer));FilterChip(fill,{fill=true},{Text("Crop")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))}
                    FilterChip(mute,{mute=!mute},{Text("Mute original audio")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
                    Text(w.toString()+" × "+h+" · H.264 MP4",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                2->{
                    Text("Rotate & mirror",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(0,90,180,270).forEach{v->FilterChip(rotation==v,{rotation=v},{Text(v.toString()+"°")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))}}
                    FilterChip(mirror,{mirror=!mirror},{Text("Mirror horizontally")},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
                }
                3->{
                    Text("Compression",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(CompressionPolicy.Mode.SMALL,CompressionPolicy.Mode.BALANCED,CompressionPolicy.Mode.HIGH).forEach{v->FilterChip(quality==v,{quality=v},{Text(v.label)},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))}}
                    Text("Target video bitrate: "+((bitrate?:0)/1000)+" kbps · actual size varies.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                4->{
                    Text("Permanent playback speed",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text("Change the exported MP4 duration, not just the player speed.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    SpeedExportPolicy.presets.chunked(3).forEach{rates->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            rates.forEach{rate->FilterChip(selected=speedPercent==rate,onClick={speedPercent=rate},label={Text(SpeedExportPolicy.label(rate))},enabled=editable,shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer),modifier=Modifier.weight(1f))}
                        }
                    }
                    OutlinedButton(onClick={speedPercent=SpeedExportPolicy.NORMAL},enabled=editable,modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Reset to 1×")}
                    Text(if(outputLength!=null)"Expected output · "+LocalEditPolicy.seconds(outputLength)+"s" else "Select a valid source range first.",style=MaterialTheme.typography.titleSmall,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text("Source and adjusted output must each be 1–600 seconds. Audio is speed-adjusted when retained; device codec and A/V sync validation are required.",style=MaterialTheme.typography.bodySmall,color=if(valid)MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                }
                5->UrlFilterPanel(filters,editable){filters=it}
                else->{
                    Text("Review export",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text("Source: "+media.sourceHost+" · "+start+"–"+end+"s · "+w+"×"+h)
                    Text("Speed "+SpeedExportPolicy.label(speedPercent)+" · output "+(outputLength?.let{LocalEditPolicy.seconds(it)+"s"}?:"invalid"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Filters · "+(if(filters.active)filters.report() else "Original"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(approved,{approved=it},enabled=editable)
                        Text("I have permission to make and save these edits. Source conditions and credit still apply.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            val done=result
            if(!busy&&(done!=null||validRange)){
                InlineEditPreview(if(done==null)media.file else output,if(done==null)requireNotNull(a)else 0L,
                    if(done==null)requireNotNull(b)else done.durationMs,w,h,fill,rotation,mirror,mute,
                    rendered=done!=null,modifier=Modifier.fillMaxWidth().height(220.dp),speedPercent=speedPercent,localFilters=filters)
            }
            if(done!=null)Text("Validated MP4 · "+done.width+" × "+done.height+" · "+LocalEditPolicy.seconds(done.durationMs)+"s",fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
        }
        if(busy){
            val value=progress
            if(value==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)else LinearProgressIndicator(progress={value/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
            OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Cancel")}
        }else if(result!=null){
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(onClick={credits.launch("StockFinder_URL_credits.txt")},modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium){Text("Save credits")}
                Button(onClick={save.launch("StockFinder_URL_edit.mp4")},modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium){Text("Save MP4")}
            }
            TextButton(onClick={output.delete();result=null;progress=null;message=""},shape=MaterialTheme.shapes.medium){Text("Adjust settings")}
        }else Button(onClick={if(!validRange)section=0 else if(!valid)section=4 else if(!approved)section=6 else render()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){
            Text(if(!validRange)"Check trim" else if(!valid)"Check speed" else if(!approved)"Review & render" else "Render MP4")
        }
    }
}
