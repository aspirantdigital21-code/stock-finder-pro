package com.techwadh.stockfinderpro.feature.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*

@Composable
internal fun SaveReferenceButton(reference:AssetReference,enabled:Boolean=true){
    val context=LocalContext.current
    val store=remember(context){AssetReferenceStore(context)}
    val scope=rememberCoroutineScope()
    var busy by remember(reference){mutableStateOf(false)}
    var message by remember(reference){mutableStateOf("")}
    OutlinedButton(enabled=enabled&&!busy,onClick={
        busy=true;message=""
        scope.launch{
            try{withContext(Dispatchers.IO){store.save(reference)};message="Reference saved in Library"}
            catch(e:CancellationException){throw e}
            catch(e:Exception){message=e.message?.take(120)?:"Could not save reference"}
            finally{busy=false}
        }
    },modifier=Modifier.fillMaxWidth()){Text(if(busy)"Saving…"else "Save reference")}
    if(message.isNotBlank())Text(message,style=MaterialTheme.typography.labelSmall)
}
@Composable
internal fun AssetReferencePanel(combined:Boolean,initialQuery:String,onClose:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current
    val store=remember(context){AssetReferenceStore(context)}
    val scope=rememberCoroutineScope()
    var query by rememberSaveable{mutableStateOf(initialQuery.take(100))}
    var kindName by rememberSaveable{mutableStateOf(if(combined)"VIDEO"else "ALL")}
    val kind=MediaKind.entries.firstOrNull{it.name==kindName}
    var records by remember{mutableStateOf(emptyList<AssetReference>())}
    var lanes by remember{mutableStateOf(emptyList<CatalogLane>())}
    var activeQuery by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var task by remember{mutableStateOf<Job?>(null)}
    var detail by remember{mutableStateOf<AssetReference?>(null)}
    var remove by remember{mutableStateOf<AssetReference?>(null)}
    fun close(){task?.cancel();onClose()}
    BackHandler{if(detail!=null)detail=null else if(remove!=null)remove=null else close()}
    fun reload(){
        if(busy)return
        busy=true;message=""
        task=scope.launch{
            try{records=withContext(Dispatchers.IO){store.read()}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){message=e.message?:"Reference library unavailable"}
            finally{busy=false;task=null}
        }
    }
    LaunchedEffect(combined){if(!combined)reload()}
    fun search(){
        if(busy||kind==null||query.isBlank())return
        val requested=kind;val keyword=query.trim()
        busy=true;records=emptyList();lanes=emptyList();activeQuery=keyword;message=""
        task=scope.launch{
            try{
                val result=withContext(Dispatchers.IO){
                    val key=runCatching{CredentialStore(context).read(HeritageParser.EUROPEANA_KEY)}.getOrNull()
                    CombinedCatalogSearch.search(requested,keyword,key,onLane={lane->
                        withContext(Dispatchers.Main.immediate){
                            lanes=lanes+lane
                            records=(records+lane.items).distinctBy{it.key}
                        }
                    })
                }
                lanes=result;records=result.flatMap{it.items}.distinctBy{it.key}
                if(records.isEmpty())message="No reviewable records returned. See source statuses."
            }catch(e:CancellationException){message="Search cancelled · completed results retained";throw e}
            catch(_:Exception){message="Combined catalog search failed"}
            finally{busy=false;task=null}
        }
    }
    val matches=remember(records,query,activeQuery,kind,combined){AssetReferenceMatcher.rank(records,if(combined)activeQuery else query,kind,includeUnmatched=combined)}
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(if(combined)"CROSS-SOURCE DISCOVERY"else "UNIVERSAL ASSET LIBRARY",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text(if(combined)"Combined catalog search"else "Saved references",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick={close()}){Text("Back")}
        }
        OutlinedTextField(query,{query=it.take(100)},modifier=Modifier.fillMaxWidth(),enabled=!busy,singleLine=true,label={Text("Keyword / scene description")})
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            ((if(combined)emptyList<String>()else listOf("ALL"))+MediaKind.entries.map{it.name}).forEach{n->
                FilterChip(selected=kindName==n,enabled=!busy,onClick={if(kindName!=n){kindName=n;if(combined){records=emptyList();lanes=emptyList();activeQuery="";message=""}}},
                    label={Text(if(n=="ALL")"All"else n.lowercase(java.util.Locale.ROOT).replaceFirstChar{it.uppercase()})})
            }
        }
        if(combined)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Button(enabled=!busy&&query.isNotBlank(),onClick={search()},modifier=Modifier.weight(1f)){Text("Search catalogs")}
            if(busy)OutlinedButton(onClick={task?.cancel()}){Text("Cancel")}
        }else OutlinedButton(enabled=!busy,onClick={reload()},modifier=Modifier.fillMaxWidth()){Text("Refresh saved references")}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text(if(combined)"One page per eligible discovery source. Video downloads still use normal footage search."else "Saved catalog metadata, separate from downloaded footage.",style=MaterialTheme.typography.titleSmall)
                    Text("Matches use text evidence only, including supported Hindi/Hinglish terms. Review original rights; no automatic import or Studio selection.",style=MaterialTheme.typography.bodySmall)
                }
            }
            if(message.isNotBlank())item{Text(message,style=MaterialTheme.typography.bodySmall)}
            if(combined&&lanes.isNotEmpty())item{
                WorkspaceCard(compact=true){
                    Text("Source results",style=MaterialTheme.typography.titleSmall)
                    lanes.forEach{Text(it.name+" · "+it.note+" · "+it.elapsedMs+" ms",style=MaterialTheme.typography.labelSmall)}
                }
            }
            item{Text(if(combined)matches.size.toString()+" catalog results · "+matches.count{it.score>0}+" with matching text" else matches.size.toString()+" matches · "+records.size+" references",style=MaterialTheme.typography.labelMedium)}
            items(matches,key={it.reference.key}){m->
                val r=m.reference
                WorkspaceCard(compact=true){
                    Text(r.provider+" · "+r.kind.name,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                    Text(r.title,style=MaterialTheme.typography.titleMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                    Text(r.creator.ifBlank{"Creator not supplied"},style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    if(m.evidence.isNotEmpty())Text("Metadata evidence: "+m.evidence.joinToString(", "),style=MaterialTheme.typography.labelMedium)
                    else if(combined)Text("No local text evidence · review relevance",style=MaterialTheme.typography.labelSmall)
                    Text("Review required",style=MaterialTheme.typography.labelSmall)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        OutlinedButton(onClick={detail=r},modifier=Modifier.weight(1f)){Text("Details")}
                        if(!combined)TextButton(enabled=!busy,onClick={remove=r},modifier=Modifier.weight(1f)){Text("Remove")}
                    }
                    if(combined)SaveReferenceButton(r)
                }
            }
        }
    }
    detail?.let{r->
        var copied by remember(r){mutableStateOf(false)}
        var notice by remember(r){mutableStateOf("")}
        AlertDialog(onDismissRequest={detail=null},title={Text(r.title,maxLines=2)},text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text(r.referenceText(),style=MaterialTheme.typography.bodySmall)
                if(r.description.isNotBlank())Text(r.description,style=MaterialTheme.typography.bodySmall)
                if(!combined)Text("Saved snapshot; rights metadata may be stale.",style=MaterialTheme.typography.labelSmall)
                OutlinedButton(onClick={
                    val c=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    c.setPrimaryClip(ClipData.newPlainText("Asset source reference",r.referenceText()));copied=true
                },modifier=Modifier.fillMaxWidth()){Text(if(copied)"Copied"else "Copy source reference")}
                if(combined)SaveReferenceButton(r)
                if(notice.isNotBlank())Text(notice,style=MaterialTheme.typography.labelSmall)
            }
        },confirmButton={TextButton(onClick={
            if(AssetReferencePolicy.valid(r))runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(r.sourceUrl)))}
                .onFailure{notice="No browser available"}
        }){Text("Open official source")}},dismissButton={TextButton(onClick={detail=null}){Text("Close")}})
    }
    remove?.let{r->
        AlertDialog(onDismissRequest={remove=null},title={Text("Remove saved reference?")},text={Text("Only this bookmark is removed. Downloaded media and projects remain unchanged.")},
            confirmButton={TextButton(enabled=!busy,onClick={
                remove=null;busy=true
                task=scope.launch{
                    try{records=withContext(Dispatchers.IO){store.remove(r.key);store.read()};message="Reference removed"}
                    catch(e:CancellationException){throw e}
                    catch(e:Exception){message=e.message?:"Remove failed"}
                    finally{busy=false;task=null}
                }
            }){Text("Remove")}},dismissButton={TextButton(onClick={remove=null}){Text("Cancel")}})
    }
}
