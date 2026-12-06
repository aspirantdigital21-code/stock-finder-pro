package com.techwadh.stockfinderpro.feature.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.DestinationGlyph
import com.techwadh.stockfinderpro.core.designsystem.PremiumTokens

@Composable
internal fun WorkspaceHeader(selected:Destination,compact:Boolean){
    Surface(color=MaterialTheme.colorScheme.background){
        Column {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top+WindowInsetsSides.Horizontal))
                .padding(horizontal=PremiumTokens.pageGutter,vertical=if(compact)4.dp else 10.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.primaryContainer,
                    modifier=Modifier.size(if(compact)36.dp else 44.dp)){
                    Box(contentAlignment=Alignment.Center){
                        DestinationGlyph(selected,MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(if(compact)0.dp else 2.dp)){
                    if(!compact)Text("TECHWADH MEDIA",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,maxLines=1)
                    Text(if(selected==Destination.EXPLORE)"StockFinder Pro" else selected.label,
                        style=if(compact)MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                        color=MaterialTheme.colorScheme.onBackground,maxLines=if(compact)1 else 2,overflow=TextOverflow.Ellipsis)
                    if(!compact)Text(selected.subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
                if(!compact)Surface(shape=RoundedCornerShape(50),color=MaterialTheme.colorScheme.surfaceContainer,
                    border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
                    Text("v"+BuildConfig.VERSION_NAME,Modifier.padding(horizontal=8.dp,vertical=5.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,fontWeight=FontWeight.Medium)
                }
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
internal fun WorkspaceBottomNav(selected:Destination,compact:Boolean,onSelect:(Destination)->Unit){
    Surface(color=MaterialTheme.colorScheme.surface,shadowElevation=0.dp){
        Column{
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.Horizontal))
                .padding(horizontal=4.dp,vertical=4.dp).selectableGroup(),verticalAlignment=Alignment.CenterVertically){
                Destination.entries.forEach{destination->
                    val active=selected==destination
                    Column(Modifier.weight(1f).heightIn(min=if(compact)48.dp else 60.dp)
                        .selectable(active,role=Role.Tab,onClick={onSelect(destination)}),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp,Alignment.CenterVertically)){
                        Surface(shape=RoundedCornerShape(50),color=if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface){
                            Box(Modifier.widthIn(max=56.dp).fillMaxWidth(.85f).height(if(compact)28.dp else 32.dp),contentAlignment=Alignment.Center){
                                DestinationGlyph(destination,if(active)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(destination.label,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis,
                            textAlign=TextAlign.Center,fontWeight=if(active)FontWeight.Medium else FontWeight.Normal,
                            color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
