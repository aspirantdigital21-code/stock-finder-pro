package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun CreativeSettingsBar(changed:Boolean,enabled:Boolean,onSave:()->Unit,onReset:()->Unit){
    var confirm by remember{mutableStateOf(false)}
    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceContainerLow){
    Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
        Column(Modifier.weight(1f)){
            Text("Project settings",style=MaterialTheme.typography.labelMedium)
            Text(if(changed)"Unsaved changes" else "Matches project",style=MaterialTheme.typography.labelSmall,
                color=if(changed)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(enabled=enabled&&changed,onClick=onSave,contentPadding=PaddingValues(horizontal=8.dp)){Text("Save")}
        TextButton(enabled=enabled,onClick={confirm=true},contentPadding=PaddingValues(horizontal=8.dp)){Text("Reset")}
    }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Reset creative settings?")},
        text={Text("Restores default export, audio mix, effects and text settings for this project. Attached audio, scenes and downloaded media will not be removed.")},
        confirmButton={TextButton(onClick={confirm=false;onReset()}){Text("Reset settings")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
}
