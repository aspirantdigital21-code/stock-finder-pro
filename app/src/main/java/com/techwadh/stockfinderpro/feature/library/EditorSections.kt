package com.techwadh.stockfinderpro.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Fixed, compact editor navigation. Each page retains the parent's editing state. */
@Composable
internal fun EditorSections(labels:List<String>,selected:Int,enabled:Boolean,onSelect:(Int)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact=maxWidth<330.dp||androidx.compose.ui.platform.LocalDensity.current.fontScale>1.2f
        Row(if(compact)Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { index,label ->
                FilterChip(selected==index,{onSelect(index)},{Text(label,maxLines=1,style=MaterialTheme.typography.labelSmall)},
                    modifier=if(compact)Modifier.widthIn(min=64.dp) else Modifier.weight(1f),enabled=enabled,
                    colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
            }
        }
    }
}
