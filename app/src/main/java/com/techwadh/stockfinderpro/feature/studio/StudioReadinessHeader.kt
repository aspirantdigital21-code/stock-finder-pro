package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.PremiumLayoutPolicy

@Composable
internal fun StudioReadinessHeader(ready:Int,count:Int,profile:String,enabled:Boolean,optionsVisible:Boolean,
    onRecheck:()->Unit,onSettings:()->Unit){
    Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.medium){
        Column(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=5.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("SOURCE READINESS",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$ready / $count scenes",style=MaterialTheme.typography.titleMedium,
                        color=if(count>0&&ready==count)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
                TextButton(enabled=enabled,onClick=onRecheck,contentPadding=PaddingValues(horizontal=8.dp)){Text("Recheck")}
            }
            LinearProgressIndicator(progress={PremiumLayoutPolicy.fraction(ready,count)},modifier=Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(profile,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                TextButton(enabled=enabled,onClick=onSettings,contentPadding=PaddingValues(horizontal=8.dp)){
                    Text(if(optionsVisible)"Hide settings" else "Settings",maxLines=1)
                }
            }
        }
    }
}

@Composable
internal fun TimelineSummary(sceneCount:Int,durationMs:Long,ready:Int){
    Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=MaterialTheme.shapes.medium){
        Row(Modifier.padding(horizontal=10.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)){
            Column{Text("SCENES",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(sceneCount.toString(),style=MaterialTheme.typography.titleMedium)}
            Column{Text("DURATION",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(StudioTimeline.seconds(durationMs)+"s",style=MaterialTheme.typography.titleMedium)}
            Column{Text("TIMING READY",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text("$ready/$sceneCount",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)}
        }
    }
}
