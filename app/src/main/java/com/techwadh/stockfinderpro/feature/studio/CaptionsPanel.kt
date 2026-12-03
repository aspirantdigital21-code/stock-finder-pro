package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CaptionsPanel(project:StudioProject,settings:CaptionSettings,ratio:String,enabled:Boolean,onChange:(CaptionSettings)->Unit){
    val style=settings.style
    val cues=remember(project){CaptionPolicy.cues(project.scenes.map{it.text},project.scenes.map{it.seconds*1000L})}
    var sample by remember{mutableIntStateOf(0)}
    val index=sample.coerceIn(0,cues.lastIndex.coerceAtLeast(0))
    Text("Text & subtitles",style=MaterialTheme.typography.titleLarge)
    Text("Script-derived captions · no speech recognition",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Burn in subtitles",style=MaterialTheme.typography.titleMedium);Text(cues.size.toString()+" planned cues",style=MaterialTheme.typography.labelSmall)}
                Switch(settings.enabled,{onChange(settings.copy(enabled=it))},enabled=enabled)
            }
            if(settings.enabled&&cues.any{it.endMs-it.startMs<1000L})
                Text("Some captions have less than 1s reading time. Adjust scene lengths or script.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
            Text("Text follows scene order and actual prepared durations. Long lines are split into timed phrases.",style=MaterialTheme.typography.bodySmall)
        }
    }
    val frameRatio=when(ratio){"9:16"->9f/16f;"1:1"->1f;else->16f/9f}
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        Box(Modifier.widthIn(max=if(ratio=="9:16")176.dp else 360.dp).fillMaxWidth().aspectRatio(frameRatio).background(Color(0xFF24363D),RoundedCornerShape(12.dp)).padding(10.dp)){
            val captionAlignment=when(style.position){CaptionPosition.TOP->Alignment.TopCenter;CaptionPosition.CENTER->Alignment.Center;CaptionPosition.BOTTOM->Alignment.BottomCenter}
            if(settings.enabled&&cues.isNotEmpty())CaptionSample(cues[index].text,style,Modifier.align(captionAlignment))
            if(settings.title.isNotBlank())CaptionSample(settings.title,style.copy(bold=true),Modifier.align(if(settings.enabled&&style.position==CaptionPosition.TOP)Alignment.BottomCenter else Alignment.TopCenter))
            if(!settings.active)Text("Text layout preview",Modifier.align(Alignment.Center),color=Color.White,style=MaterialTheme.typography.labelSmall)
        }
    }
    if(settings.enabled&&cues.isNotEmpty())Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        TextButton(enabled=index>0,onClick={sample=index-1}){Text("Previous")}
        Text("Cue "+(index+1)+"/"+cues.size,Modifier.weight(1f),textAlign=TextAlign.Center,style=MaterialTheme.typography.labelSmall)
        TextButton(enabled=index<cues.lastIndex,onClick={sample=index+1}){Text("Next")}
    }
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Text style",style=MaterialTheme.typography.titleMedium)
            Text("Position",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                CaptionPosition.entries.forEach{p->FilterChip(style.position==p,{onChange(settings.copy(style=style.copy(position=p)))},{Text(p.label,maxLines=1,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(1f),enabled=enabled)}
            }
            Text("Font",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                CaptionFont.entries.forEach{p->FilterChip(style.font==p,{onChange(settings.copy(style=style.copy(font=p)))},{Text(p.label,maxLines=1,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(1f),enabled=enabled)}
            }
            Text("Text color",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                CaptionColor.entries.forEach{p->FilterChip(style.color==p,{onChange(settings.copy(style=style.copy(color=p)))},{Text(p.label,maxLines=1,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(1f),enabled=enabled)}
            }
            Text("Size · "+style.sizePercent+"% of frame height",style=MaterialTheme.typography.labelMedium)
            Slider(value=style.sizePercent.toFloat(),onValueChange={onChange(settings.copy(style=style.copy(sizePercent=it.toInt())))},valueRange=3f..8f,steps=4,enabled=enabled)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                FilterChip(style.bold,{onChange(settings.copy(style=style.copy(bold=!style.bold)))},{Text("Bold")},enabled=enabled)
                FilterChip(style.background,{onChange(settings.copy(style=style.copy(background=!style.background)))},{Text("Background")},enabled=enabled)
            }
        }
    }
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Title overlay",style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(value=settings.title,onValueChange={onChange(settings.copy(title=it.take(100)))},label={Text("Optional opening title")},enabled=enabled,modifier=Modifier.fillMaxWidth(),maxLines=2)
            Text("Visible for "+settings.titleSeconds+"s",style=MaterialTheme.typography.labelMedium)
            Slider(value=settings.titleSeconds.toFloat(),onValueChange={onChange(settings.copy(titleSeconds=it.toInt()))},valueRange=1f..10f,steps=8,enabled=enabled&&settings.title.isNotBlank())
            Text("Title appears opposite top-positioned captions, otherwise at the top.",style=MaterialTheme.typography.labelSmall)
        }
    }
    OutlinedButton(enabled=enabled&&settings!=CaptionSettings(),onClick={onChange(CaptionSettings())},modifier=Modifier.fillMaxWidth()){Text("Reset text settings")}
    Text("Layout preview is illustrative. Check actual fonts, wrapping and timing in the rendered MP4. Settings are temporary for this render session.",style=MaterialTheme.typography.bodySmall)
}
@Composable
private fun CaptionSample(value:String,style:CaptionStyle,modifier:Modifier){
    val color=when(style.color){CaptionColor.WHITE->Color.White;CaptionColor.YELLOW->Color(0xFFFFE150);CaptionColor.BLACK->Color.Black}
    val bg=if(style.color==CaptionColor.BLACK)Color.White.copy(alpha=.85f) else Color.Black.copy(alpha=.8f)
    val font=when(style.font){CaptionFont.SANS->FontFamily.SansSerif;CaptionFont.SERIF->FontFamily.Serif;CaptionFont.MONO->FontFamily.Monospace}
    Text(value,modifier.then(if(style.background)Modifier.background(bg,RoundedCornerShape(4.dp))else Modifier).padding(5.dp),
        color=color,fontFamily=font,fontSize=(style.sizePercent*2+5).sp,fontWeight=if(style.bold)FontWeight.Bold else FontWeight.Normal,textAlign=TextAlign.Center,maxLines=4)
}
