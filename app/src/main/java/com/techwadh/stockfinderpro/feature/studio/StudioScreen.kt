package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.saveable.rememberSaveable
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.providers.*
import com.techwadh.stockfinderpro.feature.player.PreviewRequest
import com.techwadh.stockfinderpro.feature.player.TrimRequest
import com.techwadh.stockfinderpro.feature.transfers.DownloadChoice
import kotlinx.coroutines.*

@Composable
fun StudioScreen(workspace:StudioWorkspace,loader:ImageLoader,openPreview:(PreviewRequest)->Unit,openTransfers:()->Unit,overlayHost:StudioOverlayHost) {
    val context=LocalContext.current.applicationContext
    val project=workspace.project
    var managerOpen by remember{mutableStateOf(false)}
    var deleteProject by remember{mutableStateOf<SavedStudio?>(null)}
    val scope=rememberCoroutineScope()
    val providers=remember(context){FootageProviders(SecureHttp(),PixabayCache(context))}
    val credentials=remember(context){CredentialStore(context)}
    var active by rememberSaveable{mutableIntStateOf(-1)}
    var expanded by rememberSaveable{mutableIntStateOf(0)}
    var searchState by remember{mutableStateOf<SceneSearch?>(null)}
    val source=project.source.name
    val orientation=project.orientation.name
    val quality=project.quality.name
    val batch=remember{mutableStateMapOf<Int,List<MatchCandidate>>()}
    var batchProgress by remember{mutableStateOf("")}
    val batchFailures=remember{mutableStateMapOf<Int,String>()}
    var batchDone by remember{mutableIntStateOf(0)}
    var batchTotal by remember{mutableIntStateOf(0)}
    var storyboard by rememberSaveable{mutableStateOf(false)}
    var showWeak by rememberSaveable{mutableStateOf(false)}
    var reuseRequest by remember{mutableStateOf<Pair<Int,Footage>?>(null)}
    var visible by rememberSaveable{mutableIntStateOf(8)}
    val engine=remember(providers){StudioSearchEngine(providers)}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var task by remember{mutableStateOf<Job?>(null)}
    var download by remember{mutableStateOf<Footage?>(null)}
    var preferred by remember{mutableStateOf<String?>(null)}
    var replaceScenes by remember{mutableStateOf(false)}
    var exportText by remember{mutableStateOf<String?>(null)}
    var timelineOpen by rememberSaveable{mutableStateOf(false)}
    var renderOpen by remember{mutableStateOf(false)}
    var timingMessage by remember{mutableStateOf("")}
    var jsonText by remember{mutableStateOf<String?>(null)}
    var subtitleText by remember{mutableStateOf<String?>(null)}
    val jsonExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val data=jsonText;jsonText=null
        if(uri!=null&&data!=null)scope.launch {
            try {withContext(Dispatchers.IO){(context.contentResolver.openOutputStream(uri,"w") ?: error("No stream")).use{it.write(data.toByteArray(Charsets.UTF_8))}};message="Timeline JSON exported"}
            catch(e:CancellationException){throw e}catch(_:Exception){message="Timeline export failed"}
        }
    }
    val subtitleExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")){uri->
        val data=subtitleText;subtitleText=null
        if(uri!=null&&data!=null)scope.launch {
            try {withContext(Dispatchers.IO){(context.contentResolver.openOutputStream(uri,"w") ?: error("No stream")).use{it.write(data.toByteArray(Charsets.UTF_8))}};message="Subtitles exported"}
            catch(e:CancellationException){throw e}catch(_:Exception){message="Subtitle export failed"}
        }
    }
    fun save(next:StudioProject) {
        workspace.save(next)
    }
    fun update(index:Int,change:(StudioScene)->StudioScene) {
        val current=workspace.project
        val old=current.scenes[index];val changed=change(old)
        val next=if(changed.image!=null)changed.copy(clip=null,sourceStartMs=0,seconds=changed.seconds.coerceIn(1,StudioImagePolicy.MAX_SECONDS))
            else if(old.clip?.key!=changed.clip?.key||old.image!=changed.image)changed.copy(sourceStartMs=0) else changed
        if(old.text!=next.text || old.keyword!=next.keyword || old.seconds!=next.seconds) {batch.remove(index);batchFailures.remove(index);if(active==index){searchState=null;active=-1}}
        save(current.copy(scenes=current.scenes.mapIndexed{i,s->if(i==index)next else s}))
    }
    fun selectFootage(index:Int,clip:Footage,confirmed:Boolean=false){
        if(busy||index !in workspace.project.scenes.indices)return
        if(!confirmed&&ContextualFootageMatcher.reusedIn(workspace.project,index,clip).isNotEmpty()){reuseRequest=index to clip;return}
        update(index){it.copy(image=null,clip=StudioClip(clip.key,clip.title,clip.provider.label,clip.creator,clip.sourceUrl,clip.license,clip.credit,clip.restrictions,clip.thumbnail,StudioTimeline.durationMs(clip.duration)))}
    }
    fun resetSearch() { reuseRequest=null; active=-1;expanded=0;searchState=null;message="";visible=8;showWeak=false;batch.clear();batchFailures.clear();batchDone=0;batchTotal=0;batchProgress="";storyboard=false }
    fun generate() {
        resetSearch()
        save(project.copy(scenes=ScenePlanner.split(project.script)))
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val data=exportText;exportText=null
        if(uri!=null&&data!=null)scope.launch {
            try { withContext(Dispatchers.IO){(context.contentResolver.openOutputStream(uri,"w") ?: error("No stream")).use{it.write(data.toByteArray(Charsets.UTF_8))}};message="Storyboard exported" }
            catch(e:CancellationException){throw e}
            catch(_:Exception){message="Export failed"}
        }
    }
    fun search(index:Int,more:Boolean=false) {
        if(busy)return
        val scene=project.scenes[index]
        val q=SearchPolicy.clean(scene.keyword)
        if(q.isBlank()){message="Enter a footage keyword";return}
        val filters=Filters(source=Source.valueOf(source),orientation=Orientation.valueOf(orientation),quality=Quality.valueOf(quality))
        active=index;expanded=index;busy=true
        if(!more){searchState=null;visible=8;showWeak=false}
        message="Searching scene ${index+1}…"
        task=scope.launch {
            try {
                val apiKey=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                val pexelsKey=withContext(Dispatchers.IO){credentials.read(Provider.PEXELS.name)}
                val initial=if(more)searchState ?: error("No search") else SceneSearch.start(q,VisualMatcher.queries(scene.text,q),filters.source,apiKey!=null,pexelsKey!=null)
                searchState=initial
                val next=engine.next(initial,apiKey,filters,pexelsKey){searchState=it}
                searchState=next
                if(more)visible=(visible+8).coerceAtMost(SceneSearch.MAX_ITEMS)
                message="${next.items.size} candidates · ${if(next.canLoad)"more pages available" else if(next.items.size>=SceneSearch.MAX_ITEMS)"scene limit reached; refine query" else "provider pages exhausted"}"
            } catch(e:CancellationException){message="Search cancelled";throw e}
            catch(_:Exception){message="Search could not complete. Try again."}
            finally{busy=false;task=null}
        }
    }
    fun resolveSelected(index:Int,forDownload:Boolean,forTrim:Boolean=false) {
        if(busy)return
        val ref=workspace.project.scenes.getOrNull(index)?.clip ?: return
        busy=true;message="Opening selected scene ${index+1}…"
        task=scope.launch {
            try {
                val cached=(searchState?.items.orEmpty()+batch.values.flatten().map{it.footage}).firstOrNull{it.key==ref.key}
                val clip=cached ?: when(ref.key.substringBefore(':')) {
                    Provider.WIKIMEDIA.name->providers.wikimediaById(ref.key.substringAfter(':'))
                    Provider.PIXABAY.name->{
                        val k=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                        if(k==null)throw IllegalStateException("Missing key")
                        providers.pixabayById(ref.key.substringAfter(':'),k)
                    }
                    Provider.PEXELS.name->{val k=withContext(Dispatchers.IO){credentials.read(Provider.PEXELS.name)}?:error("Pexels key missing");providers.pexelsById(ref.key.substringAfter(':'),k)}
                    else->null
                }
                if(clip==null || clip.key!=ref.key) {message="Selected clip unavailable. Edit scene to replace it."}
                else {
                    message=""
                    val length=StudioTimeline.durationMs(clip.duration)
                    if(length!=null && ref.durationMs!=length)update(index){it.copy(clip=ref.copy(durationMs=length))}
                    if(forDownload){preferred=null;download=clip}
                    else if(forTrim){
                        val current=workspace.project.scenes.getOrNull(index) ?: return@launch
                        openPreview(PreviewRequest(clip,trim=TrimRequest(current.sourceStartMs,current.seconds){start,seconds,duration->
                            if(workspace.project.scenes.getOrNull(index)?.clip?.key==ref.key){
                                update(index){it.copy(sourceStartMs=start,seconds=seconds,clip=it.clip?.copy(durationMs=duration))}
                                message="Scene "+(index+1)+" range updated · "+StudioTimeline.seconds(start)+"–"+StudioTimeline.seconds(start+seconds*1000L)+"s"
                            }
                        }))
                    }else openPreview(PreviewRequest(clip,onDownload={variant->preferred=variant.url;download=clip}))
                }
            }catch(e:CancellationException){message="Cancelled";throw e}
            catch(_:Exception){message="Could not open selected clip. Check connection or API settings."}
            finally{busy=false;task=null}
        }
    }
    fun refreshTiming() {
        if(busy || workspace.project.scenes.isEmpty())return
        val snapshot=workspace.project
        val pending=snapshot.scenes.mapNotNull{it.clip}.filter{it.durationMs==null}.distinctBy{it.key}
        if(pending.isEmpty()){timingMessage="All selected source durations are known.";return}
        busy=true;timingMessage="Checking source durations…"
        task=scope.launch {
            var recovered=0
            try {
                val store=com.techwadh.stockfinderpro.core.transfer.TransferStore(context)
                val keys=pending.map{it.key}.toSet()
                val records=withContext(Dispatchers.IO){store.records().filter{it.provider.name+":"+it.clipId in keys&&store.verified(it)}.groupBy{it.provider.name+":"+it.clipId}}
                val apiKey=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                val pexelsKey=withContext(Dispatchers.IO){credentials.read(Provider.PEXELS.name)}
                for((i,ref) in pending.withIndex()) {
                    ensureActive()
                    timingMessage="Checking duration ${i+1}/${pending.size}"
                    val length=try {
                        val local=withContext(Dispatchers.IO){
                            records[ref.key].orEmpty().filter{
                                com.techwadh.stockfinderpro.core.media.PreviewPolicy.compatibleMime(it.mime)}
                                .mapNotNull{runCatching{RenderInputs.probe(store.video(it)).durationMs}.getOrNull()}.maxOrNull()
                        }
                        local ?: withTimeoutOrNull(25000L){
                            val footage=when(ref.key.substringBefore(':')){
                                Provider.WIKIMEDIA.name->providers.wikimediaById(ref.key.substringAfter(':'))
                                Provider.PIXABAY.name->apiKey?.let{providers.pixabayById(ref.key.substringAfter(':'),it)}
                                Provider.PEXELS.name->pexelsKey?.let{providers.pexelsById(ref.key.substringAfter(':'),it)}
                                else->null
                            }
                            footage?.takeIf{it.key==ref.key}?.let{StudioTimeline.durationMs(it.duration)}
                        }
                    }catch(e:CancellationException){throw e}catch(_:Exception){null}
                    if(length!=null){
                        val current=workspace.project
                        save(current.copy(scenes=current.scenes.map{scene->
                            val c=scene.clip
                            if(c!=null&&c.key==ref.key&&c.durationMs==null)scene.copy(clip=c.copy(durationMs=length)) else scene
                        }))
                        recovered++
                    }
                }
                timingMessage="Recovered $recovered/${pending.size} source durations. Download a compatible copy for any unresolved scene."
            }catch(e:CancellationException){timingMessage="Duration check cancelled; recovered values saved.";throw e}
            catch(_:Exception){timingMessage="Duration check interrupted. Retry."}
            finally{busy=false;task=null}
        }
    }
    fun matchAll(retryMissing:Boolean=false) {
        if(busy || project.scenes.isEmpty())return
        val scenes=project.scenes.toList()
        val filters=Filters(source=project.source,orientation=project.orientation,quality=project.quality)
        val indices=scenes.indices.filter{!retryMissing || (!StudioImagePolicy.selected(scenes[it]) && (batch[it].isNullOrEmpty() || batchFailures.containsKey(it)))}
        if(indices.isEmpty()){message="No unmatched or failed scene needs retry.";return}
        if(!retryMissing){batch.clear();batchFailures.clear()}
        active=-1;searchState=null;busy=true;message="";batchProgress=""
        batchDone=0;batchTotal=indices.size
        task=scope.launch {
            try {
                val apiKey=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                val pexelsKey=withContext(Dispatchers.IO){credentials.read(Provider.PEXELS.name)}
                for(index in indices) {
                    ensureActive()
                    val scene=scenes[index]
                    batchProgress="Searching scene ${index+1} · ${batchDone}/${batchTotal} processed"
                    val q=SearchPolicy.clean(scene.keyword)
                    batchFailures.remove(index)
                    if(q.isBlank()){batch[index]=emptyList();batchFailures[index]="Missing keyword";batchDone++;continue}
                    val initial=SceneSearch.start(q,VisualMatcher.queries(scene.text,q),filters.source,apiKey!=null,pexelsKey!=null)
                    val result=engine.next(initial,apiKey,filters,pexelsKey){}
                    batch[index]=withContext(Dispatchers.Default){ContextualFootageMatcher.rank(result.items,scene).filter{it.eligible}.take(24)}
                    if(result.notices.isNotEmpty())batchFailures[index]=result.notices.joinToString(" · ")
                    batchDone++
                }
                batchProgress="Processed $batchDone/$batchTotal · ${batch.values.count{it.isNotEmpty()}} scenes with review candidates · ${batchFailures.size} with provider notices"
            }catch(e:CancellationException){batchProgress="Cancelled · ${batch.size} scenes retained";throw e}
            catch(_:Exception){message="Batch search interrupted. Completed scene candidates retained."}
            finally{busy=false;task=null}
        }
    }
    WorkspaceCard(compact=true) {
        Text("Script-to-footage",style=MaterialTheme.typography.titleLarge)
        Text("Hindi, Hinglish or English · contextual metadata matching · no AI API",style=MaterialTheme.typography.bodySmall)
        if(project.source in listOf(Source.ALL,Source.PEXELS)) TextButton(onClick={runCatching{context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://www.pexels.com")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))}}){Text("Videos provided by Pexels")}
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            TextButton(enabled=!busy,onClick={workspace.fresh();resetSearch()}){Text("New")}
            TextButton(enabled=!busy,onClick={managerOpen=true}){Text("Projects ("+workspace.saved.size+")")}
            TextButton(enabled=!busy&&workspace.activeId!=null,onClick={workspace.duplicate();resetSearch()}){Text("Duplicate")}
        }
        if(workspace.message.isNotBlank())Text(workspace.message,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(project.title,{save(project.copy(title=it.take(100)))},Modifier.fillMaxWidth(),label={Text("Project title")},singleLine=true,enabled=!busy)
        OutlinedTextField(project.script,{save(project.copy(script=it.take(ScenePlanner.MAX_SCRIPT)))},Modifier.fillMaxWidth(),label={Text("Your script")},minLines=3,maxLines=6,enabled=!busy)
        Text("${project.script.length}/${ScenePlanner.MAX_SCRIPT} · Autosaved locally",style=MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Button(enabled=!busy&&project.script.isNotBlank(),onClick={if(project.scenes.isNotEmpty())replaceScenes=true else generate()}){Text("Split scenes")}
            OutlinedButton(enabled=!busy&&project.scenes.isNotEmpty(),onClick={exportText=StudioCodec.report(project);export.launch("storyboard.txt")}){Text("Export plan")}
        }
    }
    OutlinedButton(enabled=!busy&&project.scenes.size<ScenePlanner.MAX_SCENES,onClick={save(project.copy(scenes=project.scenes+StudioScene("","",5)))},modifier=Modifier.fillMaxWidth()){Text("Add blank scene")}
    if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
    if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={task?.cancel()}){Text("Cancel search")}}
    if(project.scenes.isNotEmpty()) {
        WorkspaceCard(compact=true) {
            val selectedCount=project.scenes.count(StudioImagePolicy::selected)
            Text("$selectedCount/${project.scenes.size} selected · ~${project.scenes.sumOf{it.seconds}}s",style=MaterialTheme.typography.titleSmall)
            LinearProgressIndicator(progress={selectedCount.toFloat()/project.scenes.size},modifier=Modifier.fillMaxWidth())
            Text("Project filters · applies to all scene searches",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f)){StudioOption("Source",Source.entries.map{it.name to it.label},source,!busy){save(project.copy(source=Source.valueOf(it)));resetSearch()}}
                Box(Modifier.weight(1f)){StudioOption("Orientation",Orientation.entries.map{it.name to it.label},orientation,!busy){save(project.copy(orientation=Orientation.valueOf(it)));resetSearch()}}
                Box(Modifier.weight(1f)){StudioOption("Quality",Quality.entries.map{it.name to it.label},quality,!busy){save(project.copy(quality=Quality.valueOf(it)));resetSearch()}}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Button(enabled=!busy,onClick={matchAll()}){Text("Find all scenes")}
                OutlinedButton(onClick={storyboard=!storyboard}){Text(if(storyboard)"Edit scenes" else "Storyboard")}
            }
            if(batchProgress.isNotBlank()) {
                Text(batchProgress,style=MaterialTheme.typography.bodySmall)
                if(batchTotal>0)LinearProgressIndicator(progress={batchDone.toFloat()/batchTotal},modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    TextButton(enabled=!busy,onClick={
                        val next=project.scenes.indices.firstOrNull{!StudioImagePolicy.selected(project.scenes[it]) && !batch[it].isNullOrEmpty()}
                        if(next!=null){storyboard=false;expanded=next;active=-1;searchState=null}
                        else message="No unselected scene with review candidates."
                    }){Text("Review next")}
                    TextButton(enabled=!busy,onClick={matchAll(true)}){Text("Retry missing")}
                }
            }
            if(storyboard)Text("Review selected clips, download individually or export the plan. Selected is not the same as visually verified.",style=MaterialTheme.typography.bodySmall)
            Button(enabled=!busy,onClick={timelineOpen=true;refreshTiming()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Timeline & export")}
            Text("Metadata suggestions · unused matching clips first. Preview before selecting.",style=MaterialTheme.typography.labelSmall)
        }
    }
    var offset=0
    project.scenes.forEachIndexed{index,scene->
        val begin=offset;offset+=scene.seconds
        key(index) {
            WorkspaceCard(compact=true) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Scene ${index+1} · ${begin}s–${begin+scene.seconds}s",style=MaterialTheme.typography.titleSmall)
                        Text(scene.text,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick={if(storyboard){storyboard=false;expanded=index}else expanded=if(expanded==index)-1 else index}){Text(if(!storyboard&&expanded==index)"Collapse" else "Edit")}
                }
                if(storyboard || expanded!=index) {
                    Text(scene.keyword+" · "+if(scene.image!=null)"Image selected" else if(scene.clip!=null)"Video selected" else "Not matched",style=MaterialTheme.typography.labelSmall)
                    batch[index]?.let{Text(if(it.isEmpty())"No eligible candidates · refine or load more" else "${it.size} review candidates",style=MaterialTheme.typography.labelSmall)}
                    batchFailures[index]?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)}
                    scene.image?.let{image->
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            StudioStillThumbnail(image,loader,Modifier.width(90.dp).aspectRatio(16f/9f))
                            Text(image.title+" · "+scene.seconds+"s",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    if(storyboard)scene.clip?.let{clip->
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            val provider=Provider.entries.firstOrNull{it.label==clip.provider}
                            val thumb=provider?.let{SearchPolicy.thumbnailUrl(clip.thumbnail.orEmpty(),it)}
                            if(thumb!=null)AsyncImage(model=remember(context,thumb){ImageRequest.Builder(context).data(thumb).crossfade(false).build()},imageLoader=loader,contentDescription="Selected clip",modifier=Modifier.width(90.dp).aspectRatio(16f/9f),contentScale=ContentScale.Crop)
                            Column(Modifier.weight(1f)){Text(clip.title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall);Text(clip.license,style=MaterialTheme.typography.labelSmall)}
                        }
                        Text("Source IN "+StudioTimeline.seconds(scene.sourceStartMs)+"s · OUT "+StudioTimeline.seconds(scene.sourceStartMs+scene.seconds*1000L)+"s",style=MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                            TextButton(enabled=!busy,onClick={resolveSelected(index,false)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text("Preview",maxLines=1,style=MaterialTheme.typography.labelSmall)}
                            TextButton(enabled=!busy,onClick={resolveSelected(index,false,true)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text("Trim",maxLines=1,style=MaterialTheme.typography.labelSmall)}
                            TextButton(enabled=!busy,onClick={resolveSelected(index,true)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text("Download",maxLines=1,style=MaterialTheme.typography.labelSmall)}
                            TextButton(enabled=!busy,onClick={update(index){it.copy(clip=null)}},modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text("Remove",maxLines=1,style=MaterialTheme.typography.labelSmall)}
                        }
                    }
                } else {
                OutlinedTextField(scene.text,{v->update(index){it.copy(text=v.take(ScenePlanner.MAX_SCRIPT))}},Modifier.fillMaxWidth(),label={Text("Narration")},minLines=1,maxLines=3,enabled=!busy)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(scene.keyword,{v->update(index){it.copy(keyword=v.take(100))};if(active==index){active=-1;searchState=null}},Modifier.weight(1f),label={Text("Footage keyword")},singleLine=true,enabled=!busy)
                    OutlinedTextField(scene.seconds.toString(),{v->v.toIntOrNull()?.let{n->update(index){it.copy(seconds=n.coerceIn(1,300))}}},Modifier.width(84.dp),label={Text("Sec")},singleLine=true,enabled=!busy)
                }
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    TextButton(enabled=!busy,onClick={
                        update(index){it.copy(keyword=ScenePlanner.keyword(it.text))}
                        if(active==index){searchState=null;active=-1}
                    }){Text("Suggest keyword")}
                    TextButton(enabled=!busy,onClick={
                        val options=VisualMatcher.intent(scene.text).alternatives
                        val next=options.firstOrNull{!it.equals(scene.keyword,true)} ?: options.firstOrNull()
                        if(next!=null){update(index){it.copy(keyword=next)};if(active==index){searchState=null;active=-1}}
                    }){Text("Alternative")}
                }
                scene.clip?.let { selected ->
                    Text("Selected: "+selected.title,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(selected.provider+" · "+selected.license,style=MaterialTheme.typography.labelSmall)
                    Row{TextButton(enabled=!busy,onClick={resolveSelected(index,false,true)}){Text("Trim range")};TextButton(enabled=!busy,onClick={update(index){it.copy(clip=null)}}){Text("Remove selection")}}
                }
                scene.image?.let{image->
                    StudioStillThumbnail(image,loader,Modifier.fillMaxWidth().height(112.dp))
                    Text("Image: "+image.title+" · "+scene.seconds+"s (1–30s)",style=MaterialTheme.typography.bodySmall)
                    TextButton(enabled=!busy,onClick={update(index){it.copy(image=null)}}){Text("Remove image selection")}
                }
                StudioVaultPicker(enabled=!busy&&(workspace.activeId!=null||workspace.saved.size<50)){ref->
                    update(index){it.copy(clip=null,image=ref,sourceStartMs=0,seconds=it.seconds.coerceIn(1,StudioImagePolicy.MAX_SECONDS))}
                }
                Button(enabled=!busy&&scene.keyword.isNotBlank(),onClick={search(index)}){Text("Find footage")}
                if(active!=index)batch[index]?.let{candidates->
                    Text("${candidates.size} suggested clips · review before selecting",style=MaterialTheme.typography.labelSmall)
                    val ordered=remember(candidates,project.scenes,index){ContextualFootageMatcher.reviewOrder(candidates,project,index)}
                    ordered.take(8).chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        pair.forEach{candidate->val clip=candidate.footage;Box(Modifier.weight(1f)){
                            StudioCandidate(candidate,loader,context,scene.clip?.key==clip.key,ContextualFootageMatcher.reusedIn(project,index,clip),
                                preview={openPreview(PreviewRequest(clip,onDownload={variant->preferred=variant.url;download=clip}))},
                                select={selectFootage(index,clip)})
                        }}
                        if(pair.size==1)Spacer(Modifier.weight(1f))
                    }}
                }
                if(active==index) searchState?.let{state->
                    val rankingScene=scene.copy(keyword=state.query)
                    val rankedBase=remember(state.items,rankingScene.text,rankingScene.keyword,rankingScene.seconds){mutableStateOf<List<MatchCandidate>?>(null)}
                    LaunchedEffect(state.items,rankingScene.text,rankingScene.keyword,rankingScene.seconds){
                        rankedBase.value=withContext(Dispatchers.Default){ContextualFootageMatcher.rank(state.items,rankingScene)}
                    }
                    val base=rankedBase.value.orEmpty()
                    val ranked=remember(base,project.scenes,index){ContextualFootageMatcher.reviewOrder(base,project,index)}
                    if(rankedBase.value==null)LinearProgressIndicator(Modifier.fillMaxWidth())
                    val strong=ranked.count{it.strong}
                    val weak=ranked.count{!it.eligible}
                    val shown=ranked.filter{showWeak||it.eligible}
                    Text("Search: "+state.queries.joinToString(" · "),style=MaterialTheme.typography.labelSmall)
                    Text("${ranked.size} candidates · $strong strong · $weak unverified",style=MaterialTheme.typography.labelSmall)
                    state.notices.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
                    if(weak>0)TextButton(onClick={showWeak=!showWeak}){Text(if(showWeak)"Hide unverified matches" else "Show $weak unverified matches")}
                    if(shown.isEmpty()&&!busy&&rankedBase.value!=null)Text("No candidates with required scene evidence. Try an alternative or load more.",style=MaterialTheme.typography.bodySmall)
                    shown.take(visible).chunked(2).forEach{pair->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            pair.forEach{candidate->
                                val clip=candidate.footage
                                Box(Modifier.weight(1f)){
                                    StudioCandidate(candidate,loader,context,scene.clip?.key==clip.key,ContextualFootageMatcher.reusedIn(project,index,clip),
                                        preview={openPreview(PreviewRequest(clip,onDownload={variant->preferred=variant.url;download=clip}))},
                                        select={selectFootage(index,clip)})
                                }
                            }
                            if(pair.size==1)Spacer(Modifier.weight(1f))
                        }
                    }
                    if(shown.size>visible)OutlinedButton(onClick={visible=(visible+8).coerceAtMost(SceneSearch.MAX_ITEMS)},modifier=Modifier.fillMaxWidth()){Text("Show more loaded clips")}
                    if(state.canLoad)OutlinedButton(enabled=!busy,onClick={search(index,true)},modifier=Modifier.fillMaxWidth()){Text("Load more from providers")}
                    else if(!busy)Text(if(state.items.size>=SceneSearch.MAX_ITEMS)"Scene candidate limit reached. Refine your search." else "No more provider pages.",style=MaterialTheme.typography.labelSmall)
                }
                }
            }
        }
    }
    val overlay: @Composable () -> Unit = {
    if(timelineOpen && project.scenes.isNotEmpty())StudioTimelineDialog(project,loader,onClose={if(!busy)timelineOpen=false},
        busy=busy,notice=timingMessage,onRefresh={refreshTiming()},onCancel={task?.cancel()},
        onReorder={index,target->save(StudioTimeline.reorder(workspace.project,index,target));resetSearch();storyboard=true},
        onOpenClip={index,trim->timelineOpen=false;resolveSelected(index,false,trim)},
        onTiming={index,start,seconds->update(index){it.copy(sourceStartMs=start,seconds=seconds)}},
        onJson={if(workspace.project.scenes.isNotEmpty()){jsonText=StudioTimeline.json(workspace.project);jsonExport.launch("storyboard-timeline.json")}},
        onSrt={if(workspace.project.scenes.any{it.text.isNotBlank()}){subtitleText=StudioTimeline.srt(workspace.project);subtitleExport.launch("storyboard.srt")}},
        onRender={timelineOpen=false;renderOpen=true})
    if(renderOpen)StudioRenderDialog(project,onClose={renderOpen=false;timelineOpen=true},onSaveCreative={settings->
        val current=workspace.project
        if(current.creative!=settings)save(current.copy(creative=settings))
        workspace.activeId!=null
    },projectId=workspace.activeId,audioStore=workspace.audioStore)
    }
    val latestOverlay by rememberUpdatedState(overlay)
    val overlayActive=timelineOpen||renderOpen
    DisposableEffect(overlayHost,overlayActive){
        if(overlayActive)overlayHost.content={latestOverlay()}
        onDispose{if(overlayActive)overlayHost.content=null}
    }
    if(managerOpen) AlertDialog(onDismissRequest={managerOpen=false},title={Text("Saved projects")},text={
        Column(Modifier.heightIn(max=340.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
            if(workspace.saved.isEmpty())Text("No saved projects yet.")
            workspace.saved.forEach { entry ->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={workspace.open(entry.id);resetSearch();managerOpen=false},modifier=Modifier.weight(1f)){
                        Text(entry.project.title.ifBlank{"Untitled"}+" · "+entry.project.scenes.size+" scenes",maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                    TextButton(onClick={deleteProject=entry;managerOpen=false}){Text("Delete",color=MaterialTheme.colorScheme.error)}
                }
            }
        }
    },confirmButton={TextButton(onClick={managerOpen=false}){Text("Close")}})
    deleteProject?.let{entry->
        AlertDialog(onDismissRequest={deleteProject=null},title={Text("Delete project?")},text={Text("Delete "+entry.project.title.ifBlank{"Untitled"}+"? Downloaded media remains in Library. Project audio is removed only if no other project uses it.")},
            confirmButton={TextButton(onClick={workspace.delete(entry.id);resetSearch();deleteProject=null}){Text("Delete",color=MaterialTheme.colorScheme.error)}},
            dismissButton={TextButton(onClick={deleteProject=null}){Text("Cancel")}})
    }
    reuseRequest?.let{(index,clip)->
        val used=ContextualFootageMatcher.reusedIn(project,index,clip)
        AlertDialog(onDismissRequest={reuseRequest=null},title={Text("Reuse footage?")},
            text={Text("This clip is already selected in scene "+used.joinToString(", ")+". Reuse intentionally or choose another match.")},
            confirmButton={TextButton(enabled=!busy,onClick={reuseRequest=null;selectFootage(index,clip,true)}){Text("Reuse clip")}},
            dismissButton={TextButton(onClick={reuseRequest=null}){Text("Choose another")}})
    }
    if(replaceScenes) AlertDialog(onDismissRequest={replaceScenes=false},title={Text("Replace scenes?")},text={Text("This replaces existing scene edits and selected footage references. Downloaded files are not affected.")},confirmButton={TextButton(onClick={replaceScenes=false;generate()}){Text("Replace")}},dismissButton={TextButton(onClick={replaceScenes=false}){Text("Cancel")}})
    download?.let{clip->DownloadChoice(clip,onClose={download=null;preferred=null},onQueued={download=null;preferred=null;openTransfers()},preferredUrl=preferred)}
}

@Composable
private fun StudioOption(label:String,items:List<Pair<String,String>>,selected:String,enabled:Boolean,onChange:(String)->Unit) {
    var open by remember{mutableStateOf(false)}
    Column {
        Text(label,style=MaterialTheme.typography.labelSmall)
        Box {
            OutlinedButton(enabled=enabled,onClick={open=true},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=3.dp,vertical=4.dp)){
                Text(items.firstOrNull{it.first==selected}?.second.orEmpty(),style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded=open,onDismissRequest={open=false}){
                items.forEach{(value,name)->DropdownMenuItem(text={Text(name)},onClick={open=false;onChange(value)})}
            }
        }
    }
}
