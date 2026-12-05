package com.techwadh.stockfinderpro.feature.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalConfiguration
import com.techwadh.stockfinderpro.core.designsystem.PremiumLayoutPolicy

/** Root-hosted panel: uses the real activity bounds, not a platform dialog window. */
class StudioOverlayHost {
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
}

// Only a retained, non-selected Search panel disables its back callback.
internal val LocalPanelBackEnabled = staticCompositionLocalOf { true }

@Composable
internal fun StudioPanel(title:String,backLabel:String,onBack:()->Unit,canClose:Boolean=true,
    content:@Composable ColumnScope.()->Unit) {
    BackHandler(enabled = LocalPanelBackEnabled.current) { if(canClose)onBack() }
    val compact=PremiumLayoutPolicy.compactHeight(LocalConfiguration.current.screenHeightDp)
    Surface(Modifier.fillMaxSize().zIndex(9f),color=Color.Black.copy(alpha=0.58f)){
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(if(compact)2.dp else 6.dp),
            contentAlignment=Alignment.Center){
            Surface(Modifier.widthIn(max=1000.dp).fillMaxWidth().fillMaxHeight(),
                shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface){
                Column(Modifier.fillMaxSize().padding(horizontal=if(compact)8.dp else 12.dp,vertical=if(compact)3.dp else 8.dp),
                    verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(title,Modifier.weight(1f),style=if(compact)MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        TextButton(enabled=canClose,onClick=onBack){Text(backLabel)}
                    }
                    HorizontalDivider()
                    content()
                }
            }
        }
    }
}
