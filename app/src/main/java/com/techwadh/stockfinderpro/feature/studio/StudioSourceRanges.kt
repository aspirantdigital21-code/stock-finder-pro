package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun StudioSourceRanges(project:StudioProject,local:RenderInputs.Plan?,prepared:Map<Int,PreparedScene>,
    failures:Map<Int,String>,active:Int,progress:Int?,bytes:Long){
            Text("Source ranges",style=MaterialTheme.typography.titleSmall)
            project.scenes.forEachIndexed{i,scene->
                val item=prepared[i]
                val status=when{
                    local?.byScene?.containsKey(i)==true->"Local copy ready · reuse"
                    item!=null->{
                        val length=item.segment.endMs-item.segment.startMs
                        val delta=length-scene.seconds*1000L
                        "Segment ready · "+(item.bytesRead/1048576.0).let{String.format(java.util.Locale.ROOT,"%.1f",it)}+" MiB read"+
                            if(kotlin.math.abs(delta)>150L)" · "+StudioTimeline.seconds(length)+"s prepared (small timing difference)" else ""
                    }
                    active==i->"Preparing · "+(progress?.let{it.toString()+"%"}?:"connecting")+" · "+(bytes/1024)+" KiB read"
                    failures.containsKey(i)->failures[i].orEmpty()
                    scene.image!=null->"Vault image missing or not verified"
                    scene.clip==null->"Select media"
                    else->"Needs selected range"
                }
                Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant){
                    Column(Modifier.fillMaxWidth().padding(8.dp)){
                        Text("Scene "+(i+1)+" · "+StudioTimeline.seconds(scene.sourceStartMs)+"–"+StudioTimeline.seconds(scene.sourceStartMs+scene.seconds*1000L)+"s",style=MaterialTheme.typography.titleSmall)
                        scene.image?.let{Text(it.title+" · still image",maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)}
                        scene.clip?.let{Text(it.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)}
                        Text(status,style=MaterialTheme.typography.bodySmall,color=if(failures.containsKey(i))MaterialTheme.colorScheme.error else if(item!=null||local?.byScene?.containsKey(i)==true)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
