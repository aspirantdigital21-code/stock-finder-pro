package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.techwadh.stockfinderpro.core.assets.*
import kotlinx.coroutines.*
import java.io.File

@Composable
internal fun StudioVaultPicker(enabled:Boolean,onSelected:(StudioImageRef)->Unit){
    val context=LocalContext.current.applicationContext
    val store=remember(context){StoredMediaStore(File(context.filesDir,"creative_media_v1"))}
    val scope=rememberCoroutineScope()
    var open by remember{mutableStateOf(false)}
    var records by remember{mutableStateOf<List<StoredMedia>?>(null)}
    var checking by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf("")}
    var task by remember{mutableStateOf<Job?>(null)}
    val select by rememberUpdatedState(onSelected)
    OutlinedButton(enabled=enabled,onClick={records=null;notice="";open=true},modifier=Modifier.fillMaxWidth()){Text("Choose image from Media vault")}
    if(open){
        LaunchedEffect(Unit){
            try{records=withContext(Dispatchers.IO){store.snapshot().items}}
            catch(e:CancellationException){throw e}catch(_:Exception){notice="Media vault unavailable"}
        }
        AlertDialog(onDismissRequest={task?.cancel();open=false},title={Text("Choose a saved image")},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Images use a 1–30 second still duration. Selecting replaces the scene video, not the original file.",style=MaterialTheme.typography.bodySmall)
                    if(records==null&&notice.isBlank())LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(records?.isEmpty()==true)Text("Import an image in Library > Media vault first.")
                    if(checking)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(notice.isNotBlank())Text(notice,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.heightIn(max=300.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        items(records.orEmpty(),key={it.id}){asset->
                            OutlinedButton(onClick={
                                if(!checking){
                                    checking=true;notice=""
                                    task=scope.launch{
                                        try{
                                            val resolved=withContext(Dispatchers.IO){
                                                val operation=currentCoroutineContext()
                                                store.verifiedImage(asset.id,asset.sha256){operation.ensureActive()}
                                            }
                                            if(resolved==null)notice="Image missing or failed integrity verification"
                                            else{select(StudioImageRef(asset.id,asset.sha256,asset.title));open=false}
                                        }catch(e:CancellationException){throw e}
                                        catch(_:Exception){notice="Could not verify image"}
                                        finally{checking=false;task=null}
                                    }
                                }
                            },enabled=!checking,modifier=Modifier.fillMaxWidth()){
                                Column(Modifier.padding(4.dp)){
                                    Text(asset.title,style=MaterialTheme.typography.titleSmall)
                                    Text(asset.width.toString()+" × "+asset.height+" · "+asset.provenance,style=MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },confirmButton={TextButton(onClick={task?.cancel();open=false}){Text("Close")}})
    }
}

@Composable
internal fun StudioStillThumbnail(ref:StudioImageRef,loader:ImageLoader,modifier:Modifier=Modifier){
    val context=LocalContext.current.applicationContext
    var file by remember(ref){mutableStateOf<File?>(null)}
    LaunchedEffect(ref){
        try{file=withContext(Dispatchers.IO){
            val operation=currentCoroutineContext()
            StoredMediaStore(File(context.filesDir,"creative_media_v1")).verifiedImage(ref.id,ref.sha256){operation.ensureActive()}?.second
        }}catch(e:CancellationException){throw e}catch(_:Exception){file=null}
    }
    Box(modifier,contentAlignment=Alignment.Center){
        Text("Image · "+ref.title,style=MaterialTheme.typography.labelSmall,maxLines=2)
        file?.let{f->AsyncImage(model=ImageRequest.Builder(context).data(f).size(320).crossfade(false).build(),
            imageLoader=loader,contentDescription=ref.title,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
    }
}
