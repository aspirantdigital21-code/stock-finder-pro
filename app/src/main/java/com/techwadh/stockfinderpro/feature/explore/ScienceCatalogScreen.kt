package com.techwadh.stockfinderpro.feature.explore

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.assets.MediaKind
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import com.techwadh.stockfinderpro.core.assets.asReference
import com.techwadh.stockfinderpro.feature.library.SaveReferenceButton

@Composable
internal fun ScienceCatalogScreen(initialQuery:String,onClose:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val http=remember{SecureHttp()}
    var sourceName by rememberSaveable{mutableStateOf(ScienceSource.NASA.name)}
    val source=ScienceSource.valueOf(sourceName)
    var query by rememberSaveable{mutableStateOf(initialQuery.take(100))}
    var activeQuery by remember{mutableStateOf("")}
    var page by remember{mutableStateOf<SciencePage?>(null)}
    var pageNumber by remember{mutableIntStateOf(1)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var notice by remember{mutableStateOf("")}
    var detail by remember{mutableStateOf<ScienceItem?>(null)}
    fun close(){job?.cancel();onClose()}
    BackHandler{if(detail!=null)detail=null else close()}
    fun search(number:Int){
        if(busy)return
        val q=if(number==1)SearchPolicy.clean(query) else activeQuery
        if(q.isBlank())return
        focus.clearFocus();busy=true;notice=""
        if(number==1){page=null;activeQuery=q;pageNumber=1}
        val adapter=ScienceCatalogAdapter(source,http)
        job=scope.launch{
            try{
                page=withContext(Dispatchers.IO){adapter.search(ProviderQuery(MediaKind.VIDEO,q,mapOf("page" to number.toString()),Unit),null)}
                pageNumber=number
                if(page?.items.isNullOrEmpty())notice="No matching catalog entries on this page. Try another keyword or next page."
            }catch(e:CancellationException){notice="Search cancelled";throw e}
            catch(e:ProviderFailure){notice=e.safeMessage}
            catch(_:Exception){notice="Catalog unavailable. Retry later."}
            finally{busy=false;job=null}
        }
    }
    fun open(item:ScienceItem){
        if(!ScienceCatalogParser.sourceAllowed(item))return
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.sourceUrl)))}
            .onFailure{notice="No browser available to open the official source."}
    }
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("SCIENCE COLLECTIONS",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Space & Earth",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick={close()}){Text("Back")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ScienceSource.entries.forEach{item->
                FilterChip(selected=source==item,enabled=!busy,onClick={
                    if(source!=item){sourceName=item.name;page=null;notice="";pageNumber=1;activeQuery=""}
                },label={Text(if(item==ScienceSource.NASA)"NASA Library" else "NASA SVS")},modifier=Modifier.weight(1f))
            }
        }
        OutlinedTextField(query,{query=it.take(100)},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Search science footage")})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=!busy&&query.isNotBlank(),onClick={search(1)},modifier=Modifier.weight(1f)){Text("Search catalog")}
            if(busy)OutlinedButton(onClick={job?.cancel()}){Text("Cancel")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=8.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text("Official API · No key required",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                    Text("Discovery & source review only. Public-domain claims, third-party music, people and NASA identifiers require item-level review. No automatic download or Studio export.",style=MaterialTheme.typography.bodySmall)
                    Text("Not affiliated with or endorsed by NASA.",style=MaterialTheme.typography.labelSmall)
                }
            }
            if(notice.isNotBlank())item{Text(notice,style=MaterialTheme.typography.bodySmall)}
            page?.let{p->
                item{Text("Page "+pageNumber+(p.total?.let{" · "+it+" catalog matches"}?:"")+" · "+p.items.size+" shown",style=MaterialTheme.typography.labelMedium)}
                items(p.items,key={it.identity.key}){item->
                    WorkspaceCard{
                        Text(source.label+" · "+item.typeLabel,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                        Text(item.title,style=MaterialTheme.typography.titleMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                        Text(item.description.ifBlank{"Open official source for details."},maxLines=3,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                        Text("Rights review required",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.error)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            OutlinedButton(onClick={detail=item},modifier=Modifier.weight(1f)){Text("Details")}
                            Button(onClick={open(item)},modifier=Modifier.weight(1f)){Text("Open source")}
                        }
                    }
                }
                item{
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(enabled=!busy&&pageNumber>1,onClick={search(pageNumber-1)},modifier=Modifier.weight(1f)){Text("Previous")}
                        Button(enabled=!busy&&p.next!=null,onClick={search(pageNumber+1)},modifier=Modifier.weight(1f)){Text("Next page")}
                    }
                }
            }
        }
    }
    detail?.let{item->
        AlertDialog(onDismissRequest={detail=null},title={Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis)},
            text={
                LazyColumn(Modifier.heightIn(max=320.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    item{Text(item.typeLabel+" · ID "+item.identity.externalId,style=MaterialTheme.typography.labelMedium)}
                    item{Text(item.date,style=MaterialTheme.typography.labelSmall)}
                    item{Text(item.description)}
                    item{Text("Catalog credit: "+item.credit,style=MaterialTheme.typography.bodySmall)}
                    item{SaveReferenceButton(item.asReference())}
                    item{Text("Check the official item page for copyright exceptions, contributor credits, licensed music and identifiable people. This entry is not cleared for commercial editing.",style=MaterialTheme.typography.bodySmall)}
                }
            },
            confirmButton={TextButton(onClick={open(item)}){Text("Open official source")}},
            dismissButton={TextButton(onClick={detail=null}){Text("Close")}})
    }
}
