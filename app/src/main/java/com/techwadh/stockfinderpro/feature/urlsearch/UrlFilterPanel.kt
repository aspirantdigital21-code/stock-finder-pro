package com.techwadh.stockfinderpro.feature.urlsearch

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.feature.library.LocalFilterPreset
import com.techwadh.stockfinderpro.feature.library.LocalFilterSettings
import kotlin.math.roundToInt

@Composable
internal fun UrlFilterPanel(settings:LocalFilterSettings,enabled:Boolean,onChange:(LocalFilterSettings)->Unit){
    Text("Color studio",style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
    Text("Choose a look, then fine-tune each adjustment. Effects are baked into the exported video.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    LocalFilterPreset.entries.chunked(3).forEach{group->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            group.forEach{preset->
                FilterChip(selected=settings==preset.settings,onClick={onChange(preset.settings)},label={Text(preset.label)},enabled=enabled,modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium,colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
            }
        }
    }
    FilterAdjustment("Brightness",settings.brightness,-50..50,enabled){onChange(settings.copy(brightness=it))}
    FilterAdjustment("Contrast",settings.contrast,-50..50,enabled){onChange(settings.copy(contrast=it))}
    FilterAdjustment("Saturation",settings.saturation,-100..100,enabled){onChange(settings.copy(saturation=it))}
    OutlinedButton(enabled=enabled&&settings.active,onClick={onChange(LocalFilterSettings())},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text("Reset all filters")}
}
@Composable
private fun FilterAdjustment(label:String,value:Int,range:IntRange,enabled:Boolean,onChange:(Int)->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
        Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurface)
        Text(if(value>0)"+$value" else value.toString(),style=MaterialTheme.typography.labelMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
    }
    Slider(value=value.toFloat(),onValueChange={onChange(it.roundToInt().coerceIn(range))},valueRange=range.first.toFloat()..range.last.toFloat(),enabled=enabled,colors=SliderDefaults.colors(thumbColor=MaterialTheme.colorScheme.primary,activeTrackColor=MaterialTheme.colorScheme.primary,inactiveTrackColor=MaterialTheme.colorScheme.surfaceVariant))
}
