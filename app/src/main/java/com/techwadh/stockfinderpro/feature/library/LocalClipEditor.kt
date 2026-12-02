package com.techwadh.stockfinderpro.feature.library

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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.Rendition
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import com.techwadh.stockfinderpro.core.transfer.TransferStore
import com.techwadh.stockfinderpro.feature.player.ClipPreview
import com.techwadh.stockfinderpro.feature.player.TrimRequest
import com.techwadh.stockfinderpro.feature.studio.RenderGeometry
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import com.techwadh.stockfinderpro.feature.studio.renderMovie
import kotlinx.coroutines.*
import java.io.File

/** Independent, local-only editor. Never mutates a downloaded original or its transfer record. */
@Composable
internal fun LocalClipEditor(record: TransferRecord, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { TransferStore(context) }
    val source = remember(record.id) { store.video(record) }
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf<RenderInputs.Probe?>(null) }
    var start by remember { mutableStateOf("0") }
    var end by remember { mutableStateOf("") }
    var ratio by remember { mutableStateOf("16:9") }
    var edge by remember { mutableIntStateOf(720) }
    var fill by remember { mutableStateOf(false) }
    var section by remember { mutableIntStateOf(0) }
    var rotation by remember { mutableIntStateOf(0) }
    var mirror by remember { mutableStateOf(false) }
    var customSize by remember { mutableStateOf(false) }
    var customWidth by remember { mutableStateOf("1280") }
    var customHeight by remember { mutableStateOf("720") }
    var mute by remember { mutableStateOf(true) }
    var quality by remember { mutableStateOf(CompressionPolicy.Mode.AUTO) }
    var customKbps by remember { mutableStateOf("2500") }
    var sourceBytes by remember { mutableLongStateOf(0L) }
    var resultBytes by remember { mutableLongStateOf(0L) }
    var approved by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<RenderInputs.Probe?>(null) }
    var preview by remember { mutableStateOf(false) }
    var trim by remember { mutableStateOf(false) }
    val folder = remember { File(context.cacheDir, "local_edit_" + java.util.UUID.randomUUID()) }
    val output = remember(folder) { File(folder, "edited.mp4") }
    DisposableEffect(folder) {
        onDispose {
            val active = job
            if (active != null && !active.isCompleted) {
                active.invokeOnCompletion { folder.deleteRecursively() }
                active.cancel()
            } else folder.deleteRecursively()
        }
    }
    LaunchedEffect(record.id) {
        try {
            val p = withContext(Dispatchers.IO) {
                check(store.verified(record) && PreviewPolicy.compatibleMime(record.mime))
                RenderInputs.probe(source)
            }
            sourceBytes = withContext(Dispatchers.IO) { source.length() }
            input = p
            end = LocalEditPolicy.seconds(minOf(p.durationMs, LocalEditPolicy.MAX_LENGTH_MS))
            ratio = if (p.width == p.height) "1:1" else if (p.height > p.width) "9:16" else "16:9"
            edge = if (minOf(p.width,p.height) >= 1080) 1080 else if (minOf(p.width,p.height) >= 720) 720 else 480
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "Cannot read this local video. Use a compatible MP4 or WebM copy." }
        finally { checking = false }
    }
    val begin = LocalEditPolicy.parseSeconds(start)
    val finish = LocalEditPolicy.parseSeconds(end)
    val valid = LocalEditPolicy.valid(begin, finish, input?.durationMs ?: 0L)
    val busy = checking || running || saving
    val editable = !busy && result == null
    val custom=AdvancedEditPolicy.dimensions(customWidth,customHeight)
    val geometryValid=!customSize||custom!=null
    val dimensions=if(customSize&&custom!=null)custom else RenderGeometry.size(edge,ratio)
    val bitrate = CompressionPolicy.bitrate(quality, edge, customKbps)
    val qualityValid = quality == CompressionPolicy.Mode.AUTO || bitrate != null
    val duration = if(valid) requireNotNull(finish)-requireNotNull(begin) else 0L
    val estimate = bitrate?.let { CompressionPolicy.estimateBytes(it,duration,!mute && input?.audio == true) }
    fun sizeLabel(bytes:Long):String = String.format(java.util.Locale.US,"%.2f MiB",bytes/1048576.0)
    fun bitrateLabel(bps:Long):String = String.format(java.util.Locale.US,"%.2f Mbps",bps/1000000.0)
    fun sourceClip(): Footage = Footage(record.provider, record.clipId, record.title, record.creator,
        record.source, null, (input?.durationMs ?: 0L)/1000.0, record.license,record.licenseUrl,
        record.credit,record.restrictions,listOf(Rendition(record.url,record.width,record.height,record.bytes,record.mime,record.sha1)),record.sha1)
    val saveVideo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        if (uri != null && result != null && !saving) {
            saving = true
            job = scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val size = output.length()
                        check(size > 0)
                        val written = (context.contentResolver.openOutputStream(uri,"w") ?: error("No stream")).use { out ->
                            output.inputStream().use { it.copyTo(out) }
                        }
                        check(written == size)
                    }
                    message = "MP4 saved. Keep the source credits with your edit."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Save failed. Choose another destination." }
                finally { saving = false; job = null }
            }
        }
    }
    val saveCredits = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null && result != null && !saving) {
            saving = true
            job = scope.launch {
                try {
                    val report = listOf("StockFinder Pro - edited footage",record.title,
                        "Creator: "+record.creator,"Source: "+record.source,"License: "+record.license+" "+record.licenseUrl,
                        "Credit: "+record.credit,"Restrictions: "+record.restrictions,
                        "Changes: trim "+start+"–"+end+"s; "+ratio+"; "+dimensions.first+"x"+dimensions.second+
                            "; "+(if(fill)"center crop" else "fit")+"; "+(if(mute)"muted" else "audio retained")+"; rotation "+rotation+" CCW; mirror "+mirror,
                        "Requested video bitrate: "+(bitrate?.let{bitrateLabel(it.toLong())}?:"Automatic"),
                        "Output bytes: "+resultBytes,
                        "Actual total average bitrate: "+bitrateLabel(CompressionPolicy.averageBitrate(resultBytes,result?.durationMs?:0L))).joinToString("\n")
                    withContext(Dispatchers.IO) {
                        (context.contentResolver.openOutputStream(uri,"w") ?: error("No stream")).use { it.write(report.toByteArray(Charsets.UTF_8)) }
                    }
                    message = "Credits saved."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Credits save failed." }
                finally { saving = false; job = null }
            }
        }
    }
    fun render() {
        val from = begin ?: return
        val to = finish ?: return
        if (!editable || !approved || !valid || !qualityValid || !geometryValid) return
        running = true
        progress = null
        message = ""
        job = scope.launch {
            try {
                val actual = withContext(Dispatchers.IO) {
                    check(store.verified(record)) { "Source no longer available" }
                    check(folder.isDirectory || folder.mkdirs()) { "Temporary storage unavailable" }
                    check(folder.usableSpace > CompressionPolicy.requiredFreeBytes(estimate)) { "Not enough free storage for this export" }
                    output.delete()
                    RenderInputs.probe(source)
                }
                check(LocalEditPolicy.valid(from,to,actual.durationMs)) { "Source range changed" }
                renderMovie(context,listOf(RenderInputs.Segment(source,record,from,to,actual)),output,
                    dimensions.first,dimensions.second,fill,mute,videoBitrate=bitrate,rotation=rotation,mirror=mirror){ progress = it }
                val (probe,bytes) = withContext(Dispatchers.IO) { RenderInputs.probe(output) to output.length() }
                resultBytes = bytes
                result = probe
                message = "Edit ready. Preview and save MP4 and credits."
            } catch (e: TimeoutCancellationException) { message = "Render timed out. Try a smaller range or resolution." }
            catch (e: CancellationException) { message = "Render cancelled."; throw e }
            catch (e: Exception) { message = e.message?.take(160) ?: "Render failed." }
            finally { if(result == null) output.delete(); running = false; job = null }
        }
    }
    val shortScreen=LocalConfiguration.current.screenHeightDp<520
    StudioPanel("Creative editor",if(result!=null)"Discard / back" else "Back",onClose,!busy) {
        Text(record.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
        input?.let { Text("${it.width}×${it.height} · "+LocalEditPolicy.seconds(it.durationMs)+"s · "+sizeLabel(sourceBytes),style=MaterialTheme.typography.labelMedium) }
        if(result==null) {
        EditorSections(listOf("Trim","Size","Rotate","Quality","Review"),section,!busy){section=it}
        key(section) { Column(Modifier.weight(if(shortScreen)1.4f else 1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            when(section) {
            0 -> {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Source range",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                TextButton(enabled=editable&&input!=null,onClick={preview=true}){Text("Preview")}
                TextButton(enabled=editable&&(input?.durationMs?:0L)>=1000L,onClick={trim=true}){Text("Visual trim")}
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedTextField(start,{start=it.take(12)},Modifier.weight(1f),enabled=editable,singleLine=true,label={Text("IN (s)")})
                OutlinedTextField(end,{end=it.take(12)},Modifier.weight(1f),enabled=editable,singleLine=true,label={Text("OUT (s)")})
            }
            Text(if(valid) "Length: "+LocalEditPolicy.seconds(requireNotNull(finish)-requireNotNull(begin))+"s" else "Range must be within source, 1–600 seconds.",
                style=MaterialTheme.typography.bodySmall,color=if(valid)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            TextButton(enabled=editable&&input!=null,onClick={start="0";end=LocalEditPolicy.seconds(minOf(input!!.durationMs,LocalEditPolicy.MAX_LENGTH_MS))}){Text("Reset range")}
            }
            1 -> {
            Text("Output format · H.264 MP4",style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf("16:9","9:16","1:1").forEach{v->FilterChip(ratio==v,{ratio=v},{Text(v)},enabled=editable)}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf(480,720,1080).forEach{v->FilterChip(edge==v,{edge=v},{Text(v.toString()+"p")},enabled=editable)}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                FilterChip(!fill,{fill=false},{Text("Fit")},enabled=editable)
                FilterChip(fill,{fill=true},{Text("Crop")},enabled=editable)
                FilterChip(mute,{mute=!mute},{Text("Mute")},enabled=editable)
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                FilterChip(customSize,{customSize=!customSize},{Text("Custom size")},enabled=editable)
            }
            if(customSize) {
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(customWidth,{customWidth=it.take(4)},Modifier.weight(1f),enabled=editable,singleLine=true,label={Text("Width")},isError=!geometryValid)
                    OutlinedTextField(customHeight,{customHeight=it.take(4)},Modifier.weight(1f),enabled=editable,singleLine=true,label={Text("Height")},isError=!geometryValid)
                }
                Text("Even 240–1920 px; maximum 2,073,600 pixels. Bitrate presets still use selected quality tier.",style=MaterialTheme.typography.labelSmall)
            }
            Text(if(geometryValid)"Output: ${dimensions.first}×${dimensions.second}" else "Invalid output dimensions",style=MaterialTheme.typography.labelMedium)
            }
            2 -> {
            FilterChip(mirror,{mirror=!mirror},{Text("Mirror horizontally")},enabled=editable)
            Text("Rotate counterclockwise",style=MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                listOf(0,90,180,270).forEach { v -> FilterChip(rotation==v,{rotation=v},{Text(v.toString()+"°")},enabled=editable) }
            }
            Text(if(geometryValid)"${dimensions.first}×${dimensions.second} · "+(if(mute)"No audio" else "Keep source audio if present") else "Invalid output dimensions",style=MaterialTheme.typography.labelMedium)
            Text("MP4/H.264 output only; unsupported codecs may fail on this device. Preview rendered result before saving.",style=MaterialTheme.typography.labelSmall)
            }
            3 -> {
            Text("Compression · video bitrate",style=MaterialTheme.typography.titleMedium)
            listOf(listOf(CompressionPolicy.Mode.AUTO,CompressionPolicy.Mode.SMALL,CompressionPolicy.Mode.BALANCED),listOf(CompressionPolicy.Mode.HIGH,CompressionPolicy.Mode.CUSTOM)).forEach { modes ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    modes.forEach { mode -> FilterChip(quality==mode,{quality=mode},{Text(mode.label,maxLines=1)},modifier=Modifier.weight(1f),enabled=editable) }
                }
            }
            if(quality==CompressionPolicy.Mode.CUSTOM) OutlinedTextField(customKbps,{customKbps=it.take(5)},Modifier.fillMaxWidth(),enabled=editable,singleLine=true,label={Text("Video bitrate (kbps)")},isError=!qualityValid,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
            Text(when { !qualityValid -> "Enter 250–20000 kbps."; bitrate==null -> "Automatic encoder quality (original B021 behavior)."; else -> "Target video bitrate: "+bitrateLabel(bitrate.toLong()) },style=MaterialTheme.typography.bodySmall,color=if(qualityValid)MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
            if(estimate!=null&&valid) Text("Estimated output: ~"+sizeLabel(estimate)+" · actual size varies by encoder and audio.",style=MaterialTheme.typography.labelMedium)
            }
            else -> {
            Text("Review export",style=MaterialTheme.typography.titleMedium)
            Text("Range: "+start+"–"+end+"s · "+(if(geometryValid)"${dimensions.first}×${dimensions.second}" else "Invalid size"),style=MaterialTheme.typography.bodyMedium)
            Text("Rotation: "+rotation+"° · "+(if(mirror)"Mirror on" else "Mirror off")+" · "+(if(mute)"Muted" else "Keep audio"),style=MaterialTheme.typography.bodySmall)
            Text("Compression: "+quality.label,style=MaterialTheme.typography.bodySmall)
            Text(record.provider.label+" · "+record.license,style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(approved,{approved=it},enabled=editable)
                Text(if(record.provider==com.techwadh.stockfinderpro.providers.Provider.PEXELS)"Personal editing only unless meaningful creative work is added. No standalone redistribution; I reviewed the Pexels license." else "I reviewed the source license and will export only permitted edits.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
            }
            Text("Local processing only. Original video stays unchanged. Visual trim uses whole-second lengths; numeric fields accept milliseconds. Keep editor open during export.",style=MaterialTheme.typography.labelSmall)
            }
            }
        } }
        }
        if(!running&&!checking&&!preview&&!trim&&input!=null&&geometryValid&&valid) {
            val p=result
            InlineEditPreview(if(p==null)source else output,if(p==null)requireNotNull(begin) else 0L,
                if(p==null)requireNotNull(finish) else p.durationMs,dimensions.first,dimensions.second,fill,rotation,mirror,mute,
                rendered=p!=null,modifier=Modifier.weight(1f).fillMaxWidth())
        } else if(result!=null) Spacer(Modifier.weight(1f))
        if(busy){
            val p=progress
            if(p==null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth())
        }
        result?.let { p ->
            Text("Export ready",style=MaterialTheme.typography.headlineSmall)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)) {
                    Text("${p.width}×${p.height} · "+LocalEditPolicy.seconds(p.durationMs)+"s",style=MaterialTheme.typography.labelMedium)
                    Text(sizeLabel(resultBytes)+" · "+bitrateLabel(CompressionPolicy.averageBitrate(resultBytes,p.durationMs))+" total",style=MaterialTheme.typography.labelSmall)
                }
                TextButton(enabled=!busy,onClick={preview=true}){Text("Preview MP4")}
            }
            Text("Source (full): "+sizeLabel(sourceBytes)+" · Output: "+sizeLabel(resultBytes),style=MaterialTheme.typography.labelSmall)
            TextButton(enabled=!busy,onClick={output.delete();result=null;resultBytes=0L;progress=null;message="Adjust settings and render again. Save any result first."}){Text("Adjust settings / discard output")}
        }
        if(message.isNotBlank()) Text(message,style=MaterialTheme.typography.bodySmall,maxLines=3,overflow=TextOverflow.Ellipsis)
        HorizontalDivider()
        when {
            running -> OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth()){Text("Cancel render")}
            result != null -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=!busy,onClick={saveCredits.launch("StockFinder_edit_credits.txt")},modifier=Modifier.weight(1f)){Text("Save credits")}
                Button(enabled=!busy,onClick={saveVideo.launch("StockFinder_edit.mp4")},modifier=Modifier.weight(1f)){Text("Save MP4")}
            }
            else -> Button(enabled=editable,onClick={if(!valid)section=0 else if(!geometryValid)section=1 else if(!qualityValid)section=3 else if(!approved)section=4 else render()},modifier=Modifier.fillMaxWidth()){Text(if(!valid)"Check trim" else if(!geometryValid)"Check size" else if(!qualityValid)"Check quality" else if(!approved)"Review & render" else "Render MP4")}
        }
    }
    if(preview){
        val p=result
        val clip=if(p==null)sourceClip() else sourceClip().copy(title="Edited video",renditions=listOf(Rendition(output.toURI().toString(),p.width,p.height,output.length(),"video/mp4")))
        ClipPreview(clip,localFile=if(p==null)source else output,showSource=false,onClose={preview=false})
    }
    if(trim){
        val p=input
        if(p!=null){
            val initial=(begin?:0L).coerceIn(0L,(p.durationMs-1000L).coerceAtLeast(0L))
            val length=((finish?:initial+1000L)-initial).div(1000L).coerceIn(1L,300L).toInt()
            ClipPreview(sourceClip(),localFile=source,trim=TrimRequest(initial,length){a,n,_->
                start=LocalEditPolicy.seconds(a);end=LocalEditPolicy.seconds(a+n*1000L)
            },showSource=false,onClose={trim=false})
        }
    }
}
