package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun VideoEffectsPanel(settings:VisualEffectSettings,enabled:Boolean,lengths:List<Long>,mute:Boolean,edge:Int,onChange:(VisualEffectSettings)->Unit){
    Text("Transitions & effects",style=MaterialTheme.typography.titleLarge)
    Text("Apply a consistent look to the storyboard. Source files stay unchanged.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Scene transitions",style=MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                SceneTransition.entries.forEach{mode->
                    FilterChip(selected=settings.transition==mode,onClick={onChange(settings.copy(transition=mode))},
                        label={Text(mode.label,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(if(mode==SceneTransition.CUT)1f else 2f),enabled=enabled)
                }
            }
            if(settings.transition==SceneTransition.DIP_BLACK){
                Row(Modifier.fillMaxWidth().height(24.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    val shades=listOf(1f,.7f,.35f,0f,.35f,.7f,1f)
                    shades.forEach{g->Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF50B59C).copy(red=.31f*g,green=.71f*g,blue=.61f*g),RoundedCornerShape(3.dp)))}
                }
                Text("Dip to black at each cut · no overlapping clips or timeline shortening.",style=MaterialTheme.typography.labelSmall)
            }
            if(settings.transition==SceneTransition.DISSOLVE){
                val plan=if(lengths.size>1)runCatching{CrossDissolvePolicy.plan(lengths,settings.fadeMs)}.getOrNull() else null
                if(plan!=null)Text("Moving clips blend · "+StudioTimeline.seconds(lengths.sum())+"s → "+StudioTimeline.seconds(plan.totalMs)+"s planned",style=MaterialTheme.typography.bodyMedium)
                Text("Captions follow effective scene timing. Narration/music start at zero and are clipped to the shorter timeline. Original audio must be muted.",style=MaterialTheme.typography.labelSmall)
                CrossDissolvePolicy.blocker(settings,lengths.size,mute,edge)?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall)}
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Fade in at start",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                Switch(settings.intro,{onChange(settings.copy(intro=it))},enabled=enabled)
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Fade out at end",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                Switch(settings.outro,{onChange(settings.copy(outro=it))},enabled=enabled)
            }
            val hasFade=settings.transition!=SceneTransition.CUT||settings.intro||settings.outro
            if(hasFade){
                Text((if(settings.transition==SceneTransition.DISSOLVE)"Overlap · " else "Fade per side · ")+StudioTimeline.seconds(settings.fadeMs)+"s",style=MaterialTheme.typography.labelMedium)
                Slider(value=settings.fadeMs.toFloat(),onValueChange={onChange(settings.copy(fadeMs=it.toLong().coerceIn(100,2000)))},valueRange=100f..2000f,enabled=enabled)
                Text(if(settings.transition==SceneTransition.DISSOLVE)"Each overlap is capped at one third of adjacent scene lengths; opening/closing fades still cap at half." else "Short scenes automatically cap each fade at half their length.",style=MaterialTheme.typography.labelSmall)
            }
        }
    }
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Motion",style=MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                ZoomMotion.entries.forEach{mode->FilterChip(settings.zoom==mode,{onChange(settings.copy(zoom=mode))},
                    {Text(mode.label,maxLines=1,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(1f),enabled=enabled)}
            }
            if(settings.zoom!=ZoomMotion.OFF)EffectSlider("Zoom strength",settings.zoomPercent,0..30,enabled){onChange(settings.copy(zoomPercent=it))}
            Text("Centered motion per scene; export canvas size is unchanged.",style=MaterialTheme.typography.labelSmall)
        }
    }
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text("Color",style=MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                OutlinedButton(enabled=enabled,onClick={onChange(settings.copy(brightness=0,contrast=0,saturation=0))},modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Natural",maxLines=1)}
                OutlinedButton(enabled=enabled,onClick={onChange(settings.copy(brightness=-5,contrast=15,saturation=-15))},modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Cinema",maxLines=1)}
                OutlinedButton(enabled=enabled,onClick={onChange(settings.copy(brightness=0,contrast=10,saturation=-100))},modifier=Modifier.weight(1f),contentPadding=PaddingValues(4.dp)){Text("Mono",maxLines=1)}
            }
            EffectSlider("Brightness",settings.brightness,-50..50,enabled){onChange(settings.copy(brightness=it))}
            EffectSlider("Contrast",settings.contrast,-50..50,enabled){onChange(settings.copy(contrast=it))}
            EffectSlider("Saturation",settings.saturation,-100..100,enabled){onChange(settings.copy(saturation=it))}
        }
    }
    OutlinedButton(enabled=enabled&&settings!=VisualEffectSettings(),onClick={onChange(VisualEffectSettings())},modifier=Modifier.fillMaxWidth()){Text("Reset all effects")}
    Text("Effects are applied during combined preview and final render. Cross-dissolve is experimental and requires two decoders; check the rendered result. No instantaneous live preview.",style=MaterialTheme.typography.bodySmall)
}
@Composable
private fun EffectSlider(label:String,value:Int,range:IntRange,enabled:Boolean,onChange:(Int)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
        Text((if(value>0&&range.first<0)"+" else "")+value+"%",style=MaterialTheme.typography.labelMedium)
    }
    Slider(value=value.toFloat(),onValueChange={onChange(it.toInt().coerceIn(range))},valueRange=range.first.toFloat()..range.last.toFloat(),enabled=enabled)
}
