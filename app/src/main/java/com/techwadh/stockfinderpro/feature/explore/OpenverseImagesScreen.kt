package com.techwadh.stockfinderpro.feature.explore

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import com.techwadh.stockfinderpro.core.assets.asReference
import com.techwadh.stockfinderpro.feature.library.SaveReferenceButton

@Composable
internal fun OpenverseImagesScreen(initialQuery:String,onClose:()->Unit,modifier:Modifier=Modifier){
    val context=LocalContext.current
    val focus=LocalFocusManager.current
    val scope=rememberCoroutineScope()
    val adapter=remember{OpenverseImageAdapter(SecureHttp())}
    val loader=remember(context){ImageLoader.Builder(context.applicationContext)
        .okHttpClient{OpenverseThumbnailClient.client}.diskCache(null).build()}
    DisposableEffect(loader){onDispose{loader.shutdown()}}
    var query by rememberSaveable{mutableStateOf(initialQuery.take(100))}
    var filterName by rememberSaveable{mutableStateOf(OpenverseImageFilter.OPEN.name)}
    val filter=OpenverseImageFilter.valueOf(filterName)
    var activeQuery by remember{mutableStateOf("")}
    var page by remember{mutableStateOf<OpenversePage?>(null)}
    var pageNumber by remember{mutableIntStateOf(1)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var notice by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<OpenverseImage?>(null)}
    var copied by remember{mutableStateOf(false)}
    fun close(){job?.cancel();onClose()}
    BackHandler{if(selected!=null)selected=null else close()}
    fun search(number:Int){
        if(busy)return
        val q=if(number==1)SearchPolicy.clean(query)else activeQuery
        if(q.isBlank())return
        focus.clearFocus();busy=true;notice=""
        if(number==1){page=null;activeQuery=q;pageNumber=1}
        job=scope.launch{
            try{
                page=withContext(Dispatchers.IO){adapter.search(ProviderQuery(MediaKind.IMAGE,q,mapOf("page" to number.toString()),filter),null)}
                pageNumber=number
                if(page?.items.isNullOrEmpty())notice="No matching license metadata on this page. Try another keyword or next page."
            }catch(e:CancellationException){notice="Search cancelled";throw e}
            catch(e:ProviderFailure){notice=e.safeMessage}
            catch(_:Exception){notice="Openverse unavailable or response too large. Retry later."}
            finally{busy=false;job=null}
        }
    }
    fun open(item:OpenverseImage){
        // Open the official Openverse item page. Original links are not launched directly from indexed metadata.
        val url=OpenverseImageParser.catalogUrl(item.identity.externalId)
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
            .onFailure{notice="No browser available."}
    }
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("OPENVERSE · IMAGE COLLECTION",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Discover images",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick={close()}){Text("Back")}
        }
        OutlinedTextField(query,{query=it.take(100)},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Search images")})
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OpenverseImageFilter.entries.forEach{item->
                FilterChip(selected=filter==item,enabled=!busy,onClick={
                    if(filter!=item){filterName=item.name;page=null;notice="";pageNumber=1;activeQuery=""}
                },label={Text(item.label)})
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=!busy&&query.isNotBlank(),onClick={search(1)},modifier=Modifier.weight(1f)){Text("Search images")}
            if(busy)OutlinedButton(onClick={job?.cancel()}){Text("Cancel")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyVerticalGrid(columns=GridCells.Adaptive(148.dp),modifier=Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement=Arrangement.spacedBy(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
            item(span={GridItemSpan(maxLineSpan)}){
                Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceContainer){
                    Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("Free anonymous search · Verify at original source",style=MaterialTheme.typography.titleSmall)
                        Text("Indexed license information is not copyright clearance. Thumbnails and attribution review only; full image import/editing is not enabled.",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if(notice.isNotBlank())item(span={GridItemSpan(maxLineSpan)}){Text(notice,style=MaterialTheme.typography.bodySmall)}
            page?.let{p->
                item(span={GridItemSpan(maxLineSpan)}){Text("Page "+pageNumber+" · "+p.total+" catalog matches · "+p.items.size+" shown",style=MaterialTheme.typography.labelMedium)}
                items(p.items,key={it.identity.key},contentType={"openverse-image"}){item->
                    Card(onClick={copied=false;selected=item},shape=MaterialTheme.shapes.large){
                        Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                            OpenverseThumb(item,loader,Modifier.fillMaxWidth().aspectRatio(1.45f))
                            Text(item.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text(item.source,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Surface(shape=MaterialTheme.shapes.small,color=MaterialTheme.colorScheme.surfaceContainerHigh){
                                Text(item.evidence.licenseLabel,Modifier.padding(horizontal=6.dp,vertical=4.dp),style=MaterialTheme.typography.labelMedium)
                            }
                            Text("Verify rights",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item(span={GridItemSpan(maxLineSpan)}){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(enabled=!busy&&pageNumber>1,onClick={search(pageNumber-1)},modifier=Modifier.weight(1f)){Text("Previous")}
                        Button(enabled=!busy&&p.next!=null,onClick={search(pageNumber+1)},modifier=Modifier.weight(1f)){Text("Next page")}
                    }
                }
            }
        }
    }
    selected?.let{item->
        AlertDialog(onDismissRequest={selected=null},title={Text(item.title,maxLines=2,overflow=TextOverflow.Ellipsis)},
            text={
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    OpenverseThumb(item,loader,Modifier.fillMaxWidth().height(140.dp))
                    Text(item.evidence.licenseLabel,style=MaterialTheme.typography.titleMedium)
                    Text("Creator: "+item.evidence.creator.ifBlank{"Not supplied"})
                    Text("Source: "+item.source)
                    if(item.width>0&&item.height>0)Text("Original metadata: "+item.width+" × "+item.height)
                    Text("License URL: "+item.evidence.licenseUrl,style=MaterialTheme.typography.bodySmall)
                    Text("Original page: "+item.evidence.sourceUrl,style=MaterialTheme.typography.bodySmall)
                    Text(item.evidence.credit,style=MaterialTheme.typography.bodySmall)
                    SaveReferenceButton(item.asReference())
                    Text("Review the original item via Openverse before reuse. If you have rights, save the original separately, then use Library > Image to video. No automatic import or commercial clearance.",style=MaterialTheme.typography.labelSmall)
                    OutlinedButton(onClick={
                        val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Image attribution",item.evidence.credit+"\n"+item.evidence.sourceUrl+"\n"+item.evidence.licenseUrl))
                        copied=true
                    },modifier=Modifier.fillMaxWidth()){Text(if(copied)"Attribution copied" else "Copy attribution")}
                }
            },confirmButton={TextButton(onClick={open(item)}){Text("Open Openverse")}},
            dismissButton={TextButton(onClick={selected=null}){Text("Close")}})
    }
}
@Composable
private fun OpenverseThumb(item:OpenverseImage,loader:ImageLoader,modifier:Modifier){
    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant,modifier=modifier){
        Box(contentAlignment=Alignment.Center){
            var failed by remember(item.thumbnail){mutableStateOf(false)}
            Text(if(failed || item.thumbnail.isBlank())"Preview unavailable" else "Image preview",style=MaterialTheme.typography.labelSmall)
            if(item.thumbnail.isNotBlank()) AsyncImage(model=ImageRequest.Builder(LocalContext.current).data(item.thumbnail).size(480).crossfade(false).build(),
                imageLoader=loader,contentDescription=item.title,modifier=Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium),contentScale=ContentScale.Crop,
                onError={failed=true},onSuccess={failed=false})
        }
    }
}
