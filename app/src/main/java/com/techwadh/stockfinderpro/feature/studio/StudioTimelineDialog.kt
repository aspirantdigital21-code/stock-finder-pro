package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    Dialog(onDismissRequest={if(!busy)onClose()},properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnClickOutside=false,dismissOnBackPress=!busy)){
        Surface(Modifier.fillMaxSize().padding(8.dp),shape=MaterialTheme.shapes.large){
            Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Scene timeline",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    TextButton(enabled=!busy,onClick=onClose){Text("Done")}
                }
                Text("${entries.size} scenes · ${StudioTimeline.seconds(entries.lastOrNull()?.endMs ?: 0)}s · $ready timing-ready",style=MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    entries.forEach{e->AssistChip(onClick={if(!busy)editIndex=e.index},label={Text("${e.index+1} · ${e.scene.seconds}s")},enabled=!busy)}
                }
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(notice.ifBlank{"Provider duration is estimated. Render checks actual local files."},Modifier.weight(1f),style=MaterialTheme.typography.labelSmall)
                    if(busy)TextButton(onClick=onCancel){Text("Cancel")}else TextButton(onClick=onRefresh,enabled=entries.isNotEmpty()){Text("Check duration")}
                }
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    items(entries){e->
                        val scene=e.scene
                        val status=StudioTimeline.status(scene)
                        Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant){
                            Column(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp)){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f)){
                                        Text("Scene ${e.index+1} · ${StudioTimeline.seconds(e.startMs)}–${StudioTimeline.seconds(e.endMs)}s",style=MaterialTheme.typography.titleSmall)
                                        Text(scene.text,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(enabled=!busy&&e.index>0,onClick={onMove(e.index,-1)},contentPadding=PaddingValues(4.dp)){Text("↑")}
                                    TextButton(enabled=!busy&&e.index<entries.lastIndex,onClick={onMove(e.index,1)},contentPadding=PaddingValues(4.dp)){Text("↓")}
                                }
                                scene.clip?.let{c->
                                    Text(c.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)
                                    Text("Source ${StudioTimeline.seconds(scene.sourceStartMs)}–${StudioTimeline.seconds(scene.sourceStartMs+scene.seconds*1000L)}s",style=MaterialTheme.typography.bodySmall)
                                }
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Text(status.label,Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,color=if(status==StudioTimeline.Status.READY)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                    TextButton(enabled=!busy,onClick={editIndex=e.index}){Text("Timing")}
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    OutlinedButton(enabled=!busy&&entries.isNotEmpty(),onClick=onJson,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("JSON")}
                    OutlinedButton(enabled=!busy&&entries.any{it.scene.text.isNotBlank()},onClick=onSrt,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("SRT")}
                    Button(enabled=!busy&&entries.isNotEmpty()&&entries.all{it.scene.clip!=null},onClick=onRender,modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Render")}
                }
            }
        }
    }
    editIndex?.let{index->project.scenes.getOrNull(index)?.let{scene->
        key(index,scene.sourceStartMs,scene.seconds,scene.clip?.key){
            var start by remember{mutableStateOf(StudioTimeline.seconds(scene.sourceStartMs))}
            var length by remember{mutableStateOf(scene.seconds.toString())}
            val parsedStart=if(scene.clip==null)0L else StudioTimeline.parseStart(start)
            val parsedLength=length.toIntOrNull()?.takeIf{it in 1..300}
            val candidate=if(parsedStart!=null&&parsedLength!=null)scene.copy(sourceStartMs=parsedStart,seconds=parsedLength) else null
            val valid=candidate!=null&&StudioTimeline.status(candidate)!=StudioTimeline.Status.SHORT
            AlertDialog(onDismissRequest={editIndex=null},title={Text("Scene ${index+1} timing")},text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(length,{length=it.take(3)},label={Text("Scene duration (seconds)")},singleLine=true)
                    if(scene.clip!=null)OutlinedTextField(start,{start=it.take(12)},label={Text("Source start (seconds)")},singleLine=true)
                    scene.clip?.durationMs?.let{Text("Source duration: ${StudioTimeline.seconds(it)}s",style=MaterialTheme.typography.bodySmall)}
                    Text(candidate?.let{StudioTimeline.status(it).label} ?: "Enter valid seconds.",style=MaterialTheme.typography.bodySmall)
                }
            },confirmButton={TextButton(enabled=valid,onClick={if(parsedStart!=null&&parsedLength!=null){onTiming(index,parsedStart,parsedLength);editIndex=null}}){Text("Apply")}},
                dismissButton={TextButton(onClick={editIndex=null}){Text("Cancel")}})
        }
    }}
}
