package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.techwadh.stockfinderpro.feature.library.InlineEditPreview
import java.io.File

/** Local rendered preview with no fabricated provider identity. */
@Composable
internal fun StudioRenderedLocalPlayer(file:File,info:RenderInputs.Probe,title:String,onClose:()->Unit){
    StudioPanel(title,"Close",onClose){
        InlineEditPreview(file,0L,info.durationMs,info.width,info.height,false,0,false,false,
            rendered=true,modifier=Modifier.weight(1f).fillMaxWidth())
    }
}
