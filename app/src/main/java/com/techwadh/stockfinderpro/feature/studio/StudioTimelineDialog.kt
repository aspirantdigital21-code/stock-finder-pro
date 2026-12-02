package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun StudioTimelineDialog(project:StudioProject,onClose:()->Unit,onMove:(Int,Int)->Unit,
    onTiming:(Int,Long,Int)->Unit,onJson:()->Unit,onSrt:()->Unit,
    busy:Boolean,notice:String,onRefresh:()->Unit,onCancel:()->Unit,onRender:()->Unit) {
    val entries=StudioTimeline.entries(project)
    val ready=project.scenes.count{StudioTimeline.status(it)==StudioTimeline.Status.READY}
    var editIndex by remember{mutableStateOf<Int?>(null)}
    val index=editIndex
    val editing=index?.let{project.scenes.getOrNull(it)}
    if(index!=null&&editing!=null){
        key(index,editing.sourceStartMs,editing.seconds,editing.clip?.key){
            var start by remember{mutableStateOf(StudioTimeline.seconds(editing.sourceStartMs))}
            var length by remember{mutableStateOf(editing.seconds.toString())}
            val parsedStart=if(editing.clip==null)0L else StudioTimeline.parseStart(start)
            val parsedLength=length.toIntOrNull()?.takeIf{it in 1..300}
            val candidate=if(parsedStart!=null&&parsedLength!=null)editing.copy(sourceStartMs=parsedStart,seconds=parsedLength) else null
            val valid=candidate!=null&&StudioTimeline.status(candidate)!=StudioTimeline.Status.SHORT
            StudioPanel("Scene "+(index+1)+" · timing","Cancel",{editIndex=null}){
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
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
                    Text("Only this source range is needed for the storyboard.",style=MaterialTheme.typography.bodySmall)
                }
                Button(enabled=valid,onClick={if(parsedStart!=null&&parsedLength!=null){onTiming(index,parsedStart,parsedLength);editIndex=null}},modifier=Modifier.fillMaxWidth()){Text("Apply timing")}
            }
        }
    }else StudioPanel("Scene timeline","Done",onClose,!busy){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(entries.size.toString()+" scenes · "+StudioTimeline.seconds(entries.lastOrNull()?.endMs?:0)+"s · "+ready+" timing-ready",
                Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            if(busy)TextButton(onClick=onCancel){Text("Cancel")}else TextButton(onClick=onRefresh,enabled=entries.isNotEmpty()){Text("Check duration")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(notice.isNotBlank())Text(notice,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            entries.forEach{e->AssistChip(onClick={editIndex=e.index},label={Text((e.index+1).toString()+" · "+e.scene.seconds+"s")},enabled=!busy)}
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
            items(entries){e->
                val scene=e.scene
                val status=StudioTimeline.status(scene)
                Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant){
                    Column(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=4.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){
                                Text("Scene "+(e.index+1)+" · "+StudioTimeline.seconds(e.startMs)+"–"+StudioTimeline.seconds(e.endMs)+"s",style=MaterialTheme.typography.titleSmall)
                                Text(scene.text,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                            }
                            TextButton(enabled=!busy&&e.index>0,onClick={onMove(e.index,-1)},contentPadding=PaddingValues(4.dp)){Text("↑")}
                            TextButton(enabled=!busy&&e.index<entries.lastIndex,onClick={onMove(e.index,1)},contentPadding=PaddingValues(4.dp)){Text("↓")}
                        }
                        scene.clip?.let{c->
                            Text(c.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)
                            Text("Source IN "+StudioTimeline.seconds(scene.sourceStartMs)+"s · OUT "+StudioTimeline.seconds(scene.sourceStartMs+scene.seconds*1000L)+"s",style=MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(status.label,Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,color=if(status==StudioTimeline.Status.READY)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            TextButton(enabled=!busy,onClick={editIndex=e.index}){Text("Timing")}
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            OutlinedButton(enabled=!busy&&entries.isNotEmpty(),onClick=onJson,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("JSON")}
            OutlinedButton(enabled=!busy&&entries.any{it.scene.text.isNotBlank()},onClick=onSrt,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("SRT")}
            Button(enabled=!busy&&entries.isNotEmpty()&&entries.all{it.scene.clip!=null},onClick=onRender,modifier=Modifier.weight(2f),contentPadding=PaddingValues(4.dp)){Text("Prepare / render",maxLines=1)}
        }
    }
}
