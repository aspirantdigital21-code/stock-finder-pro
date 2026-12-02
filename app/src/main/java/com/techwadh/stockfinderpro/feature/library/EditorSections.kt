package com.techwadh.stockfinderpro.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Fixed, compact editor navigation. Each page retains the parent's editing state. */
@Composable
internal fun EditorSections(labels:List<String>,selected:Int,enabled:Boolean,onSelect:(Int)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { index,label ->
            FilterChip(selected==index,{onSelect(index)},{Text(label,maxLines=1,style=MaterialTheme.typography.labelSmall)},
                modifier=Modifier.weight(1f),enabled=enabled)
        }
    }
}
