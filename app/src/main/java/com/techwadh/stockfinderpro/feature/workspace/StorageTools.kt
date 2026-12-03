package com.techwadh.stockfinderpro.feature.workspace

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.transfer.MediaCatalog
import com.techwadh.stockfinderpro.core.search.PixabayCache
import com.techwadh.stockfinderpro.feature.studio.*
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

@Composable
internal fun StorageTools(studio:StudioWorkspace,catalog:MediaCatalog){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var refresh by remember{mutableIntStateOf(0)}
    var sizes by remember{mutableStateOf<List<Long>?>(null)}
    var staged by remember{mutableStateOf<List<StudioProject>?>(null)}
    var draftOnly by remember{mutableStateOf(false)}
    fun mib(n:Long)=if(n>=1073741824L)String.format(Locale.US,"%.1f GiB",n/1073741824.0) else String.format(Locale.US,"%.1f MiB",n/1048576.0)
    LaunchedEffect(refresh){
        sizes=withContext(Dispatchers.IO){
            val cache=File(context.filesDir,"pixabay_search_v1")
            listOf(context.filesDir.usableSpace,cache.listFiles()?.filter{it.isFile}?.sumOf{it.length()}?:0L,context.filesDir.totalSpace,studio.audioStore.bytes())
        }
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null&&!busy){
            val projects=if(draftOnly)listOfNotNull(studio.unsavedDraft()) else studio.backupProjects()
            draftOnly=false
            busy=true;scope.launch{
                try{
                    withContext(Dispatchers.IO){
                        val bytes=ProjectBackup.encode(projects).toByteArray(Charsets.UTF_8)
                        (context.contentResolver.openOutputStream(uri,"w")?:error("No output stream")).use{it.write(bytes)}
                    }
                    message="Exported "+projects.size+" project(s). Media and keys excluded."
                }catch(e:CancellationException){throw e}catch(e:Exception){message=e.message?.take(160)?:"Backup failed"}
                finally{busy=false}
            }
        }
    }
    val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!busy){
            busy=true;scope.launch{
                try{
                    staged=withContext(Dispatchers.IO){
                        val bytes=ByteArrayOutputStream()
                        (context.contentResolver.openInputStream(uri)?:error("Cannot open backup")).use{input->
                            val buffer=ByteArray(8192)
                            while(true){
                                val n=input.read(buffer);if(n<0)break
                                require(bytes.size()+n<=ProjectBackup.MAX_BYTES){"Backup exceeds 16 MiB"}
                                bytes.write(buffer,0,n)
                            }
                        }
                        ProjectBackup.decode(bytes.toByteArray().toString(Charsets.UTF_8))
                    }
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Invalid or unsupported project backup. Nothing imported."}
                finally{busy=false}
            }
        }
    }
    Text("Storage & backup",style=MaterialTheme.typography.titleLarge)
    WorkspaceCard(compact=true) {
        Text("Device storage",style=MaterialTheme.typography.titleMedium)
        val data=sizes
        if(data==null) LinearProgressIndicator(Modifier.fillMaxWidth()) else {
            Text(mib(data[0])+" free",style=MaterialTheme.typography.headlineSmall)
            if(data[2]>0) {
                LinearProgressIndicator(progress={(1f-data[0].toFloat()/data[2]).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                Text("Total volume: "+mib(data[2]),style=MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)){Text("Saved footage",style=MaterialTheme.typography.labelSmall);Text(mib(catalog.snapshot.bytes),style=MaterialTheme.typography.titleMedium)}
                Column(Modifier.weight(1f)){Text("Pixabay / Pexels cache",style=MaterialTheme.typography.labelSmall);Text(mib(data[1]),style=MaterialTheme.typography.titleMedium)}
            }
        }
        if(data!=null)Text("Project audio · "+mib(data[3]),style=MaterialTheme.typography.labelMedium)
        Text("Only expired provider responses can be cleaned. Fresh 24-hour cache and downloaded originals are preserved.",style=MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled=!busy,onClick={
            busy=true;scope.launch{
                try{val n=PixabayCache(context).cleanExpired();message="Removed "+n+" expired response(s).";refresh++}
                catch(e:CancellationException){throw e}catch(_:Exception){message="Cleanup failed"}finally{busy=false}
            }
        }){Text("Clean expired cache")}
    }
    WorkspaceCard(compact=true) {
        Text("Project backup",style=MaterialTheme.typography.titleMedium)
        Text("Saved projects: "+studio.saved.size+"/50",style=MaterialTheme.typography.labelMedium)
        LinearProgressIndicator(progress={studio.saved.size.coerceIn(0,50)/50f},modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedButton(enabled=!busy&&studio.backupProjects().isNotEmpty(),onClick={draftOnly=false;export.launch("StockFinder_projects.json")},modifier=Modifier.weight(1f)){Text("Backup")}
            OutlinedButton(enabled=!busy,onClick={import.launch(arrayOf("application/json","text/plain"))},modifier=Modifier.weight(1f)){Text("Import")}
        }
        if(studio.saved.size>=ProjectBackup.MAX_PROJECTS&&studio.unsavedDraft()!=null){
            Text("Project slots full. Back up the unsaved draft separately.",style=MaterialTheme.typography.bodySmall)
            OutlinedButton(enabled=!busy,onClick={draftOnly=true;export.launch("StockFinder_draft.json")},modifier=Modifier.fillMaxWidth()){Text("Backup unsaved draft")}
        }
        Text("Backs up scripts, scenes, timings, source references and saved creative settings. No media bytes, audio files or API keys. Imported project copies need audio reattached. Imports create new copies; existing projects stay intact. Missing media must be downloaded again.",style=MaterialTheme.typography.bodySmall)
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
    }
    staged?.let{projects->
        AlertDialog(onDismissRequest={staged=null},title={Text("Import "+projects.size+" project(s)?")},
            text={Text("Creates new local copies. Existing projects will not be replaced. Review source references and licenses before rendering.")},
            confirmButton={TextButton(enabled=studio.saved.size+projects.size<=50,onClick={
                try{message="Imported "+studio.importCopies(projects)+" project(s). Open Studio > Projects."}
                catch(e:Exception){message=e.message?.take(160)?:"Import failed"}
                staged=null
            }){Text("Import copies")}},dismissButton={TextButton(onClick={staged=null}){Text("Cancel")}})
    }
}
