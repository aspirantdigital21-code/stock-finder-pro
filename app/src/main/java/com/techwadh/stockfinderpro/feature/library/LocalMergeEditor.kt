package com.techwadh.stockfinderpro.feature.library

import android.media.MediaMetadataRetriever
import android.net.Uri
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
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.Rendition
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import com.techwadh.stockfinderpro.core.transfer.TransferStore
import com.techwadh.stockfinderpro.feature.player.ClipPreview
import com.techwadh.stockfinderpro.feature.studio.*
import kotlinx.coroutines.*
import java.io.File

private data class MergeClip(val record:TransferRecord,val probe:RenderInputs.Probe,val start:String="0",val end:String=LocalEditPolicy.seconds(minOf(probe.durationMs,600_000L))) {
    val from get()=LocalEditPolicy.parseSeconds(start)
    val to get()=LocalEditPolicy.parseSeconds(end)
    val valid get()=LocalEditPolicy.valid(from,to,probe.durationMs)
    val length get()=if(valid) requireNotNull(to)-requireNotNull(from) else 0L
}

@Composable
internal fun LocalMergeEditor(records:List<TransferRecord>,onClose:()->Unit) {
    val context=LocalContext.current.applicationContext
    val store=remember(context){TransferStore(context)}
    val scope=rememberCoroutineScope()
    val folder=remember{File(context.cacheDir,"local_merge_"+java.util.UUID.randomUUID())}
    val output=remember(folder){File(folder,"merged.mp4")}
    var clips by remember{mutableStateOf(emptyList<MergeClip>())}
    var section by remember{mutableIntStateOf(0)}
    var clipIndex by remember{mutableIntStateOf(0)}
    var choosing by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var rendering by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var message by remember{mutableStateOf("")}
    var progress by remember{mutableStateOf<Int?>(null)}
    var ratio by remember{mutableStateOf("16:9")}
    var edge by remember{mutableIntStateOf(720)}
    var fill by remember{mutableStateOf(false)}
    var mute by remember{mutableStateOf(true)}
    var audio by remember{mutableStateOf<Uri?>(null)}
    var audioName by remember{mutableStateOf("")}
    var approved by remember{mutableStateOf(false)}
    var result by remember{mutableStateOf<RenderInputs.Probe?>(null)}
    var preview by remember{mutableStateOf(false)}
    val dimensions=RenderGeometry.size(edge,ratio)
    val total=clips.sumOf{it.length}
    val audioValid=mute||clips.all{it.probe.audio}||clips.none{it.probe.audio}
    val valid=clips.size in 2..12&&clips.all{it.valid}&&total in 2000L..600_000L&&audioValid
    val editable=!busy&&result==null
    DisposableEffect(folder){onDispose{
        val active=job
        if(active!=null&&!active.isCompleted){active.invokeOnCompletion{folder.deleteRecursively()};active.cancel()}
        else folder.deleteRecursively()
    }}
    val chooseAudio=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri ->
        if(uri!=null&&editable) {
            busy=true
            job=scope.launch {
                try {
                    val name=withContext(Dispatchers.IO){
                        val r=MediaMetadataRetriever()
                        try{
                            r.setDataSource(context,uri)
                            check(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)=="yes"&&r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)!="yes"){"Select an audio-only file"}
                            check((r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0)>0){"Unreadable audio duration"}
                        }finally{r.release()}
                        context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"Local audio"
                    }
                    audio=uri;audioName=name.take(120);mute=true;message="Replacement audio loops or trims to video duration."
                }catch(e:CancellationException){throw e}
                catch(e:Exception){message=e.message?.take(160)?:"Audio unavailable"}
                finally{busy=false;job=null}
            }
        }
    }
    val saveVideo=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        if(uri!=null&&result!=null&&!busy){
            busy=true;job=scope.launch{
                try{withContext(Dispatchers.IO){
                    val n=output.length();check(n>0)
                    val copied=(context.contentResolver.openOutputStream(uri,"w")?:error("No output stream")).use{out->output.inputStream().use{it.copyTo(out)}}
                    check(copied==n)
                };message="MP4 saved. Save credits separately."}
                catch(e:CancellationException){throw e}catch(_:Exception){message="Save failed; choose another destination."}
                finally{busy=false;job=null}
            }
        }
    }
    val saveCredits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null&&result!=null&&!busy){
            busy=true;job=scope.launch{
                try{
                    val report=buildString{
                        appendLine("StockFinder Pro — local merge")
                        appendLine("Geometry: "+dimensions.first+"x"+dimensions.second)
                        appendLine("Audio: "+(if(audio!=null)"User-selected: "+audioName+" (replacement, loop/trim)" else if(mute)"Muted" else "Source audio"))
                        clips.forEachIndexed{i,c->
                            val r=c.record
                            appendLine("Clip "+(i+1)+": "+r.title+"; "+c.start+"–"+c.end+"s")
                            appendLine("Creator: "+r.creator+"; Source: "+r.source)
                            appendLine("License: "+r.license+" "+r.licenseUrl+"; Credit: "+r.credit+"; Restrictions: "+r.restrictions)
                        }
                    }
                    withContext(Dispatchers.IO){(context.contentResolver.openOutputStream(uri,"w")?:error("No stream")).use{it.write(report.toByteArray())}}
                    message="Credits saved"
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Credits save failed"}
                finally{busy=false;job=null}
            }
        }
    }
    fun add(record:TransferRecord){
        if(!editable||clips.size>=12)return
        choosing=false;busy=true
        job=scope.launch{
            try{
                val p=withContext(Dispatchers.IO){check(store.verified(record));RenderInputs.probe(store.video(record))}
                clips=clips+MergeClip(record,p);clipIndex=clips.lastIndex;approved=false
            }catch(e:CancellationException){throw e}catch(_:Exception){message="Clip unavailable or unsupported"}
            finally{busy=false;job=null}
        }
    }
    fun update(i:Int,c:MergeClip){clips=clips.mapIndexed{index,old->if(index==i)c else old}}
    fun move(i:Int,d:Int){val t=i+d;if(t in clips.indices){clips=clips.toMutableList().apply{add(t,removeAt(i))};clipIndex=t}}
    fun render(){
        if(!editable||!valid||!approved)return
        busy=true;rendering=true;progress=null;message=""
        job=scope.launch{
            try{
                val inputs=withContext(Dispatchers.IO){
                    check(folder.isDirectory||folder.mkdirs());check(folder.usableSpace>64L*1024*1024){"Not enough free storage"}
                    output.delete()
                    clips.map{c->
                        check(store.verified(c.record)){"Source missing"}
                        val file=store.video(c.record);val p=RenderInputs.probe(file)
                        check(LocalEditPolicy.valid(c.from,c.to,p.durationMs)){"Source range changed"}
                        RenderInputs.Segment(file,c.record,requireNotNull(c.from),requireNotNull(c.to),p)
                    }
                }
                renderMovie(context,inputs,output,dimensions.first,dimensions.second,fill,mute,backgroundAudio=audio){progress=it}
                result=withContext(Dispatchers.IO){RenderInputs.probe(output)}
                message="Merge ready. Preview and save."
            }catch(e:TimeoutCancellationException){message="Render timed out"}
            catch(e:CancellationException){message="Render cancelled";throw e}
            catch(e:Exception){message=e.message?.take(160)?:"Merge failed"}
            finally{if(result==null)output.delete();busy=false;rendering=false;job=null}
        }
    }
    StudioPanel("Merge clips / audio",if(result!=null)"Discard / back" else "Back",onClose,!busy){
        if(result==null){
        EditorSections(listOf("Clips","Output","Audio","Review"),section,!busy){section=it}
        key(section){Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
            when(section){
            0 -> {
            Text("Ordered local clips · "+clips.size+"/12 · "+LocalEditPolicy.seconds(total)+"s",style=MaterialTheme.typography.titleMedium)
            OutlinedButton(enabled=editable&&clips.size<12,onClick={choosing=true}){Text("Add clip")}
            if(clips.isNotEmpty()){
                val i=clipIndex.coerceIn(0,clips.lastIndex)
                val c=clips[i]
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    TextButton(enabled=i>0&&!busy,onClick={clipIndex=i-1}){Text("Previous")}
                    Text("Clip "+(i+1)+"/"+clips.size,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                    TextButton(enabled=i<clips.lastIndex&&!busy,onClick={clipIndex=i+1}){Text("Next")}
                }
                Text((i+1).toString()+". "+c.record.title,style=MaterialTheme.typography.labelLarge,maxLines=2)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedTextField(c.start,{update(i,c.copy(start=it.take(12)))},Modifier.weight(1f),enabled=editable,singleLine=true,label={Text("IN (s)")})
                    OutlinedTextField(c.end,{update(i,c.copy(end=it.take(12)))},Modifier.weight(1f),enabled=editable,singleLine=true,label={Text("OUT (s)")})
                }
                Text("Source: "+LocalEditPolicy.seconds(c.probe.durationMs)+"s · "+if(c.valid)LocalEditPolicy.seconds(c.length)+"s selected" else "Invalid range",style=MaterialTheme.typography.labelSmall)
                Row{
                    TextButton(enabled=editable&&i>0,onClick={move(i,-1)}){Text("Up")}
                    TextButton(enabled=editable&&i<clips.lastIndex,onClick={move(i,1)}){Text("Down")}
                    TextButton(enabled=editable,onClick={clips=clips.filterIndexed{index,_->index!=i};clipIndex=i.coerceAtMost(clips.lastIndex).coerceAtLeast(0)}){Text("Remove")}
                }
                HorizontalDivider()
            }
            }
            1 -> {
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("16:9","9:16","1:1").forEach{v->FilterChip(ratio==v,{ratio=v},{Text(v)},enabled=editable)}}
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf(480,720,1080).forEach{v->FilterChip(edge==v,{edge=v},{Text(v.toString()+"p")},enabled=editable)}}
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                FilterChip(!fill,{fill=false},{Text("Fit")},enabled=editable)
                FilterChip(fill,{fill=true},{Text("Crop")},enabled=editable)
                FilterChip(mute,{mute=!mute},{Text("Mute originals")},enabled=editable&&audio==null)
            }
            }
            2 -> {
            Text("Audio",style=MaterialTheme.typography.titleMedium)
            OutlinedButton(enabled=editable,onClick={chooseAudio.launch(arrayOf("audio/*"))}){Text("Choose local audio")}
            if(audio!=null){
                Text(audioName+" · replaces original audio; loops/trims to video")
                TextButton(enabled=editable,onClick={audio=null;audioName=""}){Text("Remove audio")}
            }
            if(!audioValid)Text("Mixed source audio tracks: mute originals or use replacement audio.",color=MaterialTheme.colorScheme.error)
            }
            else -> {
            Text("Review export",style=MaterialTheme.typography.titleMedium)
            Text(clips.size.toString()+" clips · "+LocalEditPolicy.seconds(total)+"s · "+dimensions.first+"×"+dimensions.second)
            if(!valid)Text("Check clip ranges, total duration and audio settings.",color=MaterialTheme.colorScheme.error)
            Text("2–12 clips, 1s minimum each, maximum total 10 minutes. H.264 MP4 / AAC; device codec support required.",style=MaterialTheme.typography.bodySmall)
            Row{Checkbox(approved,{approved=it},enabled=editable);Text(if(clips.any{it.record.provider==com.techwadh.stockfinderpro.providers.Provider.PEXELS})"I have reviewed licenses, have audio rights and will not redistribute standalone Pexels footage." else "I have reviewed source licenses and have rights to the selected audio.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)}
            }
            }
        }}
        }
        if(!busy&&!preview&&clips.isNotEmpty()) {
            val p=result
            val c=clips[clipIndex.coerceIn(0,clips.lastIndex)]
            if(p!=null||c.valid) InlineEditPreview(if(p==null)store.video(c.record) else output,
                if(p==null)requireNotNull(c.from) else 0L,if(p==null)requireNotNull(c.to) else p.durationMs,
                dimensions.first,dimensions.second,fill,0,false,mute,rendered=p!=null,modifier=Modifier.weight(1f).fillMaxWidth())
            if(p==null&&audio!=null)Text("Selected clip preview only · replacement audio is heard in rendered output.",style=MaterialTheme.typography.labelSmall)
        } else if(result!=null) Spacer(Modifier.weight(1f))
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        progress?.let{if(rendering)Text("Render: "+it+"%")}
        if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
        if(result!=null){
            Text("Output: "+result!!.width+"×"+result!!.height+" · "+LocalEditPolicy.seconds(result!!.durationMs)+"s")
            Row{TextButton(enabled=!busy,onClick={preview=true}){Text("Preview MP4")};TextButton(enabled=!busy,onClick={result=null;output.delete();progress=null}){Text("Adjust")}}
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=!busy,onClick={saveCredits.launch("StockFinder_merge_credits.txt")},modifier=Modifier.weight(1f)){Text("Save credits")}
                Button(enabled=!busy,onClick={saveVideo.launch("StockFinder_merge.mp4")},modifier=Modifier.weight(1f)){Text("Save MP4")}
            }
        }else if(rendering)OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth()){Text("Cancel render")}
        else Button(enabled=editable,onClick={if(!valid)section=if(!audioValid)2 else 0 else if(!approved)section=3 else render()},modifier=Modifier.fillMaxWidth()){Text(if(!valid)"Check settings" else if(!approved)"Review & render" else "Render merge")}
    }
    if(choosing)AlertDialog(onDismissRequest={choosing=false},title={Text("Add saved clip")},text={
        Column(Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState())){
            records.forEach{r->TextButton(onClick={add(r)}){Text(r.title,maxLines=2)}}
        }
    },confirmButton={TextButton(onClick={choosing=false}){Text("Close")}})
    if(preview&&result!=null&&clips.isNotEmpty()){
        val r=clips.first().record;val p=result!!
        val clip=Footage(r.provider,r.clipId,"Merged video",r.creator,r.source,null,p.durationMs/1000.0,r.license,r.licenseUrl,r.credit,r.restrictions,listOf(Rendition(output.toURI().toString(),p.width,p.height,output.length(),"video/mp4")))
        ClipPreview(clip,localFile=output,showSource=false,onClose={preview=false})
    }
}
