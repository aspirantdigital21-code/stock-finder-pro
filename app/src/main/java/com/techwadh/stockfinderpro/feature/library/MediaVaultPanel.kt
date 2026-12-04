package com.techwadh.stockfinderpro.feature.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import java.util.Locale

@Composable
internal fun MediaVaultPanel(onClose:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current.applicationContext
    val store=remember(context){StoredMediaStore(File(context.filesDir,"creative_media_v1"))}
    val scope=rememberCoroutineScope()
    var snapshot by remember{mutableStateOf<StoredMediaStore.Snapshot?>(null)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var message by remember{mutableStateOf("")}
    var credit by remember{mutableStateOf("")}
    var verified by remember{mutableStateOf(emptyMap<String,Boolean>())}
    var remove by remember{mutableStateOf<StoredMedia?>(null)}
    fun mib(n:Long)=String.format(Locale.US,"%.1f MiB",n/1048576.0)
    fun perform(block:suspend ()->Unit){
        if(busy)return
        busy=true;message=""
        job=scope.launch{
            try{block()}
            catch(e:CancellationException){message="Operation cancelled";throw e}
            catch(_:Exception){message="Operation failed. Check image format, available storage or saved media integrity."}
            finally{busy=false;job=null}
        }
    }
    suspend fun reload(){snapshot=withContext(Dispatchers.IO){store.snapshot()}}
    LaunchedEffect(Unit){try{reload()}catch(e:CancellationException){throw e}catch(_:Exception){message="Media vault unavailable"}}
    fun close(){job?.cancel();onClose()}
    BackHandler{if(remove!=null)remove=null else close()}
    fun import(uri:Uri){
        val note=credit
        perform{
            withContext(Dispatchers.IO){
                // Existing cache cleanup recognizes this exact session prefix, never the persistent vault.
                val temp=File(context.cacheDir,"image_video_"+UUID.randomUUID())
                check(temp.mkdir())
                try{
                    val image=LocalImageImport.read(context,uri,temp)
                    val operation=currentCoroutineContext()
                    store.insertNormalized(image.file,image.name,image.width,image.height,note){operation.ensureActive()}
                }finally{temp.deleteRecursively()}
            }
            reload();credit="";message="Image saved to private media vault"
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null&&!busy)import(uri)}
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Column(Modifier.weight(1f)){
                Text("CREATIVE LIBRARY",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Media vault",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick={close()}){Text("Back")}
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text("Private image assets",style=MaterialTheme.typography.titleMedium)
                    val state=snapshot
                    Text(if(state==null)"Loading library" else state.items.size.toString()+" saved · "+mib(state.retainedBytes)+" retained",
                        style=MaterialTheme.typography.bodySmall)
                    if(state!=null)LinearProgressIndicator(progress={(state.retainedBytes.toFloat()/StoredMediaCodec.MAX_TOTAL_BYTES).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                    Text("Up to 100 images / 512 MiB. JPEG, PNG and WebP are normalized to JPEG. Original files are unchanged. Rights remain your responsibility.",
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(credit,{credit=it.take(500)},enabled=!busy,modifier=Modifier.fillMaxWidth(),label={Text("Optional creator / source credit")},maxLines=3)
                    Button(enabled=!busy&&state!=null,onClick={picker.launch(arrayOf("image/jpeg","image/png","image/webp"))},modifier=Modifier.fillMaxWidth()){Text("Import local image")}
                    OutlinedButton(enabled=!busy,onClick={perform{reload();verified=emptyMap()}},modifier=Modifier.fillMaxWidth()){Text("Refresh vault")}
                    if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text("Cancel")}}
                    if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
                    if((state?.unreadable?:0)>0)Text("Some records are unreadable. They are preserved, not deleted.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                    Text("Separate from downloaded footage. Studio links are protected; JSON backups contain references, not image bytes.",
                        style=MaterialTheme.typography.labelSmall)
                }
            }
            items(snapshot?.items.orEmpty(),key={it.id}){asset->
                WorkspaceCard(compact=true){
                    Text(asset.title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(asset.width.toString()+" × "+asset.height+" · JPEG · "+mib(asset.bytes),style=MaterialTheme.typography.bodySmall)
                    Text(asset.provenance+" · "+asset.rights,style=MaterialTheme.typography.labelSmall)
                    if(asset.credit.isNotBlank())Text("Credit: "+asset.credit,style=MaterialTheme.typography.bodySmall)
                    asset.origin?.let{origin->
                        Text(origin.attribution(),style=MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick={
                            val clipboard=context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Image attribution",origin.attribution()))
                        },modifier=Modifier.fillMaxWidth()){Text("Copy source attribution")}
                    }
                    Text(when(verified[asset.id]){true->"SHA-256 verified";false->"Integrity check failed";null->"Integrity not checked this session"},
                        color=when(verified[asset.id]){true->MaterialTheme.colorScheme.primary;false->MaterialTheme.colorScheme.error;null->MaterialTheme.colorScheme.onSurfaceVariant},
                        style=MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        OutlinedButton(enabled=!busy,onClick={perform{
                            val ok=withContext(Dispatchers.IO){val operation=currentCoroutineContext();store.verify(asset.id){operation.ensureActive()}}
                            verified=verified+(asset.id to ok)
                        }},modifier=Modifier.weight(1f)){Text("Verify")}
                        TextButton(enabled=!busy,onClick={remove=asset},modifier=Modifier.weight(1f)){Text("Remove")}
                    }
                }
            }
        }
    }
    remove?.let{asset->
        AlertDialog(onDismissRequest={remove=null},title={Text("Remove saved image?")},text={Text("Only the private vault copy is removed. Images linked to saved projects cannot be removed.")},
            confirmButton={TextButton(onClick={remove=null;perform{
                val removed=withContext(Dispatchers.IO){
                    synchronized(com.techwadh.stockfinderpro.feature.studio.VaultProjectOwnership.lock){
                        store.remove(asset.id){com.techwadh.stockfinderpro.feature.studio.VaultProjectOwnership.referenced(context,asset.id)}
                    }
                }
                if(!removed){message="Image is linked to a saved project or ownership cannot be verified. Remove project links first.";return@perform}
                verified=verified-asset.id;reload();message="Vault image removed"
            }}){Text("Remove")}},dismissButton={TextButton(onClick={remove=null}){Text("Cancel")}})
    }
}
