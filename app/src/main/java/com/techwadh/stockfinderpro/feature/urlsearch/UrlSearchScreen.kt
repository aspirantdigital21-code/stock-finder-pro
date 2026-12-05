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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import java.util.Locale

@Composable
internal fun UrlSearchScreen(modifier:Modifier=Modifier){
    val context=LocalContext.current.applicationContext
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val folder=remember{File(context.cacheDir,"local_edit_"+UUID.randomUUID())}
    var raw by remember{mutableStateOf("")}
    var authorized by remember{mutableStateOf(false)}
    var videos by remember{mutableStateOf(emptyList<UrlVideo>())}
    var selected by remember{mutableStateOf<UrlVideo?>(null)}
    var copy by remember{mutableStateOf<PreparedUrlVideo?>(null)}
    var job by remember{mutableStateOf<Job?>(null)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var playerOpen by remember{mutableStateOf(false)}
    var expanded by remember{mutableStateOf(false)}
    var edit by remember{mutableStateOf(false)}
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
        copy=null;currentFolder=null
        if(previous!=null)withContext(Dispatchers.IO){previous.deleteRecursively()}
    }
    fun find(){
        if(!authorized||UrlVideoPolicy.url(raw.trim())==null||busy)return
        focus.clearFocus();playerOpen=false;expanded=false
        videos=emptyList();selected=null
        run("Checking source…"){
            clearCopy()
            val found=withTimeout(145_000L){UrlVideoNetwork.resolve(raw.trim())}
            videos=found.videos;selected=videos.firstOrNull()
            message=if(videos.isEmpty())(found.issue?:UrlIssue.NO_VIDEO).message
            else videos.size.toString()+" supported video link(s) · choose a video to play"+
                (if(found.rejected>0)" · "+found.rejected+" unavailable: "+(found.issue?:UrlIssue.NETWORK).message else "")
        }
    }
    fun choose(video:UrlVideo){
        if(busy||selected==video)return
        playerOpen=false;expanded=false;selected=video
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
    fun saveOriginal(uri:Uri?){
        val media=copy?:return
        if(uri==null||busy||!authorized)return
        run("Saving original…"){
            withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(media.verified{operation.ensureActive()})
                val output=context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")
                output.use{out->media.file.inputStream().use{input->
                    val b=ByteArray(64*1024);var nTotal=0L
                    while(true){ensureActive();val n=input.read(b);if(n<0)break;out.write(b,0,n);nTotal+=n}
                    check(nTotal==media.video.bytes)
                }}
            }
            message="Original saved. Keep any required source credit."
        }
    }
    val mp4Save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){saveOriginal(it)}
    val webmSave=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/webm")){saveOriginal(it)}
    val creditsSave=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val media=copy
        if(uri!=null&&media!=null&&!busy)run("Saving source credits…"){
            withContext(Dispatchers.IO){
                (context.contentResolver.openOutputStream(uri,"w")?:error("Destination unavailable")).use{it.write(media.credits().toByteArray(Charsets.UTF_8))}
            }
            message="Source credits saved."
        }
    }
    if(edit&&copy!=null){
        UrlCreativeEditor(requireNotNull(copy),onClose={edit=false})
        return
    }
    val active=selected
    if(expanded&&active!=null&&playerOpen){
        StudioPanel("Video player","Close",{expanded=false}){
            UrlVideoPlayer(active,copy?.file,Modifier.weight(1f).fillMaxWidth())
        }
        return
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=10.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        WorkspaceCard {
            Text("URL WORKSPACE",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
            Text("Find a video",style=MaterialTheme.typography.headlineSmall)
            Text("Paste an authorized public page or direct video link.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(raw,{v->
                raw=v.take(2048);authorized=false;videos=emptyList();selected=null;playerOpen=false
            },enabled=!busy,modifier=Modifier.fillMaxWidth(),label={Text("HTTPS video or page URL")},maxLines=3,
                keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Uri),
                trailingIcon={TextButton(enabled=!busy,onClick={
                    val cb=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val value=cb.primaryClip?.getItemAt(0)?.text?.toString()
                    if(value!=null){raw=value.take(2048);authorized=false;videos=emptyList();selected=null;playerOpen=false}
                }){Text("Paste")}})
            Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(checked=authorized,onCheckedChange={authorized=it;if(!it){playerOpen=false;expanded=false}},enabled=!busy)
                Text("I own this video or have permission to access, download and edit it directly without a required embedded player.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
            }
            Button(enabled=!busy&&authorized&&UrlVideoPolicy.url(raw.trim())!=null,onClick={find()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Find video")}
            Text("Direct MP4 / WebM · static HTML5 pages with title/CSS · up to 256 MiB",style=MaterialTheme.typography.labelSmall)
            if(raw.isNotBlank()&&UrlVideoPolicy.url(raw.trim())==null)Text("Use public HTTPS without query tokens, credentials or restricted platform links.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text("Cancel")}}
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
        }
        if(videos.size>1)WorkspaceCard(compact=true){
            Text("Choose detected video",style=MaterialTheme.typography.titleMedium)
            videos.forEachIndexed{i,v->
                OutlinedButton(enabled=!busy&&authorized,onClick={choose(v)},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth()){
                        Text("Video "+(i+1)+(if(v==active)" · selected" else ""))
                        Text(v.media.encodedPath.takeLast(100)+" · "+mib(v.bytes),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        if(active!=null&&authorized){
            WorkspaceCard{
                Text("Native video player",style=MaterialTheme.typography.titleMedium)
                Text(active.media.host+" · "+active.extension.uppercase(Locale.ROOT)+" · "+mib(active.bytes),style=MaterialTheme.typography.labelMedium)
                if(playerOpen){
                    UrlVideoPlayer(active,copy?.file,Modifier.fillMaxWidth().height(240.dp))
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        OutlinedButton(enabled=!busy,onClick={expanded=true},modifier=Modifier.weight(1f)){Text("Expand player")}
                        TextButton(onClick={playerOpen=false},modifier=Modifier.weight(1f)){Text("Close")}
                    }
                }else Button(enabled=!busy,onClick={playerOpen=true},modifier=Modifier.fillMaxWidth()){Text("Play video")}
                Text("No app-inserted ads or webpage banners. Any ads in the media itself remain.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            WorkspaceCard{
                Text("Video tools",style=MaterialTheme.typography.titleMedium)
                val saved=copy?.takeIf{it.video==active}
                if(saved==null){
                    Button(enabled=!busy,onClick={prepare()},modifier=Modifier.fillMaxWidth()){Text("Prepare download & editing copy")}
                    Text("One explicit bounded local copy. No automatic download.",style=MaterialTheme.typography.bodySmall)
                }else{
                    Text("Verified copy · "+saved.probe.width+" × "+saved.probe.height+" · "+mib(saved.video.bytes),style=MaterialTheme.typography.labelMedium)
                    Button(enabled=!busy,onClick={if(saved.video.extension=="webm")webmSave.launch("StockFinder_original.webm")else mp4Save.launch("StockFinder_original.mp4")},modifier=Modifier.fillMaxWidth()){Text("Download · save original")}
                    OutlinedButton(enabled=!busy,onClick={playerOpen=false;edit=true},modifier=Modifier.fillMaxWidth()){Text("Trim · Crop · Compress · Convert")}
                    OutlinedButton(enabled=!busy,onClick={creditsSave.launch("StockFinder_source_credits.txt")},modifier=Modifier.fillMaxWidth()){Text("Save source credits")}
                    TextButton(enabled=!busy,onClick={playerOpen=false;run("Discarding copy…"){clearCopy();message="Temporary copy removed."}}){Text("Discard editing copy")}
                }
            }
        }
        Text("Private session · URLs are not saved to search history. No DRM bypass, authentication, stream-ad removal or platform extraction.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
