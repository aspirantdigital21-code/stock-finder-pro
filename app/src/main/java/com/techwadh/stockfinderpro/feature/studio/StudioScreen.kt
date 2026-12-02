package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import com.techwadh.stockfinderpro.feature.transfers.DownloadChoice
import kotlinx.coroutines.*

@Composable
fun StudioScreen(openPreview:(PreviewRequest)->Unit,openTransfers:()->Unit) {
    val context=LocalContext.current.applicationContext
    val prefs=remember(context){context.getSharedPreferences("studio_project_v1",Context.MODE_PRIVATE)}
    var project by remember(prefs){mutableStateOf(runCatching{StudioCodec.decode(prefs.getString("project","").orEmpty())}.getOrDefault(StudioProject()))}
    val scope=rememberCoroutineScope()
    val providers=remember(context){FootageProviders(SecureHttp(),PixabayCache(context))}
    val credentials=remember(context){CredentialStore(context)}
    var active by remember{mutableIntStateOf(-1)}
    var results by remember{mutableStateOf(emptyList<Footage>())}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var task by remember{mutableStateOf<Job?>(null)}
    var download by remember{mutableStateOf<Footage?>(null)}
    var preferred by remember{mutableStateOf<String?>(null)}
    var replaceScenes by remember{mutableStateOf(false)}
    var exportText by remember{mutableStateOf<String?>(null)}
    fun save(next:StudioProject) {
        project=next
        prefs.edit().putString("project",StudioCodec.encode(next)).apply()
    }
    fun update(index:Int,change:(StudioScene)->StudioScene) {
        save(project.copy(scenes=project.scenes.mapIndexed{i,s->if(i==index)change(s) else s}))
    }
    fun generate() {
        active=-1;results=emptyList();message=""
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
    fun search(index:Int) {
        if(busy)return
        val q=SearchPolicy.clean(project.scenes[index].keyword)
        if(q.isBlank()){message="Enter a footage keyword";return}
        active=index;results=emptyList();busy=true;message="Searching scene ${index+1}…"
        task=scope.launch {
            val notes=mutableListOf<String>()
            try {
                try { results=SearchPolicy.appendUnique(results,providers.wikimedia(q,emptyMap()).items,Filters()) }
                catch(e:CancellationException){throw e}
                catch(_:Exception){notes.add("Wikimedia unavailable")}
                try {
                    val key=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                    if(key==null)notes.add("Add Pixabay key in Settings")
                    else results=SearchPolicy.appendUnique(results,providers.pixabay(q,key,1,Filters()).items,Filters())
                } catch(e:CancellationException){throw e}
                catch(_:Exception){notes.add("Pixabay unavailable or rate limited")}
                message="${results.size} candidates · first page per provider"+if(notes.isEmpty())"" else " · "+notes.joinToString(" · ")
            } catch(e:CancellationException){message="Search cancelled";throw e}
            finally{busy=false;task=null}
        }
    }
    WorkspaceCard(compact=true) {
        Text("Script-to-footage",style=MaterialTheme.typography.titleLarge)
        Text("Write in Hindi, Hinglish or English. Keywords are suggested offline; edit them for better matches.",style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(project.title,{save(project.copy(title=it.take(100)))},Modifier.fillMaxWidth(),label={Text("Project title")},singleLine=true,enabled=!busy)
        OutlinedTextField(project.script,{save(project.copy(script=it.take(ScenePlanner.MAX_SCRIPT)))},Modifier.fillMaxWidth(),label={Text("Your script")},minLines=3,maxLines=6,enabled=!busy)
        Text("${project.script.length}/${ScenePlanner.MAX_SCRIPT} · One saved project",style=MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Button(enabled=!busy&&project.script.isNotBlank(),onClick={if(project.scenes.isNotEmpty())replaceScenes=true else generate()}){Text("Split scenes")}
            OutlinedButton(enabled=!busy&&project.scenes.isNotEmpty(),onClick={exportText=StudioCodec.report(project);export.launch("storyboard.txt")}){Text("Export plan")}
        }
    }
    if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
    if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={task?.cancel()}){Text("Cancel search")}}
    if(project.scenes.isNotEmpty()) Text("${project.scenes.size} scenes · ~${project.scenes.sumOf{it.seconds}}s · ${project.scenes.count{it.clip!=null}} matched",style=MaterialTheme.typography.titleSmall)
    var offset=0
    project.scenes.forEachIndexed{index,scene->
        val begin=offset;offset+=scene.seconds
        key(index) {
            WorkspaceCard(compact=true) {
                Text("Scene ${index+1} · ${begin}s–${begin+scene.seconds}s",style=MaterialTheme.typography.titleSmall)
                OutlinedTextField(scene.text,{v->update(index){it.copy(text=v.take(ScenePlanner.MAX_SCRIPT))}},Modifier.fillMaxWidth(),label={Text("Narration")},minLines=1,maxLines=3,enabled=!busy)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(scene.keyword,{v->update(index){it.copy(keyword=v.take(100))}},Modifier.weight(1f),label={Text("Footage keyword")},singleLine=true,enabled=!busy)
                    OutlinedTextField(scene.seconds.toString(),{v->v.toIntOrNull()?.let{n->update(index){it.copy(seconds=n.coerceIn(1,300))}}},Modifier.width(84.dp),label={Text("Sec")},singleLine=true,enabled=!busy)
                }
                scene.clip?.let { selected ->
                    Text("Selected: "+selected.title,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(selected.provider+" · "+selected.license,style=MaterialTheme.typography.labelSmall)
                    TextButton(enabled=!busy,onClick={update(index){it.copy(clip=null)}}){Text("Remove selection")}
                }
                Button(enabled=!busy&&scene.keyword.isNotBlank(),onClick={search(index)}){Text("Find footage")}
                if(active==index) {
                    results.forEach{clip->
                        HorizontalDivider()
                        Text(clip.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(clip.provider.label+" · "+clip.license+" · "+clip.duration.toInt()+"s",style=MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick={openPreview(PreviewRequest(clip,onDownload={variant->preferred=variant.url;download=clip}))}){Text("Preview")}
                            TextButton(enabled=!busy,onClick={
                                update(index){it.copy(clip=StudioClip(clip.key,clip.title,clip.provider.label,clip.creator,clip.sourceUrl,clip.license,clip.credit,clip.restrictions))}
                            }){Text("Select")}
                        }
                    }
                }
            }
        }
    }
    if(replaceScenes) AlertDialog(onDismissRequest={replaceScenes=false},title={Text("Replace scenes?")},text={Text("This replaces existing scene edits and selected footage references. Downloaded files are not affected.")},confirmButton={TextButton(onClick={replaceScenes=false;generate()}){Text("Replace")}},dismissButton={TextButton(onClick={replaceScenes=false}){Text("Cancel")}})
    download?.let{clip->DownloadChoice(clip,onClose={download=null;preferred=null},onQueued={download=null;preferred=null;openTransfers()},preferredUrl=preferred)}
}
