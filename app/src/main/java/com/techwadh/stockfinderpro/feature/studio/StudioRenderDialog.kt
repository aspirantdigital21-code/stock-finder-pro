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
                    val report=buildString{
                        appendLine(StudioCodec.report(project))
                        narration.asset?.let{appendLine("Narration: "+it.name+" · "+StudioTimeline.seconds(it.durationMs)+"s; starts at timeline zero, trimmed to video if longer. User-provided audio.")}
                        music.asset?.let{appendLine("Music: "+it.name+" · "+StudioTimeline.seconds(it.durationMs)+"s; loop="+levels.loopMusic+"; user-provided audio.")}
                        appendLine("Audio mix: original "+(if(mute)0 else levels.source.percent)+"%, voice "+levels.voice.percent+"%, music "+levels.music.percent+"%; auto headroom; fades "+levels.source.fadeInMs+"/"+levels.source.fadeOutMs+", "+levels.voice.fadeInMs+"/"+levels.voice.fadeOutMs+", "+levels.music.fadeInMs+"/"+levels.music.fadeOutMs+" ms.")
                        appendLine("Visual effects: "+visual.transition.label+"; fade "+visual.fadeMs+" ms; intro="+visual.intro+"; outro="+visual.outro+"; motion="+visual.zoom.label+" "+visual.zoomPercent+"%; brightness="+visual.brightness+"; contrast="+visual.contrast+"; saturation="+visual.saturation)
                        appendLine("Burned captions: "+captions.enabled+"; font="+captions.style.font.label+"; color="+captions.style.color.label+"; position="+captions.style.position.label+"; size="+captions.style.sizePercent+"%; bold="+captions.style.bold+"; background="+captions.style.background)
                        if(captions.title.isNotBlank())appendLine("Opening title: "+captions.title+" · "+captions.titleSeconds+"s")
                        appendLine("Export profile: "+ratio+" · "+edge+"p · "+exportProfile.codec.label+" · FPS cap "+exportProfile.fps+" · target Mbps "+exportProfile.bitrateMbps+" (0=automatic/source)")
                        stats?.let{appendLine("Actual output: "+it.codec+" · "+(it.averageFps?.let{v->String.format(java.util.Locale.ROOT,"%.2f fps",v)}?:"FPS unknown")+" · bitrate "+(it.videoBitrate?.toString()?:"unknown")+" bps · encoder "+(it.encoder?:"unknown"))}
                        if(renderedCueLengths.isNotEmpty())appendLine("Effective scene timing (ms): "+renderedCueLengths.joinToString(", "))
                        appendLine("Rendered sources:")
                        rendered.forEachIndexed{i,s->
                            appendLine("Scene "+(i+1)+": "+s.record.title)
                            appendLine("Source: "+s.record.source)
                            appendLine("Creator: "+s.record.creator)
                            appendLine("License: "+s.record.license+" "+s.record.licenseUrl)
                            appendLine("Credit: "+s.record.credit)
                            appendLine("Restrictions: "+s.record.restrictions)
                            appendLine("Source edit: "+StudioTimeline.seconds(project.scenes[i].sourceStartMs)+"–"+StudioTimeline.seconds(project.scenes[i].sourceStartMs+project.scenes[i].seconds*1000L)+"s")
                        }
                    }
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
    val allSelected=count>0&&project.scenes.all{it.clip!=null}&&project.scenes.sumOf{it.seconds}<=600
    val currentSegments=project.scenes.indices.mapNotNull{local?.byScene?.get(it)?:prepared[it]?.segment}
    val mixed=currentSegments.any{it.probe.audio}&&currentSegments.any{!it.probe.audio}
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
        val transitionError=CrossDissolvePolicy.blocker(visual,count,mute,if(proxy)StudioProxyPolicy.EDGE else edge)
        if(transitionError!=null){message=transitionError;return}
        if(!proxy&&ExportPolicy.strict(edge,exportProfile)&&capability?.supported!=true){message="Choose a supported export profile first.";return}
        saveCreative()
        if(!proxy)stats=null
        proxyResult=null
        narration.stopPlayback();music.stopPlayback();running=true;proxyRendering=proxy;progress=null;message=""
        section=if(proxy)RenderSection.PREVIEW else RenderSection.RANGES
        val output=File(folder,if(proxy)"review_preview.mp4" else "storyboard.mp4")
        val (w,h)=if(proxy)StudioProxyPolicy.size(ratio) else RenderGeometry.size(edge,ratio)
        job=scope.launch{
            try{
                val checked=withContext(Dispatchers.IO){RenderInputs.plan(context,project)}
                local=checked
                val inputs=project.scenes.indices.mapNotNull{checked.byScene[it]?:prepared[it]?.segment?.takeIf{s->s.file.isFile}}
                check(inputs.size==count){"Some source ranges are missing; prepare again"}
                val duration=inputs.sumOf{it.endMs-it.startMs}.coerceIn(0,600000)
                val dissolve=CrossDissolvePolicy.active(visual,inputs.size)
                val budget=(if(proxy)StudioProxyPolicy.minimumFree(duration) else ExportPolicy.minimumFree(duration,edge,exportProfile))*(if(dissolve)2 else 1)
                check(folder.isDirectory&&folder.usableSpace>=budget){"Insufficient storage for estimated output and safety reserve. Lower bitrate or resolution."}
                output.delete()
                val assembled=if(dissolve)CrossDissolveEngine.assemble(context,inputs,folder,w,h,fill,visual.fadeMs){progress=it} else null
                val pieces=assembled?.segments?:inputs
                val cueLengths=assembled?.cueLengths?:inputs.map{it.endMs-it.startMs}
                renderMovie(context,pieces,output,w,h,fill,mute,
                    videoBitrate=if(proxy)StudioProxyPolicy.BITRATE else null,
                    narration=narration.asset,mix=StudioAudioMix(levels,music.asset),visual=visual,
                    captions=CaptionRender(captions,project.scenes.map{it.text}),
                    exportSettings=if(proxy)StudioProxyPolicy.profile else exportProfile,
                    onExportStats={if(!proxy)stats=it},timelineLengths=cueLengths){p->progress=if(dissolve)p?.let{50+it/2}else p}
                val actual=withContext(Dispatchers.IO){RenderInputs.probe(output)}
                val plannedMs=CrossDissolvePolicy.expected(project.scenes.map{it.seconds*1000L},visual)
                check(RenderGeometry.durationValid(actual.durationMs,plannedMs,count)){"Final timeline duration differs: "+actual.durationMs+" ms vs "+plannedMs+" ms planned. Review source ranges."}
                if(proxy){
                    proxyResult=StudioProxyResult(output,actual,inputs.first().record)
                    message="Combined preview ready. Close playback to return to editing."
                }else{
                    rendered=inputs;renderedCueLengths=cueLengths;resultProbe=actual;result=output
                    message="Render complete. Save the MP4 before closing."+if(kotlin.math.abs(actual.durationMs-plannedMs)>150L)" Actual "+StudioTimeline.seconds(actual.durationMs)+"s / planned "+StudioTimeline.seconds(plannedMs)+"s." else ""
                }
            }catch(e:TimeoutCancellationException){message=if(proxy)"Preview timed out; partial output removed." else "Render timed out; partial output removed."}
            catch(e:CancellationException){message=if(proxy)"Preview cancelled" else "Render cancelled";throw e}
            catch(e:Exception){message=e.message?.take(160)?:if(proxy)"Preview failed" else "Render failed"}
            finally{
                if((proxy&&proxyResult==null)||(!proxy&&result==null))output.delete()
                folder.listFiles()?.filter{it.name.startsWith("blend_")&&it.name.endsWith(".mp4")}?.forEach{it.delete()}
                running=false;proxyRendering=false;job=null
            }
        }
    }

    StudioPanel("Prepare & render",if(result!=null)"Discard / back" else "Back",{saveCreative();onClose()},!busy){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(ready.toString()+"/"+count+" scenes ready",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
            TextButton(enabled=!busy&&result==null,onClick={scope.launch{checkInputs()}}){Text("Recheck")}
        }
        LinearProgressIndicator(progress={if(count==0)0f else ready.toFloat()/count},modifier=Modifier.fillMaxWidth())
        if(missingAudio)Text("Saved audio unavailable. Open Voiceover or Audio mixer to replace or remove the attachment.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        if(!allSelected)Text("Select every scene. Maximum storyboard duration: 10 minutes.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(ratio+" · "+edge+"p · "+exportProfile.codec.label.substringBefore(" /")+" · "+(if(fill)"Crop" else "Fit"),Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
            TextButton(enabled=!busy&&result==null,onClick={section=RenderSection.RANGES;narration.stopPlayback();music.stopPlayback();showOptions=!showOptions}){Text(if(showOptions)"Hide settings" else "Settings")}
        }
        if(result==null)RenderSectionNav(section,!busy){next->
            narration.stopPlayback();music.stopPlayback();section=next;showOptions=next==RenderSection.RANGES
        }
        if(result==null)CreativeSettingsBar(currentCreative()!=project.creative,!busy,onSave={saveCreative(true)},onReset={
            val d=CreativeSettings()
            if(mute!=d.mute)resetPrepared()
            ratio=d.ratio;edge=d.edge;fill=d.fill;mute=d.mute;exportProfile=d.export;levels=d.mix;visual=d.visual;captions=d.captions
            approved=false;saveCreative(true)
        })
        val statusContent:@Composable ()->Unit={
            Text("Source ranges",style=MaterialTheme.typography.titleSmall)
            project.scenes.forEachIndexed{i,scene->
                val item=prepared[i]
                val status=when{
                    local?.byScene?.containsKey(i)==true->"Local copy ready · reuse"
                    item!=null->{
                        val length=item.segment.endMs-item.segment.startMs
                        val delta=length-scene.seconds*1000L
                        "Segment ready · "+(item.bytesRead/1048576.0).let{String.format(java.util.Locale.ROOT,"%.1f",it)}+" MiB read"+
                            if(kotlin.math.abs(delta)>150L)" · "+StudioTimeline.seconds(length)+"s prepared (small timing difference)" else ""
                    }
                    active==i->"Preparing · "+(progress?.let{it.toString()+"%"}?:"connecting")+" · "+(bytes/1024)+" KiB read"
                    failures.containsKey(i)->failures[i].orEmpty()
                    scene.clip==null->"Select footage"
                    else->"Needs selected range"
                }
                Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant){
                    Column(Modifier.fillMaxWidth().padding(8.dp)){
                        Text("Scene "+(i+1)+" · "+StudioTimeline.seconds(scene.sourceStartMs)+"–"+StudioTimeline.seconds(scene.sourceStartMs+scene.seconds*1000L)+"s",style=MaterialTheme.typography.titleSmall)
                        scene.clip?.let{Text(it.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)}
                        Text(status,style=MaterialTheme.typography.bodySmall,color=if(failures.containsKey(i))MaterialTheme.colorScheme.error else if(item!=null||local?.byScene?.containsKey(i)==true)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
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
                Text((if(project.scenes.any{it.clip?.key?.startsWith("PEXELS:")==true})"I reviewed licenses and will not redistribute standalone Pexels footage." else "I reviewed the footage and licenses and will export only permitted edits.")+(if(narration.asset!=null||music.asset!=null)" I have rights to the imported or recorded audio." else ""),style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
            }
            Text("Existing local copies are reused. Remote ranges are prepared temporarily; servers may send extra data. No automatic full-file download.",style=MaterialTheme.typography.bodySmall)
            Text(if(narration.persistent)"Audio attachments are stored privately with this project." else "Unsaved draft: audio is temporary; save the project before attaching permanent audio.",style=MaterialTheme.typography.labelSmall)
            if(narration.asset!=null||music.asset!=null)Text("Audio mixer settings apply to the final render. Use only audio you have rights to.",style=MaterialTheme.typography.bodySmall)
            CrossDissolvePolicy.blocker(visual,count,mute,edge)?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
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
                    if(StudioProxyPolicy.canGenerate(ready,count,approved,missingAudio,busy,allSelected)&&CrossDissolvePolicy.blocker(visual,count,mute,StudioProxyPolicy.EDGE)==null)
                        Button(onClick={render(true)},modifier=Modifier.fillMaxWidth()){Text("Generate combined preview")}
                    else Button(enabled=!busy,onClick={section=RenderSection.RANGES;showOptions=true},modifier=Modifier.fillMaxWidth()){Text("Review source ranges")}
                }
                section!=RenderSection.RANGES->Button(enabled=!busy,onClick={saveCreative();narration.stopPlayback();music.stopPlayback();section=RenderSection.RANGES;showOptions=true},modifier=Modifier.fillMaxWidth()){Text("Review & continue")}
                ready<count->Button(enabled=!busy&&approved&&allSelected,onClick={prepareMissing()},modifier=Modifier.fillMaxWidth()){
                    Text(if(failures.isEmpty())"Prepare "+(count-ready)+" missing ranges" else "Retry "+(count-ready)+" missing ranges")
                }
                else->Button(enabled=!busy&&!missingAudio&&approved&&allSelected&&CrossDissolvePolicy.blocker(visual,count,mute,edge)==null&&(!ExportPolicy.strict(edge,exportProfile)||capability?.supported==true),onClick={render()},modifier=Modifier.fillMaxWidth()){Text("Render MP4")}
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
        if(file!=null&&info!=null&&source!=null){
            val item=com.techwadh.stockfinderpro.core.search.Footage(source.provider,"rendered-storyboard","Rendered storyboard","",source.source,null,info.durationMs/1000.0,"",null,"","",listOf(com.techwadh.stockfinderpro.core.search.Rendition(file.toURI().toString(),info.width,info.height,file.length(),"video/mp4")))
            com.techwadh.stockfinderpro.feature.player.ClipPreview(item,localFile=file,showSource=false,onClose={previewResult=false})
        }
    }
}
