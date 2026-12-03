package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.PremiumLayoutPolicy

internal enum class RenderSection(val label:String,val short:String){ RANGES("Ranges","Ranges"), VOICE("Voiceover","Voice"), MIX("Audio mixer","Mixer"), EFFECTS("Effects","Effects"), TEXT("Text","Text"), PREVIEW("Preview","Preview") }
@Composable
internal fun RenderSectionNav(section:RenderSection,enabled:Boolean,onSelect:(RenderSection)->Unit){
    val scroll=rememberScrollState()
    val pitch=with(LocalDensity.current){84.dp.roundToPx()}
    val gap=with(LocalDensity.current){4.dp.roundToPx()}
    val viewport=scroll.viewportSize
    LaunchedEffect(section,pitch,gap,viewport,scroll.maxValue){
        val start=section.ordinal*(pitch+gap)
        val target=PremiumLayoutPolicy.selectedScroll(scroll.value,viewport,start,start+pitch,scroll.maxValue)
        if(target!=scroll.value)scroll.animateScrollTo(target)
    }
    Surface(color=MaterialTheme.colorScheme.surfaceContainerLow,shape=MaterialTheme.shapes.medium){
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll).selectableGroup(),
            horizontalArrangement=Arrangement.spacedBy(4.dp)){
            RenderSection.entries.forEach{item->
                val active=section==item
                Surface(modifier=Modifier.width(84.dp).heightIn(min=48.dp)
                    .selectable(selected=active,enabled=enabled,role=Role.Tab,onClick={onSelect(item)}),
                    shape=MaterialTheme.shapes.medium,
                    color=if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border=if(active)BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha=.45f))else null){
                    Box(Modifier.padding(horizontal=4.dp,vertical=8.dp),contentAlignment=Alignment.Center){
                        Text(item.label,style=MaterialTheme.typography.labelMedium,maxLines=2,overflow=TextOverflow.Ellipsis,
                            color=if(!enabled)MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.65f) else if(active)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
