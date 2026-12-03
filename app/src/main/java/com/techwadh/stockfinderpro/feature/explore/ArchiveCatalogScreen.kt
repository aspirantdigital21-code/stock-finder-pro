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
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import com.techwadh.stockfinderpro.core.assets.asReference
import com.techwadh.stockfinderpro.feature.library.SaveReferenceButton

@Composable
internal fun ArchiveCatalogScreen(initialQuery:String,onClose:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val http=remember{SecureHttp()}
    var collectionName by rememberSaveable{mutableStateOf(ArchiveCollection.PRELINGER.name)}
    val collection=ArchiveCollection.valueOf(collectionName)
    var query by rememberSaveable{mutableStateOf(initialQuery.take(100))}
    var activeQuery by remember{mutableStateOf("")}
    var page by remember{mutableStateOf<ArchivePage?>(null)}
    var pageNumber by remember{mutableIntStateOf(1)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var notice by remember{mutableStateOf("")}
    var detail by remember{mutableStateOf<ArchiveItem?>(null)}
    var detailBusy by remember{mutableStateOf(false)}
    var detailFresh by remember{mutableStateOf(false)}
    var detailNotice by remember{mutableStateOf("")}
    var detailJob by remember{mutableStateOf<Job?>(null)}
    fun dismissDetail(){detailJob?.cancel();detail=null}
    fun close(){job?.cancel();detailJob?.cancel();onClose()}
    BackHandler{if(detail!=null)dismissDetail()else close()}
    fun search(number:Int){
        if(busy)return
        val q=if(number==1)SearchPolicy.clean(query)else activeQuery
        if(q.isBlank())return
        focus.clearFocus();busy=true;notice=""
        if(number==1){page=null;activeQuery=q;pageNumber=1}
        val adapter=ArchiveCatalogAdapter(http,collection)
        job=scope.launch{
            try{
                page=withContext(Dispatchers.IO){adapter.search(ProviderQuery(MediaKind.VIDEO,q,mapOf("page" to number.toString()),Unit),null)}
                pageNumber=number
                if(page?.items.isNullOrEmpty())notice="No usable catalog entries on this page. Try another keyword or page."
            }catch(e:CancellationException){notice="Search cancelled";throw e}
            catch(e:ProviderFailure){notice=e.safeMessage}
            catch(_:IllegalArgumentException){notice="Enter a search keyword."}
            catch(_:Exception){notice="Archive unavailable or response too large. Retry later."}
            finally{busy=false;job=null}
        }
    }
    fun inspect(item:ArchiveItem){
        detailJob?.cancel();detail=item;detailFresh=false;detailBusy=true;detailNotice=""
        val adapter=ArchiveCatalogAdapter(http,collection)
        detailJob=scope.launch{
            try{
                val fresh=withContext(Dispatchers.IO){adapter.resolve(item.identity.externalId,MediaKind.VIDEO,null)}
                if(fresh!=null){detail=fresh;detailFresh=true}
                else detailNotice="Item unavailable or metadata identity/type changed. Search metadata only."
            }catch(e:CancellationException){throw e}
            catch(_:Exception){detailNotice="Could not refresh item metadata. Search metadata only."}
            finally{detailBusy=false;detailJob=null}
        }
    }
    fun open(item:ArchiveItem){
        if(!ArchiveCatalogParser.sourceAllowed(item))return
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.sourceUrl)))}
            .onFailure{notice="No browser available to open the official source."}
    }
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("HISTORICAL COLLECTIONS",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Archive & heritage",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick={close()}){Text("Back")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ArchiveCollection.entries.forEach{item->
                FilterChip(selected=collection==item,enabled=!busy,onClick={
                    if(collection!=item){collectionName=item.name;page=null;notice="";pageNumber=1;activeQuery=""}
                },label={Text(item.label,maxLines=2)},modifier=Modifier.weight(1f))
            }
        }
        OutlinedTextField(query,{query=it.take(100)},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Search archival films")})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=!busy&&query.isNotBlank(),onClick={search(1)},modifier=Modifier.weight(1f)){Text("Search archive")}
            if(busy)OutlinedButton(onClick={job?.cancel()}){Text("Cancel")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=8.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text("Public catalog · No API key",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                    Text("Search and rights review only. Collection membership and uploader statements are not copyright clearance. Review individual films on archive.org.",style=MaterialTheme.typography.bodySmall)
                    Text("No automatic media download or Studio export.",style=MaterialTheme.typography.labelSmall)
                }
            }
            if(notice.isNotBlank())item{Text(notice,style=MaterialTheme.typography.bodySmall)}
            page?.let{p->
                item{Text("Page "+pageNumber+" · "+p.total+" catalog matches · "+p.items.size+" shown",style=MaterialTheme.typography.labelMedium)}
                items(p.items,key={it.identity.key}){item->
                    WorkspaceCard{
                        Text(if(item.prelinger)"Prelinger Archives" else "Internet Archive",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                        Text(item.title,style=MaterialTheme.typography.titleMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                        Text(listOf(item.creator,item.date,item.runtime).filter{it.isNotBlank()}.joinToString(" · ").ifBlank{"Creator/date not supplied"},style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                        val assessment=remember(item){ArchiveCatalogParser.rightsAssessment(item)}
                        Text(assessment.eligibility.label,style=MaterialTheme.typography.labelMedium,color=if(assessment.eligibility==EditEligibility.BLOCKED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            OutlinedButton(enabled=!busy,onClick={inspect(item)},modifier=Modifier.weight(1f)){Text("Rights details")}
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
        val assessment=remember(item){ArchiveCatalogParser.rightsAssessment(item)}
        AlertDialog(onDismissRequest={dismissDetail()},title={Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis)},
            text={
                LazyColumn(Modifier.heightIn(max=340.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    if(detailBusy)item{LinearProgressIndicator(Modifier.fillMaxWidth());Text("Refreshing item metadata…")}
                    item{Text(if(detailFresh)"Item metadata refreshed" else "Search metadata",style=MaterialTheme.typography.labelMedium)}
                    if(detailNotice.isNotBlank())item{Text(detailNotice,style=MaterialTheme.typography.bodySmall)}
                    item{Text("ID: "+item.identity.externalId)}
                    item{Text("Creator: "+item.creator.ifBlank{"Not supplied"})}
                    item{Text("License URL (uploader): "+item.licenseUrls.joinToString("\n").ifBlank{"Not supplied"})}
                    item{Text("Rights: "+item.rights.ifBlank{"Not supplied"})}
                    item{Text("Possible copyright status: "+item.copyrightStatus.ifBlank{"Not supplied"})}
                    item{Text(assessment.eligibility.label+" · "+assessment.explanation,style=MaterialTheme.typography.bodySmall)}
                    item{SaveReferenceButton(item.asReference(),!detailBusy)}
                    if(item.prelinger)item{Text("Suggested source credit: Archival footage supplied by Internet Archive (at archive.org) in association with Prelinger Archives.",style=MaterialTheme.typography.bodySmall)}
                    item{Text("Review original file and rights before reuse. This item cannot be downloaded or added to Studio by this screen.",style=MaterialTheme.typography.bodySmall)}
                }
            },confirmButton={TextButton(onClick={open(item)}){Text("Open official source")}},
            dismissButton={TextButton(onClick={dismissDetail()}){Text("Close")}})
    }
}
