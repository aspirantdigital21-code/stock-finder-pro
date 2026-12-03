package com.techwadh.stockfinderpro.feature.explore

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.feature.library.LocalImageImport
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import android.content.Intent
import android.net.Uri

@Composable
internal fun CommonsImageImportPanel(item:OpenverseImage){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var candidate by remember(item.identity){mutableStateOf<CommonsImageCandidate?>(null)}
    var checked by remember(item.identity){mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var message by remember{mutableStateOf("")}
    var saved by remember{mutableStateOf(false)}
    fun run(block:suspend ()->Unit){
        if(busy)return
        busy=true;message=""
        job=scope.launch{
            try{block()}
            catch(e:CancellationException){message="Cancelled · refresh vault if needed";throw e}
            catch(_:Exception){message="Source evidence, retrieval or image validation failed. Use official source review instead."}
            finally{busy=false;job=null}
        }
    }
    HorizontalDivider()
    Text("Creative import",style=MaterialTheme.typography.titleMedium)
    if(!CommonsImageResolver.eligible(item)){
        Text("Direct import is not supported for this source or license. Review the original and use local import if permitted.",style=MaterialTheme.typography.bodySmall)
        return
    }
    Text("Supported Commons originals only. Check the source file page, license and other rights before saving.",style=MaterialTheme.typography.bodySmall)
    OutlinedButton(enabled=!busy,onClick={candidate=null;checked=false;saved=false;run{
        candidate=withContext(Dispatchers.IO){withTimeout(75_000L){CommonsImageResolver.resolve(item)}}
    }},modifier=Modifier.fillMaxWidth()){Text("Check original source")}
    candidate?.let{c->
        Text(c.origin.attribution(),style=MaterialTheme.typography.bodySmall)
        Text(c.mime+" · "+c.width+" × "+c.height+" · "+c.bytes+" bytes",style=MaterialTheme.typography.labelSmall)
        OutlinedButton(enabled=!busy,onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(c.origin.sourcePage)))}
            .onFailure{message="No browser available"}},modifier=Modifier.fillMaxWidth()){Text("Review Commons file page")}
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Checkbox(checked=checked,onCheckedChange={checked=it},enabled=!busy&&!saved)
            Text("I reviewed the original item and applicable rights and will preserve attribution.",style=MaterialTheme.typography.bodySmall)
        }
        Button(enabled=checked&&!busy&&!saved,onClick={run{
            withContext(Dispatchers.IO){
                // Recheck exact evidence immediately before retrieval; user must review again if it changed.
                val fresh=withTimeout(75_000L){CommonsImageResolver.resolve(item)}
                require(fresh.copy(origin=fresh.origin.copy(reviewedAt=c.origin.reviewedAt))==c)
                val temp=File(context.cacheDir,"image_video_"+UUID.randomUUID());check(temp.mkdir())
                try{
                    val raw=File(temp,"original.input")
                    CommonsOriginalClient.fetch(fresh,raw)
                    val still=LocalImageImport.normalize(raw,temp,item.title,fresh.mime,fresh.width,fresh.height)
                    val operation=currentCoroutineContext()
                    StoredMediaStore(File(context.filesDir,"creative_media_v1")).insertNormalized(
                        still.file,still.name,still.width,still.height,"",origin=fresh.origin){operation.ensureActive()}
                }finally{temp.deleteRecursively()}
            }
            saved=true;message="Saved to Library > Media vault"
        }},modifier=Modifier.fillMaxWidth()){Text(if(saved)"Saved to vault" else "Import reviewed original")}
    }
    if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text("Cancel import")}}
    if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
}
