package com.techwadh.stockfinderpro.feature.studio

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import java.io.File

@Composable
internal fun StudioRenderDialog(project:StudioProject,onClose:()->Unit,onSaveCreative:(CreativeSettings)->Boolean,projectId:String?,audioStore:ProjectAudioStore){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var local by remember{mutableStateOf<RenderInputs.Plan?>(null)}
    val prepared=remember{mutableStateMapOf<Int,PreparedScene>()}
    val failures=remember{mutableStateMapOf<Int,String>()}
    var checking by remember{mutableStateOf(true)}
    var job by remember{mutableStateOf<Job?>(null)}
    var running by remember{mutableStateOf(false)}
    var preparing by remember{mutableStateOf(false)}
    var saving by remember{mutableStateOf(false)}
    var progress by remember{mutableStateOf<Int?>(null)}
    var active by remember{mutableIntStateOf(-1)}
    var bytes by remember{mutableLongStateOf(0L)}
    var result by remember{mutableStateOf<File?>(null)}
    var resultProbe by remember{mutableStateOf<RenderInputs.Probe?>(null)}
    var previewResult by remember{mutableStateOf(false)}
    var proxyResult by remember{mutableStateOf<StudioProxyResult?>(null)}
    var proxyRendering by remember{mutableStateOf(false)}
    var rendered by remember{mutableStateOf<List<RenderInputs.Segment>>(emptyList())}
    var renderedCueLengths by remember{mutableStateOf<List<Long>>(emptyList())}
    var message by remember{mutableStateOf("")}
    var ratio by remember{mutableStateOf(project.creative.ratio)}
    var edge by remember{mutableIntStateOf(project.creative.edge)}
    var exportProfile by remember{mutableStateOf(project.creative.export)}
    var capability by remember{mutableStateOf<EncoderCapabilities.Check?>(null)}
    var stats by remember{mutableStateOf<ExportStats?>(null)}
    LaunchedEffect(edge,ratio,exportProfile){
        capability=null;delay(180)
        val (width,height)=RenderGeometry.size(edge,ratio)
        capability=withContext(Dispatchers.IO){EncoderCapabilities.check(width,height,exportProfile)}
    }
    var fill by remember{mutableStateOf(project.creative.fill)}
    var mute by remember{mutableStateOf(project.creative.mute)}
    var approved by remember{mutableStateOf(false)}
    var showOptions by remember{mutableStateOf(true)}
    var section by remember{mutableStateOf(RenderSection.RANGES)}
    var captions by remember{mutableStateOf(project.creative.captions)}
    var visual by remember{mutableStateOf(project.creative.visual)}
    var levels by remember{mutableStateOf(project.creative.mix)}
    val folder=remember{File(context.cacheDir,"render_"+java.util.UUID.randomUUID()).apply{mkdirs()}}
    val segmentEngine=remember(context){StudioSegmentEngine(context)}
    val narration=remember(folder){NarrationSession(context,File(context.cacheDir,"voice_"+java.util.UUID.randomUUID()),scope,"Narration",audioStore,projectId,ProjectAudioTrack.VOICE)}
    val music=remember(folder){NarrationSession(context,File(context.cacheDir,"music_"+java.util.UUID.randomUUID()),scope,"Music",audioStore,projectId,ProjectAudioTrack.MUSIC)}
    LaunchedEffect(folder){narration.restore();music.restore()}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle,narration){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP){narration.onBackground();music.onBackground()}}
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    DisposableEffect(folder){onDispose{
        val activeJob=job
        if(activeJob!=null&&!activeJob.isCompleted){activeJob.invokeOnCompletion{folder.deleteRecursively()};activeJob.cancel()}
        else folder.deleteRecursively()
        narration.close();music.close()
    }}
    fun resetPrepared(){
        prepared.values.forEach{it.segment.file.delete()}
        prepared.clear();failures.clear()
        message="Output settings changed. Prepare missing segments again."
    }
    suspend fun checkInputs(){
        checking=true
        try{local=withContext(Dispatchers.IO){RenderInputs.plan(context,project)}}
        catch(e:CancellationException){throw e}catch(_:Exception){local=null;message="Could not inspect local files. Recheck."}
        finally{checking=false}
    }
    LaunchedEffect(project.scenes){checkInputs()}
    fun currentCreative()=CreativeSettings(ratio,edge,fill,mute,exportProfile,levels,visual,captions)
    fun saveCreative(notify:Boolean=false){
        val current=currentCreative()
        val saved=onSaveCreative(current)
        if(notify||!saved)message=if(saved)"Creative settings saved to project." else "Settings retained in draft only; project slots full. Back up the draft."
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        val file=result
        if(uri!=null&&file!=null){
            saving=true
            scope.launch{
                try{
                    withContext(Dispatchers.IO){
                        val copied=(context.contentResolver.openOutputStream(uri,"w")?:error("No output stream")).use{out->file.inputStream().use{it.copyTo(out)}}
                        check(copied==file.length())
                    }
                    message="MP4 exported. Save credits separately."
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Export failed; retry with a new destination."}
                finally{saving=false}
            }
        }
    }
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null){
            saving=true
            scope.launch{
                try{
                    val report=StudioRenderReport.credits(project,currentCreative(),narration.asset,music.asset,stats,rendered,renderedCueLengths)
                    withContext(Dispatchers.IO){(context.contentResolver.openOutputStream(uri,"w")?:error("No stream")).use{it.write(report.toByteArray(Charsets.UTF_8))}}
                    message="Credits exported"
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Credits export failed"}
                finally{saving=false}
            }
        }
    }
    val subtitleExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")){uri->
        if(uri!=null&&result!=null&&rendered.size==project.scenes.size){
            saving=true
            scope.launch{
                try{
                    val cues=CaptionPolicy.cues(project.scenes.map{it.text},renderedCueLengths)
                    withContext(Dispatchers.IO){
                        (context.contentResolver.openOutputStream(uri,"w")?:error("No stream")).use{it.write(CaptionPolicy.srt(cues).toByteArray(Charsets.UTF_8))}
                    }
                    message="Rendered-range SRT exported"
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Subtitle export failed"}finally{saving=false}
            }
        }
    }
    val renderBusy=running||preparing||checking||saving
    val busy=renderBusy||narration.busy||music.busy
    LaunchedEffect(music.asset,narration.asset){approved=false}
    val missingAudio=narration.missingSaved||music.missingSaved
    val count=project.scenes.size
    val ready=project.scenes.indices.count{local?.byScene?.containsKey(it)==true||prepared.containsKey(it)}
    val allSelected=count>0&&project.scenes.all(StudioImagePolicy::selected)&&project.scenes.sumOf{it.seconds}<=600
    val currentSegments=project.scenes.indices.mapNotNull{local?.byScene?.get(it)?:prepared[it]?.segment}
    val mixed=currentSegments.any{it.probe.audio}&&currentSegments.any{!it.probe.audio}
    fun transitionBlocker(targetEdge:Int)=StudioImagePolicy.blocker(project,visual,mute)?:CrossDissolvePolicy.blocker(visual,count,mute,targetEdge)
    fun prepareMissing(){
        if(busy||!approved||!allSelected)return
        saveCreative();narration.stopPlayback();music.stopPlayback();preparing=true;message="";progress=null;showOptions=false;section=RenderSection.RANGES
        segmentEngine.startBatch()
        job=scope.launch{
            try{
                checkInputs()
                for(i in project.scenes.indices){
                    ensureActive()
                    if(local?.byScene?.containsKey(i)==true||prepared.containsKey(i))continue
                    active=i;bytes=0;progress=null;failures.remove(i)
                    if(project.scenes[i].image!=null){failures[i]="Vault image missing or failed integrity check. Reselect it in Studio.";continue}
                    try{
                        val file=File(folder,"segment_"+i+".mp4")
                        val item=segmentEngine.prepare(project.scenes[i],file,mute){p,n->progress=p;bytes=n}
                        prepared[i]=item
                    }catch(e:TimeoutCancellationException){failures[i]="Preparation timed out. Retry."}
                    catch(e:CancellationException){throw e}
                    catch(e:Exception){failures[i]=(if(e is SegmentFailure)e.message.orEmpty() else "Preparation · "+SegmentPolicy.failureType(e)).take(240)}
                }
                message=if(failures.isEmpty())"Selected ranges are ready." else "Some ranges failed. See each scene error. Retry missing ranges; no full-file fallback is automatic."
            }catch(e:CancellationException){message="Preparation cancelled. Ready ranges retained.";throw e}
            finally{preparing=false;active=-1;job=null;progress=null}
        }
    }
    fun render(proxy:Boolean=false){
        if(!StudioProxyPolicy.canGenerate(ready,count,approved,missingAudio,busy,allSelected))return
        val transitionError=transitionBlocker(if(proxy)StudioProxyPolicy.EDGE else edge)
        if(transitionError!=null){message=transitionError;return}
        if(!proxy&&ExportPolicy.strict(edge,exportProfile)&&capability?.supported!=true){message="Choose a supported export profile first.";return}
        saveCreative()
        if(!proxy)stats=null
        proxyResult=null
        narration.stopPlayback();music.stopPlayback();running=true;proxyRendering=proxy;progress=null;message=""
        section=if(proxy)RenderSection.PREVIEW else RenderSection.RANGES
        val request=StudioRenderRequest(project,currentCreative(),narration.asset,music.asset,proxy)
        val preparedSnapshot=prepared.toMap()
        job=scope.launch{
            try{
                val checked=withContext(Dispatchers.IO){RenderInputs.plan(context,request.project)}
                local=checked
                val inputs=request.project.scenes.indices.mapNotNull{checked.byScene[it]?:preparedSnapshot[it]?.segment?.takeIf{s->s.file.isFile}}
                val outcome=StudioRenderPipeline.run(context,request,inputs,folder){progress=it}
                if(proxy){
                    proxyResult=StudioProxyResult(outcome.file,outcome.probe,outcome.sources.first().record)
                    message="Combined preview ready. Close playback to return to editing."
                }else{
                    rendered=outcome.sources;renderedCueLengths=outcome.cueLengths;resultProbe=outcome.probe;result=outcome.file;stats=outcome.stats
                    message="Render complete. Save the MP4 before closing."+if(kotlin.math.abs(outcome.probe.durationMs-outcome.plannedMs)>150L)" Actual "+StudioTimeline.seconds(outcome.probe.durationMs)+"s / planned "+StudioTimeline.seconds(outcome.plannedMs)+"s." else ""
                }
            }catch(e:TimeoutCancellationException){message=if(proxy)"Preview timed out; partial output removed." else "Render timed out; partial output removed."}
            catch(e:CancellationException){message=if(proxy)"Preview cancelled" else "Render cancelled";throw e}
            catch(e:Exception){message=e.message?.take(160)?:if(proxy)"Preview failed" else "Render failed"}
            finally{running=false;proxyRendering=false;job=null}
        }
    }

    StudioPanel("Prepare & render",if(result!=null)"Discard / back" else "Back",{saveCreative();onClose()},!busy){
        StudioReadinessHeader(ready,count,ratio+" · "+edge+"p · "+exportProfile.codec.label.substringBefore(" /")+" · "+(if(fill)"Crop" else "Fit"),
            !busy&&result==null,section==RenderSection.RANGES&&showOptions,
            onRecheck={scope.launch{checkInputs()}},onSettings={
                val wasRanges=section==RenderSection.RANGES
                section=RenderSection.RANGES;narration.stopPlayback();music.stopPlayback()
                showOptions=if(wasRanges)!showOptions else true
            })
        if(missingAudio)Text("Saved audio unavailable. Open Voiceover or Audio mixer to replace or remove the attachment.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        if(!allSelected)Text("Select every scene. Maximum storyboard duration: 10 minutes.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        if(result==null)RenderSectionNav(section,!busy){next->
            narration.stopPlayback();music.stopPlayback();section=next;showOptions=next==RenderSection.RANGES
        }
        if(result==null)CreativeSettingsBar(currentCreative()!=project.creative,!busy,onSave={saveCreative(true)},onReset={
            val d=CreativeSettings()
            if(mute!=d.mute)resetPrepared()
            ratio=d.ratio;edge=d.edge;fill=d.fill;mute=d.mute;exportProfile=d.export;levels=d.mix;visual=d.visual;captions=d.captions
            approved=false;saveCreative(true)
        })
        val statusContent:@Composable ()->Unit={StudioSourceRanges(project,local,prepared,failures,active,progress,bytes)}
        val optionsContent:@Composable ()->Unit={
            val editable=!busy&&result==null
            ExportSettingsPanel(edge,ratio,exportProfile,capability,project.scenes.sumOf{it.seconds*1000L},editable){e,r,p->
                if(edge!=e||ratio!=r||exportProfile!=p){edge=e;ratio=r;exportProfile=p;capability=null}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                FilterChip(selected=!fill,onClick={if(fill){fill=false}},label={Text("Fit")},enabled=editable)
                FilterChip(selected=fill,onClick={if(!fill){fill=true}},label={Text("Fill / crop")},enabled=editable)
                FilterChip(selected=mute,onClick={mute=!mute;resetPrepared()},label={Text("Mute")},enabled=editable)
            }
            if(mixed&&!mute)Text("Missing original audio tracks will be silent.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(checked=approved,onCheckedChange={approved=it},enabled=editable)
                Text((if(project.scenes.any{it.clip?.key?.startsWith("PEXELS:")==true})"I reviewed licenses and will not redistribute standalone Pexels footage." else "I reviewed the media and licenses and will export only permitted edits.")+(if(narration.asset!=null||music.asset!=null)" I have rights to the imported or recorded audio." else ""),style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
            }
            Text("Existing local copies are reused. Remote ranges are prepared temporarily; servers may send extra data. No automatic full-file download.",style=MaterialTheme.typography.bodySmall)
            Text(if(narration.persistent)"Audio attachments are stored privately with this project." else "Unsaved draft: audio is temporary; save the project before attaching permanent audio.",style=MaterialTheme.typography.labelSmall)
            if(narration.asset!=null||music.asset!=null)Text("Audio mixer settings apply to the final render. Use only audio you have rights to.",style=MaterialTheme.typography.bodySmall)
            transitionBlocker(edge)?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
            if(visual.active)Text("Visual effects · "+visual.transition.label+" · "+visual.zoom.label,style=MaterialTheme.typography.labelMedium)
            if(captions.active)Text("Text · "+(if(captions.enabled)"Subtitles" else "No subtitles")+(if(captions.title.isNotBlank())" · Opening title" else ""),style=MaterialTheme.typography.labelMedium)
            Text("Keep Studio open. Originals remain unchanged.",style=MaterialTheme.typography.labelSmall)
            if(result!=null)Text("Validated MP4 · "+(result?.length()?.div(1024))+" KiB",style=MaterialTheme.typography.titleSmall)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
            if(section==RenderSection.VOICE) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                NarrationPanel(narration,project.scenes.sumOf{it.seconds*1000L},project.script,!renderBusy){
                    approved=false
                }
            }else if(section==RenderSection.TEXT) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                CaptionsPanel(project,captions,ratio,!busy&&result==null){captions=it}
            }else if(section==RenderSection.EFFECTS) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                VideoEffectsPanel(visual,!busy&&result==null,project.scenes.map{it.seconds*1000L},mute,edge){visual=it}
            }else if(section==RenderSection.PREVIEW) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                StudioProxyPanel(currentCreative(),ready,count,approved,missingAudio,narration.asset,music.asset,proxyRendering,project.scenes.sumOf{it.seconds*1000L})
            }else if(section==RenderSection.MIX) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                AudioMixerPanel(narration,music,levels,!mute,project.scenes.sumOf{it.seconds*1000L},!renderBusy,
                    onSourceEnabled={if(mute==it){mute=!it;resetPrepared()}},onLevels={levels=it},onVoice={music.stopPlayback();section=RenderSection.VOICE})
            }else if(showOptions&&maxWidth>=600.dp)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){statusContent()}
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){optionsContent()}
            }else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
                if(showOptions){optionsContent();HorizontalDivider()};statusContent()
            }
        }
        if(renderBusy){
            val p=progress
            if(p==null)LinearProgressIndicator(Modifier.fillMaxWidth())else LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth())
            Text(when{preparing->"Preparing scene "+(active+1)+" / "+count;running->(if(proxyRendering)"Generating preview " else "Rendering ")+(p?.let{it.toString()+"%"}?:"…");saving->"Saving…";else->"Checking local sources…"},style=MaterialTheme.typography.labelSmall)
        }
        if(result!=null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            resultProbe?.let{Text("${it.width}×${it.height} · "+StudioTimeline.seconds(it.durationMs)+"s",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)}
            TextButton(enabled=!busy,onClick={previewResult=true}){Text("Preview MP4")}
        }
        if(result!=null)stats?.let{info->Text(info.codec+" · "+(info.averageFps?.let{String.format(java.util.Locale.ROOT,"%.1f fps",it)}?:"FPS unknown")+" · "+(info.videoBitrate?.let{String.format(java.util.Locale.ROOT,"%.1f Mbps",it/1_000_000.0)}?:"bitrate unknown"),style=MaterialTheme.typography.labelMedium)}
        if(result!=null&&project.scenes.any{it.text.isNotBlank()})OutlinedButton(enabled=!busy,onClick={subtitleExport.launch("StockFinder_rendered.srt")},modifier=Modifier.fillMaxWidth()){Text("Save timed SRT")}
        if(message.isNotBlank())Text(message,maxLines=3,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            when{
                (narration.busy||music.busy)->Text("Finish or discard the audio operation first.",style=MaterialTheme.typography.bodySmall)
                running||preparing->OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth()){Text("Cancel")}
                result!=null->{
                    OutlinedButton(enabled=!busy,onClick={credits.launch("StockFinder_credits.txt")},modifier=Modifier.weight(1f)){Text("Save credits")}
                    Button(enabled=!busy,onClick={export.launch("StockFinder_storyboard.mp4")},modifier=Modifier.weight(1f)){Text("Save MP4")}
                }
                section==RenderSection.PREVIEW->{
                    if(StudioProxyPolicy.canGenerate(ready,count,approved,missingAudio,busy,allSelected)&&transitionBlocker(StudioProxyPolicy.EDGE)==null)
                        Button(onClick={render(true)},modifier=Modifier.fillMaxWidth()){Text("Generate combined preview")}
                    else Button(enabled=!busy,onClick={section=RenderSection.RANGES;showOptions=true},modifier=Modifier.fillMaxWidth()){Text("Review source ranges")}
                }
                section!=RenderSection.RANGES->Button(enabled=!busy,onClick={saveCreative();narration.stopPlayback();music.stopPlayback();section=RenderSection.RANGES;showOptions=true},modifier=Modifier.fillMaxWidth()){Text("Review & continue")}
                ready<count->Button(enabled=!busy&&approved&&allSelected,onClick={prepareMissing()},modifier=Modifier.fillMaxWidth()){
                    Text(if(failures.isEmpty())"Prepare "+(count-ready)+" missing ranges" else "Retry "+(count-ready)+" missing ranges")
                }
                else->Button(enabled=!busy&&!missingAudio&&approved&&allSelected&&transitionBlocker(edge)==null&&(!ExportPolicy.strict(edge,exportProfile)||capability?.supported==true),onClick={render()},modifier=Modifier.fillMaxWidth()){Text("Render MP4")}
            }
        }
    }
    proxyResult?.let{review->
        StudioProxyPlayer(review,onClose={proxyResult=null;message="Preview closed. Generate a new preview after changes."})
    }
    if(previewResult){
        val file=result
        val info=resultProbe
        val source=rendered.firstOrNull()?.record
        if(file!=null&&info!=null&&source==null){
            StudioRenderedLocalPlayer(file,info,"Rendered storyboard"){previewResult=false}
        }else if(file!=null&&info!=null&&source!=null){
            val item=com.techwadh.stockfinderpro.core.search.Footage(source.provider,"rendered-storyboard","Rendered storyboard","",source.source,null,info.durationMs/1000.0,"",null,"","",listOf(com.techwadh.stockfinderpro.core.search.Rendition(file.toURI().toString(),info.width,info.height,file.length(),"video/mp4")))
            com.techwadh.stockfinderpro.feature.player.ClipPreview(item,localFile=file,showSource=false,onClose={previewResult=false})
        }
    }
}
