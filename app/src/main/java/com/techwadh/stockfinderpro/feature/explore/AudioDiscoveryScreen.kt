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
import androidx.compose.foundation.horizontalScroll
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
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import com.techwadh.stockfinderpro.core.assets.asReference
import com.techwadh.stockfinderpro.feature.library.SaveReferenceButton
import java.util.Locale

@Composable
internal fun AudioDiscoveryScreen(initialQuery:String,onClose:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current
    var citizen by rememberSaveable{mutableStateOf(false)}
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("AUDIO COLLECTIONS",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Discover sound",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick=onClose){Text("Back")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(selected=!citizen,onClick={citizen=false},label={Text("Openverse")},modifier=Modifier.weight(1f))
            FilterChip(selected=citizen,onClick={citizen=true},label={Text("Citizen DJ")},modifier=Modifier.weight(1f))
        }
        if(citizen){
            BackHandler(onBack=onClose)
            CitizenDjPanel(Modifier.weight(1f).fillMaxWidth())
        }else OpenverseAudioPanel(initialQuery,onClose,Modifier.weight(1f).fillMaxWidth())
    }
}
@Composable
private fun CitizenDjPanel(modifier:Modifier){
    val context=LocalContext.current
    var notice by remember{mutableStateOf("")}
    fun open(url:String){
        if(!CitizenDjCollections.allowed(url))return
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure{notice="No browser available."}
    }
    LazyColumn(modifier,verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
        item{
            WorkspaceCard{
                Text("Library of Congress · Citizen DJ",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                Text("Curated official collection links. Listen, review rights and download individual samples on Citizen DJ. This is not an in-app API search or automatic sample-pack download.",style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={open(CitizenDjCollections.GUIDE)}){Text("Copyright & ethics guide")}
                TextButton(onClick={open(CitizenDjCollections.HOME)}){Text("All Citizen DJ collections")}
            }
        }
        if(notice.isNotBlank())item{Text(notice,style=MaterialTheme.typography.bodySmall)}
        items(CitizenDjCollection.entries,key={it.name}){c->
            WorkspaceCard(compact=true){
                Text(c.title,style=MaterialTheme.typography.titleMedium)
                Text(c.description,style=MaterialTheme.typography.bodySmall)
                Button(onClick={open(c.url)},modifier=Modifier.fillMaxWidth()){Text("Browse samples on Citizen DJ")}
            }
        }
        item{
            Text("After checking sample-specific rights, save an individual audio file and import it in Studio > Prepare & render > Audio mixer. Preserve source credits separately.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun OpenverseAudioPanel(initialQuery:String,onClose:()->Unit,modifier:Modifier){
    val context=LocalContext.current
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val adapter=remember{OpenverseAudioAdapter(SecureHttp())}
    var query by rememberSaveable{mutableStateOf(initialQuery.take(100))}
    var licenseName by rememberSaveable{mutableStateOf(OpenverseLicenseFilter.OPEN.name)}
    var categoryName by rememberSaveable{mutableStateOf(AudioCategory.ALL.name)}
    val filter=AudioDiscoveryFilter(OpenverseLicenseFilter.valueOf(licenseName),AudioCategory.valueOf(categoryName))
    var activeQuery by remember{mutableStateOf("")}
    var page by remember{mutableStateOf<OpenverseAudioPage?>(null)}
    var pageNumber by remember{mutableIntStateOf(1)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var notice by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<OpenverseAudio?>(null)}
    var copied by remember{mutableStateOf(false)}
    var fresh by remember{mutableStateOf(false)}
    var detailBusy by remember{mutableStateOf(false)}
    var detailNotice by remember{mutableStateOf("")}
    var detailJob by remember{mutableStateOf<Job?>(null)}
    fun dismiss(){detailJob?.cancel();selected=null}
    BackHandler{if(selected!=null)dismiss()else{job?.cancel();onClose()}}
    fun reset(){page=null;pageNumber=1;activeQuery="";notice=""}
    fun search(number:Int){
        if(busy)return
        val q=if(number==1)SearchPolicy.clean(query)else activeQuery
        if(q.isBlank())return
        focus.clearFocus();busy=true;notice=""
        if(number==1){page=null;activeQuery=q;pageNumber=1}
        job=scope.launch{
            try{
                page=withContext(Dispatchers.IO){adapter.search(ProviderQuery(MediaKind.AUDIO,q,mapOf("page" to number.toString()),filter),null)}
                pageNumber=number
                if(page?.items.isNullOrEmpty())notice="No matching license metadata on this page. Try another keyword or page."
            }catch(e:CancellationException){notice="Search cancelled";throw e}
            catch(e:ProviderFailure){notice=e.safeMessage}
            catch(_:Exception){notice="Openverse unavailable or response too large. Retry later."}
            finally{busy=false;job=null}
        }
    }
    fun open(item:OpenverseAudio){
        val url=OpenverseAudioParser.catalogUrl(item.identity.externalId)
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure{notice="No browser available."}
    }
    fun refresh(item:OpenverseAudio){
        if(detailBusy)return
        detailBusy=true;detailNotice="";fresh=false;copied=false
        detailJob=scope.launch{
            try{
                val updated=withContext(Dispatchers.IO){adapter.resolve(item.identity.externalId,MediaKind.AUDIO,null)}
                if(selected?.identity==item.identity){
                    if(updated!=null&&updated.evidence==item.evidence){selected=updated;fresh=true}
                    else if(updated!=null){selected=updated;fresh=true;detailNotice="Indexed metadata changed; review the new rights information."}
                    else detailNotice="Current metadata unavailable or no longer matches supported rights. Earlier metadata is not clearance."
                }
            }catch(e:CancellationException){throw e}
            catch(e:ProviderFailure){detailNotice=e.safeMessage}
            catch(_:Exception){detailNotice="Could not refresh metadata. Review the original source."}
            finally{detailBusy=false;detailJob=null}
        }
    }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedTextField(query,{query=it.take(100)},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Search music or sound effects")})
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            AudioCategory.entries.forEach{c->FilterChip(selected=filter.category==c,enabled=!busy,onClick={if(c!=filter.category){categoryName=c.name;reset()}},label={Text(c.label)})}
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OpenverseLicenseFilter.entries.forEach{l->FilterChip(selected=filter.license==l,enabled=!busy,onClick={if(l!=filter.license){licenseName=l.name;reset()}},label={Text(l.label)})}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=!busy&&query.isNotBlank(),onClick={search(1)},modifier=Modifier.weight(1f)){Text("Search audio")}
            if(busy)OutlinedButton(onClick={job?.cancel()}){Text("Cancel")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
            item{
                WorkspaceCard(compact=true){
                    Text("Free anonymous search · Source review",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                    Text("Indexed rights are not copyright clearance. Listen and save from the official source after review. No direct audio streaming or automatic import.",style=MaterialTheme.typography.bodySmall)
                }
            }
            if(notice.isNotBlank())item{Text(notice,style=MaterialTheme.typography.bodySmall)}
            page?.let{p->
                item{Text("Page "+pageNumber+" · "+p.total+" catalog matches · "+p.items.size+" shown",style=MaterialTheme.typography.labelMedium)}
                items(p.items,key={it.identity.key},contentType={"openverse-audio"}){item->
                    WorkspaceCard(compact=true){
                        Text(item.title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(item.evidence.creator.ifBlank{"Creator not supplied"}+" · "+item.source,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(listOf(audioDuration(item.durationMs),item.category.replace('_',' '),item.filetype.uppercase(Locale.ROOT)).filter{it.isNotBlank()}.joinToString(" · "),style=MaterialTheme.typography.labelMedium)
                        Surface(shape=MaterialTheme.shapes.small,color=MaterialTheme.colorScheme.surfaceContainerHigh){
                            Text(item.evidence.licenseLabel+" · Review",Modifier.padding(horizontal=8.dp,vertical=4.dp),style=MaterialTheme.typography.labelMedium)
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            OutlinedButton(onClick={selected=item;copied=false;fresh=false;detailNotice=""},modifier=Modifier.weight(1f)){Text("Rights details")}
                            Button(onClick={open(item)},modifier=Modifier.weight(1f)){Text("Listen at source")}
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
    selected?.let{item->
        AlertDialog(onDismissRequest={dismiss()},title={Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis)},
            text={
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(if(fresh)"Indexed item refreshed" else "Search metadata",style=MaterialTheme.typography.labelMedium)
                    if(detailBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(detailNotice.isNotBlank())Text(detailNotice,style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled=!detailBusy,onClick={refresh(item)},modifier=Modifier.fillMaxWidth()){Text("Refresh metadata")}
                    Text(item.evidence.licenseLabel,style=MaterialTheme.typography.titleMedium)
                    Text("Creator: "+item.evidence.creator.ifBlank{"Not supplied"})
                    Text("Duration: "+audioDuration(item.durationMs))
                    Text("License: "+item.evidence.licenseUrl,style=MaterialTheme.typography.bodySmall)
                    Text("Original page: "+item.evidence.sourceUrl,style=MaterialTheme.typography.bodySmall)
                    Text(item.evidence.credit,style=MaterialTheme.typography.bodySmall)
                    SaveReferenceButton(item.asReference(),!detailBusy)
                    Text("Review composition, recording and third-party rights. If permitted, save the original externally and import via Studio Audio mixer (up to 10 minutes). Keep credits with your video.",style=MaterialTheme.typography.labelSmall)
                    OutlinedButton(enabled=!detailBusy,onClick={
                        val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Audio attribution",item.evidence.credit+"\n"+item.evidence.sourceUrl+"\n"+item.evidence.licenseUrl))
                        copied=true
                    },modifier=Modifier.fillMaxWidth()){Text(if(copied)"Attribution copied" else "Copy attribution")}
                }
            },confirmButton={TextButton(onClick={open(item)}){Text("Open Openverse")}},
            dismissButton={TextButton(onClick={dismiss()}){Text("Close")}})
    }
}
internal fun audioDuration(ms:Long?):String{
    if(ms==null||ms<=0)return "Duration unknown"
    val seconds=ms/1000
    return if(seconds==0L)String.format(Locale.US,"%.2fs",ms/1000.0) else String.format(Locale.US,"%d:%02d",seconds/60,seconds%60)
}
