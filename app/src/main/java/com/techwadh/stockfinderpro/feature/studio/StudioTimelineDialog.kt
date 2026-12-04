package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader

@Composable
fun StudioTimelineDialog(project:StudioProject,loader:ImageLoader,onClose:()->Unit,onReorder:(Int,Int)->Unit,onOpenClip:(Int,Boolean)->Unit,
    onTiming:(Int,Long,Int)->Unit,onJson:()->Unit,onSrt:()->Unit,
    busy:Boolean,notice:String,onRefresh:()->Unit,onCancel:()->Unit,onRender:()->Unit) {
    val entries=remember(project){StudioTimeline.entries(project)}
    var selection by remember{mutableIntStateOf(0)}
    var playback by remember{mutableIntStateOf(0)} // 0=edit, 1=full timeline, 2=selected scene
    val selected=selection.coerceIn(0,entries.lastIndex.coerceAtLeast(0))
    fun reorder(from:Int,to:Int){playback=0;selection=to;onReorder(from,to)}
    val ready=project.scenes.count{StudioTimeline.status(it)==StudioTimeline.Status.READY}
    var editIndex by remember{mutableStateOf<Int?>(null)}
    val index=editIndex
    val editing=index?.let{project.scenes.getOrNull(it)}
    if(index!=null&&editing!=null){
        key(index,editing.sourceStartMs,editing.seconds,editing.clip?.key){
            var start by remember{mutableStateOf(StudioTimeline.seconds(editing.sourceStartMs))}
            var length by remember{mutableStateOf(editing.seconds.toString())}
            val parsedStart=if(editing.clip==null)0L else StudioTimeline.parseStart(start)
            val parsedLength=length.toIntOrNull()?.takeIf{it in 1..(if(editing.image!=null)StudioImagePolicy.MAX_SECONDS else 300)}
            val candidate=if(parsedStart!=null&&parsedLength!=null)editing.copy(sourceStartMs=parsedStart,seconds=parsedLength) else null
            val valid=candidate!=null&&StudioTimeline.status(candidate)!=StudioTimeline.Status.SHORT
            StudioPanel("Scene "+(index+1)+" · timing","Cancel",{editIndex=null}){
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    editing.clip?.let{TimelineThumbnail(it,loader,Modifier.fillMaxWidth().height(120.dp))}
                    editing.image?.let{StudioStillThumbnail(it,loader,Modifier.fillMaxWidth().height(120.dp));Text("Still duration · 1–30 seconds")}
                    Text(editing.text,style=MaterialTheme.typography.bodyMedium)
                    editing.clip?.let{Text(it.title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)}
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedTextField(length,{length=it.take(3)},label={Text("Length (s)")},singleLine=true,modifier=Modifier.weight(1f))
                        if(editing.clip!=null)OutlinedTextField(start,{start=it.take(12)},label={Text("Source IN (s)")},singleLine=true,modifier=Modifier.weight(1f))
                    }
                    val total=editing.clip?.durationMs
                    if(total!=null){
                        Text("Source duration: "+StudioTimeline.seconds(total)+"s",style=MaterialTheme.typography.bodySmall)
                        val maximum=(total-(parsedLength?:editing.seconds)*1000L).coerceAtLeast(0L)
                        if(maximum>0){
                            Slider(value=(parsedStart?:0L).coerceIn(0L,maximum).toFloat(),onValueChange={start=StudioTimeline.seconds(it.toLong())},valueRange=0f..maximum.toFloat())
                        }
                    }
                    if(parsedStart!=null&&parsedLength!=null){
                        Text("IN "+StudioTimeline.seconds(parsedStart)+"s  ·  OUT "+StudioTimeline.seconds(parsedStart+parsedLength*1000L)+"s",style=MaterialTheme.typography.titleSmall)
                    }
                    Text(candidate?.let{StudioTimeline.status(it).label}?:"Enter valid seconds.",color=if(valid)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    Text("Only this source range is needed for the storyboard. Scene length uses whole seconds; source IN supports milliseconds.",style=MaterialTheme.typography.bodySmall)
                }
                Button(enabled=valid,onClick={if(parsedStart!=null&&parsedLength!=null){onTiming(index,parsedStart,parsedLength);editIndex=null}},modifier=Modifier.fillMaxWidth()){Text("Apply timing")}
            }
        }
    }else StudioPanel("Scene timeline","Done",onClose,!busy){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f)){TimelineSummary(entries.size,entries.lastOrNull()?.endMs?:0L,ready)}
            if(busy)TextButton(onClick=onCancel,contentPadding=PaddingValues(4.dp)){Text("Cancel")}else TextButton(onClick=onRefresh,enabled=entries.isNotEmpty(),contentPadding=PaddingValues(4.dp)){Text("Check",maxLines=1)}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(notice.isNotBlank())Text(notice,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)
        TimelineFilmstrip(entries,selected,!busy,loader,onSelect={selection=it;playback=0},onReorder={from,to->reorder(from,to)})
        if(entries.isNotEmpty()){
            val e=entries[selected]
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=!busy&&!StudioImagePolicy.hasImages(project),onClick={playback=if(playback==1)0 else 1},modifier=Modifier.weight(1f),contentPadding=PaddingValues(6.dp)){Text(if(playback==1)"Close preview" else "Play timeline",maxLines=1)}
                OutlinedButton(enabled=!busy&&e.scene.clip!=null,onClick={playback=if(playback==2)0 else 2},modifier=Modifier.weight(1f),contentPadding=PaddingValues(6.dp)){Text(if(playback==2)"Close preview" else "Play scene",maxLines=1)}
            }
            if(StudioImagePolicy.hasImages(project))Text("For mixed timeline playback, use Prepare / render → Combined preview.",style=MaterialTheme.typography.labelSmall)
            if(playback!=0)key(playback,project,selected){
                TimelinePlayback(project,selected,playback==2,Modifier.weight(1f).fillMaxWidth())
            }else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                val scene=e.scene
                val status=StudioTimeline.status(scene)
                ElevatedCard(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text("Scene "+(selected+1)+" · "+StudioTimeline.seconds(e.startMs)+"–"+StudioTimeline.seconds(e.endMs)+"s",style=MaterialTheme.typography.titleMedium)
                        if(scene.clip!=null)TimelineThumbnail(scene.clip,loader,Modifier.fillMaxWidth().height(104.dp))
                        scene.image?.let{StudioStillThumbnail(it,loader,Modifier.fillMaxWidth().height(104.dp));Text(it.title+" · still image",style=MaterialTheme.typography.bodySmall)}
                        Text(scene.text,maxLines=4,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
                        scene.clip?.let{c->
                            Text(c.title,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                            Text(c.provider+" · Source "+StudioTimeline.seconds(scene.sourceStartMs)+"–"+StudioTimeline.seconds(scene.sourceStartMs+scene.seconds*1000L)+"s",style=MaterialTheme.typography.labelMedium)
                        }
                        Text(status.label,style=MaterialTheme.typography.labelSmall,color=if(status==StudioTimeline.Status.READY)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Button(enabled=!busy,onClick={editIndex=selected},modifier=Modifier.weight(1f),contentPadding=PaddingValues(6.dp)){Text("Timing")}
                            OutlinedButton(enabled=!busy&&scene.clip!=null,onClick={onOpenClip(selected,true)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(6.dp)){Text("Visual trim")}
                        }
                        if(scene.clip!=null)TextButton(enabled=!busy,onClick={onOpenClip(selected,false)},modifier=Modifier.fillMaxWidth()){Text("Open clip · online preview")}
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            OutlinedButton(enabled=!busy&&selected>0,onClick={reorder(selected,selected-1)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(6.dp)){Text("← Move left")}
                            OutlinedButton(enabled=!busy&&selected<entries.lastIndex,onClick={reorder(selected,selected+1)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(6.dp)){Text("Move right →")}
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    TextButton(enabled=!busy&&selected>0,onClick={selection=selected-1}){Text("Previous")}
                    Text((selected+1).toString()+" / "+entries.size,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                    TextButton(enabled=!busy&&selected<entries.lastIndex,onClick={selection=selected+1}){Text("Next")}
                }
            }
        }else Spacer(Modifier.weight(1f))
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            OutlinedButton(enabled=!busy&&entries.isNotEmpty(),onClick=onJson,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("JSON")}
            OutlinedButton(enabled=!busy&&entries.any{it.scene.text.isNotBlank()},onClick=onSrt,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("SRT")}
            Button(enabled=!busy&&entries.isNotEmpty()&&entries.all{StudioImagePolicy.selected(it.scene)},onClick=onRender,modifier=Modifier.weight(2f),contentPadding=PaddingValues(4.dp)){Text("Prepare / render",maxLines=2)}
        }
    }
}
