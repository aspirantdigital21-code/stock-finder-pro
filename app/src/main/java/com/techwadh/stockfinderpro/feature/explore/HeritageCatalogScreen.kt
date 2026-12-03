package com.techwadh.stockfinderpro.feature.explore

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import com.techwadh.stockfinderpro.core.assets.asReference
import com.techwadh.stockfinderpro.feature.library.SaveReferenceButton

@Composable
internal fun HeritageCatalogScreen(initialQuery:String,onClose:()->Unit,onSettings:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val store=remember(context){CredentialStore(context)}
    val http=remember{SecureHttp()}
    var sourceName by rememberSaveable{mutableStateOf(HeritageSource.LOC.name)}
    var kindName by rememberSaveable{mutableStateOf(MediaKind.IMAGE.name)}
    var openOnly by rememberSaveable{mutableStateOf(true)}
    val source=HeritageSource.valueOf(sourceName)
    val kind=MediaKind.valueOf(kindName)
    val filter=HeritageFilter(kind,openOnly)
    val hasKey=store.has(HeritageParser.EUROPEANA_KEY)
    var query by rememberSaveable{mutableStateOf(initialQuery.take(100))}
    var activeQuery by remember{mutableStateOf("")}
    var page by remember{mutableStateOf<HeritagePage?>(null)}
    var pageNumber by remember{mutableIntStateOf(1)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var notice by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<HeritageItem?>(null)}
    var detailBusy by remember{mutableStateOf(false)}
    var detailNotice by remember{mutableStateOf("")}
    var copied by remember{mutableStateOf(false)}
    var detailJob by remember{mutableStateOf<Job?>(null)}
    fun reset(){page=null;activeQuery="";pageNumber=1;notice=""}
    fun dismiss(){detailJob?.cancel();selected=null}
    fun close(){job?.cancel();detailJob?.cancel();onClose()}
    BackHandler{if(selected!=null)dismiss()else close()}
    fun search(number:Int){
        if(busy||(source.needsKey&&!hasKey))return
        val q=if(number==1)SearchPolicy.clean(query)else activeQuery
        if(q.isBlank())return
        focus.clearFocus();busy=true;notice=""
        if(number==1){reset();activeQuery=q}
        val adapter=HeritageCatalogAdapter(source,http)
        job=scope.launch{
            try{
                page=withContext(Dispatchers.IO){
                    val key=if(source.needsKey)store.read(HeritageParser.EUROPEANA_KEY) else null
                    if(source.needsKey&&key==null)throw ProviderFailure("Add a Europeana API key in Settings")
                    adapter.search(ProviderQuery(kind,q,mapOf("page" to number.toString()),filter),key)
                }
                pageNumber=number
                if(page?.items.isNullOrEmpty())notice="No matching reviewable records on this page. Try another keyword or page."
            }catch(e:CancellationException){notice="Search cancelled";throw e}
            catch(e:ProviderFailure){notice=e.safeMessage}
            catch(_:Exception){notice="Catalog unavailable or response too large. Check connection and credentials."}
            finally{busy=false;job=null}
        }
    }
    fun open(item:HeritageItem){
        if(!HeritageParser.allowedSource(item))return
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.sourceUrl)))}.onFailure{notice="No browser available."}
    }
    fun refresh(item:HeritageItem){
        if(detailBusy||item.identity.providerId!="LOC")return
        detailBusy=true;detailNotice="";copied=false
        detailJob=scope.launch{
            try{
                val result=withContext(Dispatchers.IO){HeritageCatalogAdapter(HeritageSource.LOC,http).resolve(item.identity.externalId,item.kind,null)}
                if(selected?.identity==item.identity){
                    if(result!=null){selected=result;detailNotice="Item metadata refreshed. Review rights at source."}
                    else detailNotice="Item unavailable or identity/type changed. Search metadata only."
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){detailNotice="Could not refresh item. Review official source."}
            finally{detailBusy=false;detailJob=null}
        }
    }
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("CULTURAL COLLECTIONS",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Culture & history",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick={close()}){Text("Back")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            HeritageSource.entries.forEach{p->FilterChip(selected=source==p,enabled=!busy,onClick={if(source!=p){sourceName=p.name;reset()}},
                modifier=Modifier.weight(1f),label={Text(p.label,maxLines=2)})}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            MediaKind.entries.forEach{k->FilterChip(selected=kind==k,enabled=!busy,onClick={if(kind!=k){kindName=k.name;reset()}},
                modifier=Modifier.weight(1f),label={Text(when(k){MediaKind.IMAGE->"Images";MediaKind.VIDEO->"Videos";MediaKind.AUDIO->"Audio"})})}
        }
        OutlinedTextField(query,{query=it.take(100)},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Search cultural media")})
        if(source==HeritageSource.EUROPEANA)Row(verticalAlignment=Alignment.CenterVertically){
            Checkbox(openOnly,{openOnly=it;reset()},enabled=!busy)
            Text("Open rights claims only",style=MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=!busy&&query.isNotBlank()&&(!source.needsKey||hasKey),onClick={search(1)},modifier=Modifier.weight(1f)){Text("Search catalog")}
            if(busy)OutlinedButton(onClick={job?.cancel()}){Text("Cancel")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text(if(source.needsKey)if(hasKey)"Europeana · Encrypted key" else "Europeana · API key required" else "Library of Congress · No API key",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                    if(source.needsKey&&!hasKey)Button(onClick={close();onSettings()},modifier=Modifier.fillMaxWidth()){Text("API settings")}
                    Text("Catalog discovery and rights review only. Metadata and open-rights claims do not prove item or file-level clearance. No automatic media transfer.",style=MaterialTheme.typography.bodySmall)
                }
            }
            if(notice.isNotBlank())item{Text(notice,style=MaterialTheme.typography.bodySmall)}
            page?.let{p->
                item{Text("Page "+pageNumber+" · "+p.total+" catalog matches · "+p.items.size+" shown",style=MaterialTheme.typography.labelMedium)}
                items(p.items,key={it.identity.key}){item->
                    WorkspaceCard(compact=true){
                        Text(item.institution.ifBlank{source.label},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,maxLines=2)
                        Text(item.title,style=MaterialTheme.typography.titleMedium,maxLines=3,overflow=TextOverflow.Ellipsis)
                        Text(listOf(item.creator,item.date).filter{it.isNotBlank()}.joinToString(" · ").ifBlank{"Creator/date not supplied"},style=MaterialTheme.typography.bodySmall,maxLines=2)
                        Text(HeritageParser.rightsLabel(item),style=MaterialTheme.typography.labelMedium)
                SaveReferenceButton(item.asReference(),!detailBusy)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            OutlinedButton(onClick={selected=item;copied=false;detailNotice=""},modifier=Modifier.weight(1f)){Text("Rights details")}
                            Button(onClick={open(item)},modifier=Modifier.weight(1f)){Text("Open source")}
                        }
                    }
                }
                item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(enabled=!busy&&pageNumber>1,onClick={search(pageNumber-1)},modifier=Modifier.weight(1f)){Text("Previous")}
                    Button(enabled=!busy&&p.next!=null,onClick={search(pageNumber+1)},modifier=Modifier.weight(1f)){Text("Next page")}
                }}
            }
        }
    }
    selected?.let{item->
        AlertDialog(onDismissRequest={dismiss()},title={Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis)},text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(detailBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(detailNotice.isNotBlank())Text(detailNotice,style=MaterialTheme.typography.bodySmall)
                if(item.identity.providerId=="LOC")OutlinedButton(enabled=!detailBusy,onClick={refresh(item)},modifier=Modifier.fillMaxWidth()){Text("Refresh item metadata")}
                Text("Creator / contributor: "+item.creator.ifBlank{"Not supplied"})
                Text("Institution: "+item.institution.ifBlank{"Not supplied"})
                Text("Date: "+item.date.ifBlank{"Not supplied"})
                Text(item.description,style=MaterialTheme.typography.bodySmall)
                Text("Rights: "+item.rights.joinToString("\n").ifBlank{"Not supplied"},style=MaterialTheme.typography.bodySmall)
                Text(HeritageParser.rightsLabel(item),style=MaterialTheme.typography.labelMedium)
                Text("Verify original item and file permissions before reuse. Copy source reference; no automatic license clearance.",style=MaterialTheme.typography.labelSmall)
                OutlinedButton(enabled=!detailBusy,onClick={
                    val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Cultural media source",listOf(item.title,item.creator,item.institution,item.date,item.sourceUrl,item.rights.joinToString("\n"),"Rights require review").joinToString("\n")))
                    copied=true
                },modifier=Modifier.fillMaxWidth()){Text(if(copied)"Reference copied" else "Copy source reference")}
            }
        },confirmButton={TextButton(onClick={open(item)}){Text("Open official source")}},dismissButton={TextButton(onClick={dismiss()}){Text("Close")}})
    }
}
