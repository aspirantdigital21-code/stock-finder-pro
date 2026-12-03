package com.techwadh.stockfinderpro.feature.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.feature.studio.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

@Composable
internal fun ImageVideoEditor(loader:ImageLoader,onClose:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val folder=remember{File(context.cacheDir,"image_video_"+UUID.randomUUID()).apply{mkdirs()}}
    var images by remember{mutableStateOf(emptyList<ImportedStill>())}
    var ratio by remember{mutableStateOf("16:9")}
    var edge by remember{mutableIntStateOf(720)}
    var fps by remember{mutableIntStateOf(30)}
    var fill by remember{mutableStateOf(false)}
    var zoom by remember{mutableStateOf(ZoomMotion.IN)}
    var strength by remember{mutableIntStateOf(10)}
    var fade by remember{mutableStateOf(false)}
    var approved by remember{mutableStateOf(false)}
    var credit by remember{mutableStateOf("")}
    var job by remember{mutableStateOf<Job?>(null)}
    var busy by remember{mutableStateOf(false)}
    var rendering by remember{mutableStateOf(false)}
    var progress by remember{mutableStateOf<Int?>(null)}
    var message by remember{mutableStateOf("")}
    var result by remember{mutableStateOf<ImageVideoResult?>(null)}
    var playing by remember{mutableStateOf(false)}
    val editable=!busy&&result==null
    DisposableEffect(folder){onDispose{
        val task=job
        if(task!=null&&!task.isCompleted){task.cancel();task.invokeOnCompletion{folder.deleteRecursively()}}
        else folder.deleteRecursively()
    }}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&editable&&images.size<ImageVideoPolicy.MAX_IMAGES){
            busy=true;message="Importing image…"
            job=scope.launch{
                try{
                    val next=LocalImageImport.read(context,uri,folder)
                    images=images+next;approved=false;message="Image imported"
                }catch(e:CancellationException){throw e}
                catch(e:Exception){message=e.message?.take(160)?:"Image import failed"}
                finally{busy=false;job=null}
            }
        }
    }
    fun save(uri:Uri?,credits:Boolean){
        val r=result?:return
        if(uri==null||busy)return
        busy=true;message="Saving…"
        job=scope.launch{
            try{
                withContext(Dispatchers.IO){
                    context.contentResolver.openOutputStream(uri,"w")?.use{out->
                        if(credits){
                            val report=buildString{
                                appendLine("StockFinder Pro — local image video")
                                appendLine("User-supplied images; no provider clearance asserted.")
                                appendLine("Output: "+r.probe.width+"x"+r.probe.height+" · "+r.probe.durationMs+"ms")
                                images.forEachIndexed{i,s->appendLine((i+1).toString()+". "+s.name+" — "+s.seconds+"s")}
                                appendLine("Changes: resize/fit or crop, JPEG normalization, optional zoom/fade, video conversion.")
                                appendLine("User-supplied attribution:");appendLine(credit)
                            }
                            out.write(report.toByteArray(Charsets.UTF_8))
                        }else r.file.inputStream().use{input->
                            val buffer=ByteArray(64*1024)
                            while(true){ensureActive();val n=input.read(buffer);if(n<0)break;out.write(buffer,0,n)}
                        }
                    }?:error("Destination unavailable")
                }
                message=if(credits)"Credits saved" else "MP4 saved"
            }catch(e:CancellationException){throw e}
            catch(_:Exception){message="Save failed. Temporary result retained; retry."}
            finally{busy=false;job=null}
        }
    }
    val saveVideo=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){save(it,false)}
    val saveCredits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){save(it,true)}
    fun move(index:Int,delta:Int){
        val next=index+delta
        if(!editable||next !in images.indices)return
        images=images.toMutableList().apply{add(next,removeAt(index))}
    }
    fun render(){
        if(!editable||images.isEmpty()||!approved)return
        val request=ImageVideoRequest(images.toList(),ratio,edge,fps,fill,zoom,strength,fade)
        busy=true;rendering=true;progress=null;message=""
        job=scope.launch{
            try{
                result=ImageVideoEngine.render(context,request,File(folder,"image_story.mp4")){progress=it}
                message="Video ready. Preview and save MP4 before closing."
            }catch(e:TimeoutCancellationException){message="Render timed out"}
            catch(e:CancellationException){message="Render cancelled";throw e}
            catch(e:Exception){message=e.message?.take(180)?:"Image video failed"}
            finally{busy=false;rendering=false;job=null}
        }
    }
    StudioPanel("Image to video",if(result!=null)"Discard / back"else "Back",onClose,!busy){
        val (w,h)=RenderGeometry.size(edge,ratio)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=8.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text("PHOTO MOTION STUDIO",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                    Text(if(images.isEmpty())"Create a visual sequence" else images.size.toString()+" images · "+images.sumOf{it.seconds}+"s",
                        style=MaterialTheme.typography.titleLarge)
                    Text(w.toString()+" × "+h+" · "+fps+" fps · H.264 · Silent MP4",style=MaterialTheme.typography.labelMedium)
                    Text("Import your own or rights-reviewed JPEG, PNG or WebP images. Up to 8 images, 1–30 seconds each. Original files stay unchanged.",style=MaterialTheme.typography.bodySmall)
                    if(result==null)OutlinedButton(enabled=editable&&images.size<ImageVideoPolicy.MAX_IMAGES,onClick={picker.launch(arrayOf("image/jpeg","image/png","image/webp"))},modifier=Modifier.fillMaxWidth()){
                        Text(if(images.isEmpty())"Choose image" else "Add image")
                    }
                }
            }
            if(result==null){
                itemsIndexed(images,key={_,s->s.file.name}){index,still->
                    WorkspaceCard(compact=true){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                            AsyncImage(model=ImageRequest.Builder(context).data(still.file).size(320).build(),imageLoader=loader,
                                contentDescription=still.name,modifier=Modifier.width(84.dp).height(70.dp),contentScale=ContentScale.Fit)
                            Column(Modifier.weight(1f)){
                                Text((index+1).toString()+". "+still.name,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                Text(still.width.toString()+" × "+still.height+" · "+still.seconds+"s",style=MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("Duration",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                            TextButton(enabled=editable&&still.seconds>1,onClick={images=images.mapIndexed{i,s->if(i==index)s.copy(seconds=s.seconds-1)else s}}){Text("−")}
                            Text(still.seconds.toString()+"s")
                            TextButton(enabled=editable&&still.seconds<ImageVideoPolicy.MAX_SECONDS,onClick={images=images.mapIndexed{i,s->if(i==index)s.copy(seconds=s.seconds+1)else s}}){Text("+")}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            OutlinedButton(enabled=editable&&index>0,onClick={move(index,-1)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Up")}
                            OutlinedButton(enabled=editable&&index<images.lastIndex,onClick={move(index,1)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Down")}
                            TextButton(enabled=editable,onClick={images=images.filterNot{it.file==still.file};still.file.delete();approved=false},modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Remove")}
                        }
                    }
                }
                item{
                    WorkspaceCard{
                        Text("Canvas & motion",style=MaterialTheme.typography.titleMedium)
                        ImageChoice(listOf("16:9","9:16","1:1"),ratio,editable,{it}){ratio=it}
                        ImageChoice(listOf(480,720,1080),edge,editable,{"${it}p"}){edge=it}
                        ImageChoice(listOf(24,30),fps,editable,{"${it} fps"}){fps=it}
                        ImageChoice(listOf(false,true),fill,editable,{if(it)"Crop" else "Fit"}){fill=it}
                        ImageChoice(ZoomMotion.entries,zoom,editable,{it.label}){zoom=it}
                        if(zoom!=ZoomMotion.OFF){
                            Text("Zoom strength · "+strength+"%",style=MaterialTheme.typography.labelMedium)
                            Slider(value=strength.toFloat(),onValueChange={strength=it.toInt()},valueRange=0f..30f,enabled=editable)
                        }
                        Row(verticalAlignment=Alignment.CenterVertically){Text("Fade through black",Modifier.weight(1f));Switch(fade,{fade=it},enabled=editable)}
                    }
                }
                item{
                    WorkspaceCard{
                        Text("Rights & attribution",style=MaterialTheme.typography.titleMedium)
                        OutlinedTextField(credit,{credit=it.take(4000);approved=false},modifier=Modifier.fillMaxWidth(),enabled=editable,label={Text("Source / creator / license (optional)")},minLines=2)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Checkbox(approved,{approved=it},enabled=editable)
                            Text("I have reviewed rights and may use these images in my intended video.",style=MaterialTheme.typography.bodySmall)
                        }
                        Text("This is a local-file workflow, not an Openverse license verification. Save the separate credits report when needed.",style=MaterialTheme.typography.labelSmall)
                    }
                }
            }else{
                item{
                    val r=result!!
                    WorkspaceCard{
                        Text("Video ready",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
                        Text(r.probe.width.toString()+" × "+r.probe.height+" · "+r.probe.durationMs+" ms · "+String.format(java.util.Locale.US,"%.1f",r.fps?:0.0)+" fps")
                        if(playing)ImageVideoPlayer(r.file,Modifier.fillMaxWidth().height(220.dp))
                        OutlinedButton(enabled=!busy,onClick={playing=!playing},modifier=Modifier.fillMaxWidth()){Text(if(playing)"Close preview" else "Preview video")}
                        TextButton(enabled=!busy,onClick={playing=false;r.file.delete();result=null;message="Adjust settings and render again."}){Text("Adjust / discard result")}
                    }
                }
            }
        }
        if(rendering){if(progress==null)LinearProgressIndicator(Modifier.fillMaxWidth())else LinearProgressIndicator(progress={progress!!.coerceIn(0,100)/100f},modifier=Modifier.fillMaxWidth())}
        if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
        when{
            busy->OutlinedButton(enabled=rendering,onClick={job?.cancel()},modifier=Modifier.fillMaxWidth()){Text(if(rendering)"Cancel render"else "Working…")}
            result!=null->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick={playing=false;saveCredits.launch("image_story_credits.txt")},modifier=Modifier.weight(1f)){Text("Save credits")}
                Button(onClick={playing=false;saveVideo.launch("image_story.mp4")},modifier=Modifier.weight(1f)){Text("Save MP4")}
            }
            else->Button(enabled=images.isNotEmpty()&&approved,onClick={render()},modifier=Modifier.fillMaxWidth()){Text("Generate video")}
        }
    }
}
@Composable
private fun <T> ImageChoice(options:List<T>,selected:T,enabled:Boolean,label:(T)->String,onSelect:(T)->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        options.forEach{item->FilterChip(selected==item,onClick={onSelect(item)},enabled=enabled,label={Text(label(item))})}
    }
}
