package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal enum class RenderSection(val label:String){ RANGES("Ranges"), VOICE("Voiceover"), MIX("Audio mixer"), EFFECTS("Effects"), TEXT("Text"), PREVIEW("Preview") }
@Composable
internal fun RenderSectionNav(section:RenderSection,enabled:Boolean,onSelect:(RenderSection)->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        RenderSection.entries.forEach{item->
            FilterChip(selected=section==item,onClick={onSelect(item)},label={Text(item.label,style=MaterialTheme.typography.labelMedium,maxLines=1)},enabled=enabled)
        }
    }
}
