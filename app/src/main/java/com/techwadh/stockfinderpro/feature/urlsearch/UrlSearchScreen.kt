package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumPresentationTokens
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumSurface
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import java.util.Locale

@Composable
internal fun UrlSearchScreen(modifier:Modifier=Modifier,initialLink:String?=null,onLinkConsumed:()->Unit={}){
    val context=LocalContext.current.applicationContext
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val folder=remember{File(context.cacheDir,"local_edit_"+UUID.randomUUID())}
    var raw by remember{mutableStateOf(initialLink.orEmpty())}
    var browserPage by remember{mutableStateOf<okhttp3.HttpUrl?>(null)}
    LaunchedEffect(initialLink){
        if(!initialLink.isNullOrBlank()){
            val resolved=RuntimeMediaSniffer.resolveOmniboxUrl(initialLink,WebSearchEngine.BRAVE)
            okhttp3.HttpUrl.Companion.run{
                val u=resolved.toHttpUrlOrNull()
                if(u!=null)browserPage=u
            }
            onLinkConsumed()
        }
    }
    var authorized by remember{mutableStateOf(false)}
    var converterOpen by remember{mutableStateOf(false)}
    var runtimeDeclaration by remember{mutableStateOf<BrowserMediaDeclaration?>(null)}
    var videos by remember{mutableStateOf(emptyList<UrlVideo>())}
    var selected by remember{mutableStateOf<UrlVideo?>(null)}
    var hls by remember{mutableStateOf<HlsVodPlan?>(null)}
    var dashPlan by remember{mutableStateOf<DashVodPlan?>(null)}
    var hlsCopy by remember{mutableStateOf<PreparedHlsVideo?>(null)}
    var hlsProgress by remember{mutableStateOf<Int?>(null)}
    var hlsBytes by remember{mutableLongStateOf(0L)}
    var hlsExporting by remember{mutableStateOf(false)}
    var copy by remember{mutableStateOf<PreparedUrlVideo?>(null)}
    var job by remember{mutableStateOf<Job?>(null)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var playerOpen by remember{mutableStateOf(false)}
    var expanded by remember{mutableStateOf(false)}
    var edit by remember{mutableStateOf(false)}
    var rangeOpen by remember{mutableStateOf(false)}
    var rangeStart by remember{mutableStateOf<Long?>(null)}
    var rangeEnd by remember{mutableStateOf<Long?>(null)}
    var rangeDuration by remember{mutableLongStateOf(0L)}
    var rangeProgress by remember{mutableStateOf<Int?>(null)}
    var rangeBytes by remember{mutableLongStateOf(0L)}
    var currentFolder by remember{mutableStateOf<File?>(null)}
    fun mib(n:Long)=String.format(Locale.US,"%.1f MiB",n/1048576.0)
    DisposableEffect(folder){onDispose{
        val active=job
        if(active!=null&&!active.isCompleted){active.cancel();active.invokeOnCompletion{folder.deleteRecursively()}}
        else folder.deleteRecursively()
    }}
    fun run(label:String,block:suspend ()->Unit){
        if(busy)return
        busy=true;message=label
        job=scope.launch{
            try{block()}
            catch(e:TimeoutCancellationException){message="Operation timed out. Try another permitted source."}
            catch(e:CancellationException){message="Cancelled";throw e}
            catch(e:UrlSearchFailure){message=e.issue.message}
            catch(_:Exception){message="Source unavailable, unsupported format, or storage/network check failed."}
            finally{busy=false;job=null}
        }
    }
    suspend fun clearCopy(){
        val previous=currentFolder
        copy=null;hlsCopy=null;currentFolder=null
        if(previous!=null)withContext(Dispatchers.IO){previous.deleteRecursively()}
    }
    fun resetRange(){rangeOpen=false;rangeStart=null;rangeEnd=null;rangeDuration=0L;rangeProgress=null;rangeBytes=0L}
    fun find(){
        if(!authorized||UrlVideoPolicy.url(raw.trim())==null||busy)return
        focus.clearFocus();playerOpen=false;expanded=false;resetRange()
        videos=emptyList();selected=null;hls=null;dashPlan=null
        run("Checking source…"){
            clearCopy()
            val address=requireNotNull(UrlVideoPolicy.url(raw.trim()))
            if(DashVodPolicy.isManifest(address)){
                dashPlan=withTimeout(30_000L){UrlVideoNetwork.resolveDash(raw.trim())}
                message="Validated DASH VOD manifest"
                return@run
            }
            if(HlsVodPolicy.isPlaylist(address)){
                hls=withTimeout(30_000L){UrlVideoNetwork.resolveHls(raw.trim())}
                message="Validated HLS VOD playlist · ready for native playback"
                return@run
            }
            val runtime=runtimeDeclaration?.takeIf{it.page==address}
            val found=withTimeout(165_000L){UrlVideoNetwork.resolve(raw.trim(),runtime?.manifestPath)}
            videos=found.videos;selected=videos.firstOrNull()
            message=if(videos.isEmpty())(found.issue?:UrlIssue.NO_VIDEO).message
            else (if(found.publisher)"Publisher-declared media · " else "")+videos.size.toString()+" supported video link(s) · choose a video to play"+
                (if(found.rejected>0)" · "+found.rejected+" unavailable: "+(found.issue?:UrlIssue.NETWORK).message else "")
        }
    }
    fun choose(video:UrlVideo){
        if(busy||selected==video)return
        playerOpen=false;expanded=false;resetRange();selected=video
        run("Selected video"){clearCopy();message="Ready for playback"}
    }
    fun prepare(){
        val video=selected?:return
        if(!authorized||busy||copy!=null)return
        playerOpen=false;expanded=false
        run("Downloading authorized editing copy…"){
            clearCopy()
            val target=withContext(Dispatchers.IO){
                check(folder.isDirectory||folder.mkdirs())
                File(folder,UUID.randomUUID().toString()).also{check(it.mkdir())}
            }
            currentFolder=target
            try{
                copy=UrlVideoNetwork.download(video,target)
                message="Copy verified locally. Save original or open creative editor."
            }finally{
                if(copy==null)withContext(NonCancellable+Dispatchers.IO){target.deleteRecursively()}
            }
        }
    }
    fun prepareHls(range:HlsClipRange?=null){
        val plan=hls?:return
        if(!authorized||busy||hlsCopy!=null)return
        if(range==null&&!HlsExportPolicy.eligible(plan.durationMs))return
        if(range!=null&&(!HlsRangePolicy.valid(range.startMs,range.endMs,plan.durationMs,plan.segments.size)||!HlsRangePolicy.timelineMatches(plan.durationMs,rangeDuration)))return
        playerOpen=false;hlsProgress=null;hlsBytes=0L
        run(if(range==null)"Exporting full HLS VOD to MP4…" else "Exporting selected HLS interval…"){
            hlsExporting=true
            try{
                clearCopy()
                val target=withContext(Dispatchers.IO){
                    check(folder.isDirectory||folder.mkdirs())
                    File(folder,UUID.randomUUID().toString()).also{check(it.mkdir())}
                }
                currentFolder=target
                try{
                    hlsCopy=HlsExportEngine.prepare(context,plan,target,range){p,n->hlsProgress=p;hlsBytes=n}
                    resetRange()
                    message=if(range==null)"Converted MP4 verified. Save or edit." else "Selected HLS clip verified. Save or edit."
                }finally{
                    if(hlsCopy==null)withContext(NonCancellable+Dispatchers.IO){target.deleteRecursively()}
                }
            }finally{hlsExporting=false}
        }
    }
    fun prepareRange(){
        val video=selected?:return
        val start=rangeStart?:return
        val end=rangeEnd?:return
        if(!authorized||busy||!video.rangeCapable||copy!=null||!UrlRemoteRangePolicy.valid(start,end,rangeDuration))return
        playerOpen=false;expanded=false;rangeProgress=null;rangeBytes=0L
        run("Preparing selected range…"){
            clearCopy()
            val target=withContext(Dispatchers.IO){
                check(folder.isDirectory||folder.mkdirs())
                File(folder,UUID.randomUUID().toString()).also{check(it.mkdir())}
            }
            currentFolder=target
            try{
                copy=UrlRemoteRangeEngine.prepare(context,video,start,end,rangeDuration,target){p,n->rangeProgress=p;rangeBytes=n}
                rangeOpen=false
                message="Selected MP4 clip ready · "+mib(requireNotNull(copy).range!!.readBytes)+" read during export."
            }finally{
                if(copy==null)withContext(NonCancellable+Dispatchers.IO){target.deleteRecursively()}
            }
        }
    }
    fun saveOriginal(uri:Uri?){
        val media=copy?:return
        if(uri==null||busy||!authorized)return
        run(if(media.range==null)"Saving original…" else "Saving selected clip…"){
            withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(media.verified{operation.ensureActive()})
                val output=context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")
                output.use{out->media.file.inputStream().use{input->
                    val b=ByteArray(64*1024);var nTotal=0L
                    while(true){ensureActive();val n=input.read(b);if(n<0)break;out.write(b,0,n);nTotal+=n}
                    check(nTotal==media.localBytes)
                }}
            }
            message=if(media.range==null)"Original saved. Keep any required source credit." else "Selected clip saved. Keep any required source credit."
        }
    }
    val hlsSave=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        val prepared=hlsCopy
        if(uri!=null&&prepared!=null&&authorized&&!busy&&prepared.plan==hls)run("Saving converted MP4…"){
            withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(prepared.verified{operation.ensureActive()})
                val out=context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")
                out.use{target->prepared.file.inputStream().use{input->
                    val buffer=ByteArray(64*1024);var count=0L
                    while(true){ensureActive();val n=input.read(buffer);if(n<0)break;target.write(buffer,0,n);count+=n}
                    check(count==prepared.localBytes)
                }}
            }
            message="Converted MP4 saved."
        }
    }
    val mp4Save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){saveOriginal(it)}
    val webmSave=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/webm")){saveOriginal(it)}
    val creditsSave=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val media:PreparedLocalMedia?=if(hls!=null)hlsCopy else copy
        if(uri!=null&&media!=null&&authorized&&!busy)run("Saving source credits…"){
            withContext(Dispatchers.IO){
                (context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")).use{it.write(media.credits().toByteArray(Charsets.UTF_8))}
            }
            message="Source credits saved."
        }
    }
    if(converterOpen){
        LocalConversionPanel(onClose={converterOpen=false})
        return
    }
    val dash=dashPlan
    if(dash!=null&&authorized){
        DashWorkspace(dash,onClose={dashPlan=null})
        return
    }
    val browser=browserPage
    if(browser!=null){
        SourceBrowserPanel(browser,onClose={browserPage=null},onHandoff={item->
            browserPage=null;raw=item.page.toString();runtimeDeclaration=item;authorized=false
            videos=emptyList();selected=null;hls=null;dashPlan=null;playerOpen=false;expanded=false;resetRange()
            message="Publisher declaration found. Confirm authorization and tap Find video."
        })
        return
    }
    val editingMedia:PreparedLocalMedia?=if(hls!=null)hlsCopy else copy
    if(edit&&editingMedia!=null&&authorized){
        UrlCreativeEditor(editingMedia,onClose={edit=false})
        return
    }
    val active=selected
    val rangePlan=hls
    if(rangeOpen&&rangePlan!=null&&authorized){
        StudioPanel("HLS remote trim","Close",{resetRange()},!busy){
            Text("Seek and mark one contiguous 1–300 second interval. Full stream fallback is disabled.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(!busy)HlsVodPlayer(rangePlan,Modifier.weight(1f).fillMaxWidth(),onMarkIn={a,d->rangeStart=a.coerceAtMost(rangePlan.durationMs);rangeDuration=d},onMarkOut={b,d->rangeEnd=b.coerceAtMost(rangePlan.durationMs);rangeDuration=d})
            else Spacer(Modifier.weight(1f))
            val a=rangeStart;val b=rangeEnd
            fun stamp(n:Long?)=n?.let{com.techwadh.stockfinderpro.feature.library.LocalEditPolicy.seconds(it)+"s"}?:"Not set"
            Text("IN "+stamp(a)+"  ·  OUT "+stamp(b),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
            if(a!=null&&b!=null&&b>a)Text("Selected: "+stamp(b-a),style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.primary)
            Text("128 MiB export read limit. Export stops if every distinct segment URL would be requested; some clips may fail.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurface)
            if(busy){
                val progress=hlsProgress
                if(progress==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant) else LinearProgressIndicator(progress={progress/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                Text("Export read: "+mib(hlsBytes),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Cancel export")}
            }else Button(enabled=HlsRangePolicy.valid(a,b,rangePlan.durationMs,rangePlan.segments.size)&&HlsRangePolicy.timelineMatches(rangePlan.durationMs,rangeDuration),
                onClick={prepareHls(HlsClipRange(requireNotNull(a),requireNotNull(b)))},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Prepare selected MP4")}
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface,maxLines=3,overflow=TextOverflow.Ellipsis)
        }
        return
    }
    if(rangeOpen&&active!=null&&authorized){
        StudioPanel("Remote trim","Close",{resetRange()},!busy){
            Text("Stream and mark a 1–300 second range. No full-file download fallback.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(!busy)UrlVideoPlayer(active,null,Modifier.weight(1f).fillMaxWidth(),onMarkIn={a,d->rangeStart=a;rangeDuration=d},onMarkOut={b,d->rangeEnd=b;rangeDuration=d})
            else Spacer(Modifier.weight(1f))
            val a=rangeStart;val b=rangeEnd
            fun stamp(n:Long?)=n?.let{com.techwadh.stockfinderpro.feature.library.LocalEditPolicy.seconds(it)+"s"}?:"Not set"
            Text("IN "+stamp(a)+"  ·  OUT "+stamp(b),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
            if(a!=null&&b!=null&&b>a)Text("Selected: "+stamp(b-a),style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.primary)
            Text("Export read limit: "+mib(UrlRemoteRangePolicy.budget(active.bytes))+" · source may require more data and fail.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurface)
            if(busy){
                val progress=rangeProgress
                if(progress==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant) else LinearProgressIndicator(progress={progress/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                Text("Export read: "+mib(rangeBytes),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Cancel export")}
            }else Button(enabled=UrlRemoteRangePolicy.valid(a,b,rangeDuration),onClick={prepareRange()},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Prepare selected MP4")}
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface,maxLines=3,overflow=TextOverflow.Ellipsis)
        }
        return
    }
    if(expanded&&active!=null&&playerOpen){
        StudioPanel("Video player","Close",{expanded=false}){
            UrlVideoPlayer(active,copy?.file,Modifier.weight(1f).fillMaxWidth(),localMime=copy?.localMime?:active.mime)
        }
        return
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=PremiumPresentationTokens.gutter,vertical=10.dp),
        verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.sectionGap)){
        PremiumSurface(modifier=Modifier.fillMaxWidth(),emphasized=true) {
            Text("LOCAL MEDIA TOOLS",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            Text("Format converter",style=MaterialTheme.typography.titleMedium)
            Text("WebM / MKV / TS → verified H.264 MP4",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(enabled=!busy,onClick={focus.clearFocus();playerOpen=false;expanded=false;resetRange();converterOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Convert local video")}
        }
        PremiumSurface(modifier=Modifier.fillMaxWidth()) {
            Text("URL WORKSPACE",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            Text("Find a video",style=MaterialTheme.typography.headlineSmall)
            Text("Paste or share an authorized public page or direct video link.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(raw,{v->
                raw=v.take(2048);authorized=false;runtimeDeclaration=null;videos=emptyList();selected=null;hls=null;dashPlan=null;playerOpen=false
            },enabled=!busy,modifier=Modifier.fillMaxWidth(),label={Text("Search web or enter video/page URL")},maxLines=3,
                 shape=MaterialTheme.shapes.large,
                 colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface,
                     unfocusedContainerColor=MaterialTheme.colorScheme.surface,
                     disabledContainerColor=MaterialTheme.colorScheme.surface,
                     unfocusedBorderColor=MaterialTheme.colorScheme.outlineVariant),
                keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Uri),
                trailingIcon={TextButton(enabled=!busy,onClick={
                    val cb=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val value=cb.primaryClip?.getItemAt(0)?.text?.toString()
                    if(value!=null){raw=value.take(2048);authorized=false;runtimeDeclaration=null;videos=emptyList();selected=null;hls=null;dashPlan=null;playerOpen=false}
                }){Text("Paste")}})
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                Checkbox(checked=authorized,onCheckedChange={authorized=it;if(!it){playerOpen=false;expanded=false}},enabled=!busy)
                Text("I own this video or have permission to access, download and edit it directly without a required embedded player.",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
            }
            Button(enabled=!busy&&authorized&&UrlVideoPolicy.url(raw.trim())!=null,onClick={find()},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Find video")}
            OutlinedButton(enabled=!busy,onClick={
                val resolved=RuntimeMediaSniffer.resolveOmniboxUrl(raw,WebSearchEngine.BRAVE)
                val page=with(okhttp3.HttpUrl.Companion){resolved.toHttpUrlOrNull()}?:return@OutlinedButton
                focus.clearFocus();playerOpen=false;expanded=false;resetRange()
                browserPage=page;message=""
            },modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Open Web Search / Browser")}
            Text("Play a public webpage in the source browser. Check publisher media after the page loads to use explicitly declared native tools.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(runtimeDeclaration!=null)Text("Runtime publisher declaration available",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            Text("Direct MP4 / WebM · HLS / DASH VOD · publisher handoff",style=MaterialTheme.typography.labelMedium)
            if(raw.isNotBlank()&&UrlVideoPolicy.url(raw.trim())==null)Text("Use public HTTPS without query tokens, credentials or restricted platform links.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            if(busy){
                val p=hlsProgress
                if(hlsExporting&&p!=null)LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant) else LinearProgressIndicator(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                if(hlsExporting)Text("HLS export read: "+mib(hlsBytes),style=MaterialTheme.typography.labelSmall)
                TextButton(onClick={job?.cancel()}){Text("Cancel")}
            }
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodyMedium)
        }
        val stream=hls
        if(stream!=null&&authorized)WorkspaceCard{
            Text("HLS · NATIVE STREAM",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            Text("Validated video-on-demand playlist",style=MaterialTheme.typography.titleMedium)
            Text(stream.url.host+" · "+(stream.durationMs/1000)+"s · "+stream.segments.size+" distinct segment URLs",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(playerOpen){
                HlsVodPlayer(stream,Modifier.fillMaxWidth().height(250.dp))
                OutlinedButton(onClick={playerOpen=false},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Close player")}
            }else Button(enabled=!busy,onClick={playerOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Play HLS stream")}
            Text("Single rendition · unencrypted TS · all listed segments retained.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            val prepared=hlsCopy?.takeIf{it.plan==stream}
            if(prepared==null){
                Button(enabled=!busy&&HlsRangePolicy.eligible(stream.durationMs,stream.segments.size),onClick={playerOpen=false;resetRange();rangeOpen=true;message=""},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Trim without full download")}
                OutlinedButton(enabled=!busy&&HlsExportPolicy.eligible(stream.durationMs),onClick={prepareHls()},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Prepare full MP4 download")}
                Text("Full VOD export up to 10 minutes · 512 MiB read / 256 MiB output limits. No partial clip fallback.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }else{
                Text((if(prepared.range==null)"Verified converted MP4 · " else "Verified selected clip · ")+mib(prepared.localBytes)+" · "+prepared.probe.width+" × "+prepared.probe.height,style=MaterialTheme.typography.titleSmall)
                Button(enabled=!busy,onClick={hlsSave.launch(if(prepared.range==null)"StockFinder_HLS.mp4" else "StockFinder_HLS_clip.mp4")},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Download · save MP4")}
                OutlinedButton(enabled=!busy,onClick={playerOpen=false;edit=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Preview · Trim · Crop · Compress")}
                OutlinedButton(enabled=!busy,onClick={creditsSave.launch("StockFinder_HLS_credits.txt")},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Save source credits")}
                TextButton(enabled=!busy,onClick={playerOpen=false;run("Discarding copy…"){clearCopy();message="Temporary MP4 removed."}}){Text("Discard MP4")}
            }
        }
        if(videos.size>1)PremiumSurface(modifier=Modifier.fillMaxWidth()){
            Text("Choose detected video",style=MaterialTheme.typography.titleMedium)
            videos.forEachIndexed{i,v->
                OutlinedButton(enabled=!busy&&authorized,onClick={choose(v)},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("Video "+(i+1)+(if(v==active)" · selected" else ""),style=MaterialTheme.typography.titleSmall)
                        Text(v.media.encodedPath.takeLast(100)+" · "+mib(v.bytes),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if(active!=null&&authorized){
            WorkspaceCard{
                Text(if(copy?.range!=null)"Selected clip preview" else "Native video player",style=MaterialTheme.typography.titleMedium)
                Text(active.media.host+" · "+active.extension.uppercase(Locale.ROOT)+" · "+mib(active.bytes),style=MaterialTheme.typography.labelMedium)
                if(active.publisher)Text("Publisher-declared direct playback / download / edit",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                if(playerOpen){
                    UrlVideoPlayer(active,copy?.file,Modifier.fillMaxWidth().height(240.dp),localMime=copy?.localMime?:active.mime)
                    Row(horizontalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap)){
                        OutlinedButton(enabled=!busy,onClick={expanded=true},modifier=Modifier.weight(1f).heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Expand player")}
                        TextButton(onClick={playerOpen=false},modifier=Modifier.weight(1f).heightIn(min=PremiumPresentationTokens.touchTarget)){Text("Close")}
                    }
                }else Button(enabled=!busy,onClick={playerOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Play video")}
                Text("No app-inserted ads or webpage banners. Any ads in the media itself remain.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PremiumSurface(modifier=Modifier.fillMaxWidth()){
                Text("Video tools",style=MaterialTheme.typography.titleMedium)
                val saved=copy?.takeIf{it.video==active}
                if(saved==null){
                    Button(enabled=!busy&&active.rangeCapable,onClick={playerOpen=false;resetRange();rangeOpen=true;message=""},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Trim without full download")}
                    Text(if(active.rangeCapable)"Seek support verified by range probe. Only the selected clip is exported; temporary buffering is required." else "Remote trim unavailable: server did not confirm byte-range support.",style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled=!busy,onClick={prepare()},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Prepare download & editing copy")}
                    Text("One explicit bounded local copy. No automatic download.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }else{
                    Text((if(saved.range==null)"Verified copy" else "Prepared range clip")+" · "+saved.probe.width+" × "+saved.probe.height+" · "+mib(saved.localBytes),style=MaterialTheme.typography.titleSmall)
                    Button(enabled=!busy,onClick={if(saved.localExtension=="webm")webmSave.launch("StockFinder_original.webm")else mp4Save.launch(if(saved.range==null)"StockFinder_original.mp4" else "StockFinder_selected_clip.mp4")},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text(if(saved.range==null)"Download · save original" else "Download · save selected clip")}
                    OutlinedButton(enabled=!busy,onClick={playerOpen=false;edit=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Trim · Crop · Compress · Convert")}
                    OutlinedButton(enabled=!busy,onClick={creditsSave.launch("StockFinder_source_credits.txt")},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Save source credits")}
                    TextButton(enabled=!busy,onClick={playerOpen=false;run("Discarding copy…"){clearCopy();message="Temporary copy removed."}}){Text("Discard editing copy")}
                }
            }
        }
        Text("Native Search does not save URL history. WebView may retain its own cookies and site storage; no session credentials are transferred to native tools. No DRM bypass, source ad removal or platform extraction.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
