package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.Provider
import kotlin.math.roundToInt

@Composable
internal fun TimelineFilmstrip(entries:List<StudioTimeline.Entry>,selected:Int,enabled:Boolean,
    loader:ImageLoader,onSelect:(Int)->Unit,onReorder:(Int,Int)->Unit){
    val scroll=rememberScrollState()
    val pitch=with(LocalDensity.current){(TimelineLayoutPolicy.TILE_DP+TimelineLayoutPolicy.GAP_DP).dp.toPx()}
    val currentReorder by rememberUpdatedState(onReorder)
    val currentSelect by rememberUpdatedState(onSelect)
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("Scene track",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
        Text("Hold ≡ to reorder",style=MaterialTheme.typography.labelSmall)
    }
    LaunchedEffect(selected,pitch,entries.size){
        if(selected in entries.indices){
            val left=(selected*pitch).roundToInt()
            val right=left+pitch.roundToInt()
            val viewport=scroll.viewportSize
            if(viewport>0){
                if(left<scroll.value)scroll.animateScrollTo(left.coerceAtMost(scroll.maxValue))
                else if(right>scroll.value+viewport)scroll.animateScrollTo((right-viewport).coerceIn(0,scroll.maxValue))
            }
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(TimelineLayoutPolicy.GAP_DP.dp)){
        entries.forEach{entry->
            key(entry.index,entry.scene){
                var offset by remember{mutableFloatStateOf(0f)}
                var dragging by remember{mutableStateOf(false)}
                val target=TimelineLayoutPolicy.dropIndex(entry.index,offset,pitch,entries.size)
                Column(Modifier.width(TimelineLayoutPolicy.TILE_DP.dp).zIndex(if(dragging)1f else 0f)
                    .offset{IntOffset(offset.roundToInt(),0)}) {
                    Text(StudioTimeline.seconds(entry.startMs)+"s",style=MaterialTheme.typography.labelSmall)
                    Surface(shape=MaterialTheme.shapes.medium,
                        color=if(selected==entry.index)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border=BorderStroke(if(selected==entry.index||dragging)2.dp else 1.dp,
                            if(selected==entry.index||dragging)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)){
                        Column(Modifier.fillMaxWidth()){
                            Box(Modifier.fillMaxWidth().height(62.dp).clickable(enabled=enabled){currentSelect(entry.index)},contentAlignment=Alignment.Center){
                                if(entry.scene.image!=null)StudioStillThumbnail(entry.scene.image,loader,Modifier.fillMaxSize())
                                else TimelineThumbnail(entry.scene.clip,loader,Modifier.fillMaxSize())
                            }
                            Row(Modifier.fillMaxWidth().padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically){
                                Text(if(dragging)"→ "+(target+1) else "#"+(entry.index+1)+" · "+entry.scene.seconds+"s",Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,maxLines=1)
                                Box(Modifier.size(44.dp).semantics{contentDescription="Drag scene "+(entry.index+1)}
                                    .then(if(enabled)Modifier.pointerInput(entry.index,entries.size,pitch){
                                        detectDragGesturesAfterLongPress(
                                            onDragStart={offset=0f;dragging=true},
                                            onDragCancel={offset=0f;dragging=false},
                                            onDragEnd={
                                                val drop=TimelineLayoutPolicy.dropIndex(entry.index,offset,pitch,entries.size)
                                                offset=0f;dragging=false
                                                if(drop!=entry.index)currentReorder(entry.index,drop) else currentSelect(entry.index)
                                            }
                                        ){change,amount->
                                            change.consume()
                                            offset=(offset+amount.x).coerceIn(-entry.index*pitch,(entries.lastIndex-entry.index)*pitch)
                                        }
                                    }else Modifier),contentAlignment=Alignment.Center){
                                    Text("≡",style=MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
internal fun TimelineThumbnail(clip:StudioClip?,loader:ImageLoader,modifier:Modifier=Modifier){
    val context=LocalContext.current
    val url=remember(clip){clip?.let{c->Provider.entries.firstOrNull{c.key.startsWith(it.name+":")}?.let{p->c.thumbnail?.let{SearchPolicy.thumbnailUrl(it,p)}}}}
    Box(modifier.clip(MaterialTheme.shapes.small),contentAlignment=Alignment.Center){
        Text(if(clip==null)"No clip" else "Scene",style=MaterialTheme.typography.labelSmall)
        if(url!=null)AsyncImage(model=remember(context,url){ImageRequest.Builder(context).data(url).crossfade(false).build()},
            imageLoader=loader,contentDescription=clip?.title,contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize())
    }
}
