package com.techwadh.stockfinderpro.feature.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun AudioMixerPanel(voice:NarrationSession,music:NarrationSession,levels:MixLevels,
    sourceEnabled:Boolean,plannedMs:Long,enabled:Boolean,onSourceEnabled:(Boolean)->Unit,
    onLevels:(MixLevels)->Unit,onVoice:()->Unit){
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)music.importAudio(uri)}
    val editable=enabled&&!voice.busy&&!music.busy
    Text("Audio mixer",style=MaterialTheme.typography.titleLarge)
    Text("Independent tracks · "+StudioTimeline.seconds(plannedMs)+"s timeline",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    val headroom=AudioMixPolicy.headroom(if(sourceEnabled)levels.source.percent else 0,if(voice.asset!=null)levels.voice.percent else 0,if(music.asset!=null)levels.music.percent else 0)
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Original footage",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                Switch(checked=sourceEnabled,onCheckedChange=onSourceEnabled,enabled=editable)
            }
            TrackControls(levels.source,editable&&sourceEnabled){onLevels(levels.copy(source=it))}
            Text("Fades apply to each scene. Clips without audio remain silent.",style=MaterialTheme.typography.labelSmall)
        }
    }
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Voiceover",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                TextButton(enabled=editable,onClick=onVoice){Text(if(voice.asset==null)"Add" else "Manage")}
            }
            Text(voice.asset?.let{it.name+" · "+StudioTimeline.seconds(it.durationMs)+"s"}?:"No narration",style=MaterialTheme.typography.bodySmall)
            TrackControls(levels.voice,editable&&voice.asset!=null){onLevels(levels.copy(voice=it))}
        }
    }
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text("Background music",style=MaterialTheme.typography.titleMedium)
            Text("Find music and effects in Explore > Audio & sound collections. Review rights, save an individual file externally, then import here. Keep attribution with your output.",style=MaterialTheme.typography.labelSmall)
            Text(music.asset?.let{it.name+" · "+StudioTimeline.seconds(it.durationMs)+"s"}?:"Choose a local audio file",style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=editable,onClick={voice.stopPlayback();picker.launch(arrayOf("audio/*"))},modifier=Modifier.weight(1f)){Text(if(music.asset==null)"Import" else "Replace")}
                if(music.asset!=null)OutlinedButton(enabled=editable,onClick={voice.stopPlayback();music.play(levels.music.percent/100f*headroom)},modifier=Modifier.weight(1f)){Text(if(music.playing)"Stop" else "Listen")}
                if(music.asset!=null||music.missingSaved)TextButton(enabled=editable,onClick=music::remove){Text("Remove")}
            }
            if(music.working)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(music.message.isNotBlank())Text(music.message,style=MaterialTheme.typography.labelSmall)
            TrackControls(levels.music,editable&&music.asset!=null){onLevels(levels.copy(music=it))}
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Loop music to video end",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                Switch(checked=levels.loopMusic,onCheckedChange={onLevels(levels.copy(loopMusic=it))},enabled=editable&&music.asset!=null)
            }
            Text(if(levels.loopMusic)"Fades apply on each repeat; final repeat may be cut." else "Plays once; excess audio is trimmed and missing tail stays silent.",style=MaterialTheme.typography.labelSmall)
        }
    }
    Text("Auto headroom · "+(headroom*100).toInt()+"% master gain",style=MaterialTheme.typography.titleSmall)
    Text("Listen previews one track; use Preview to generate combined audio and video before final export. Mixer settings can be saved to the project. Audio attachments persist for saved projects; unsaved drafts remain temporary.",style=MaterialTheme.typography.bodySmall)
}
@Composable
private fun TrackControls(level:TrackLevel,enabled:Boolean,onChange:(TrackLevel)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically){
        Text("Volume",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
        Text(level.percent.toString()+"%",style=MaterialTheme.typography.labelMedium)
    }
    Slider(value=level.percent.toFloat(),onValueChange={onChange(level.copy(percent=it.toInt()))},valueRange=0f..100f,enabled=enabled)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FadeMenu("Fade in",level.fadeInMs,enabled,Modifier.weight(1f)){onChange(level.copy(fadeInMs=it))}
        FadeMenu("Fade out",level.fadeOutMs,enabled,Modifier.weight(1f)){onChange(level.copy(fadeOutMs=it))}
    }
}
@Composable
private fun FadeMenu(label:String,value:Long,enabled:Boolean,modifier:Modifier,onSelect:(Long)->Unit){
    var open by remember{mutableStateOf(false)}
    Box(modifier){
        OutlinedButton(enabled=enabled,onClick={open=true},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=6.dp,vertical=8.dp)){
            Text(label+" "+if(value==0L)"Off" else StudioTimeline.seconds(value)+"s",style=MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded=open,onDismissRequest={open=false}){
            listOf(0L,250L,500L,1000L,2000L,5000L).forEach{v->
                DropdownMenuItem(text={Text(if(v==0L)"Off" else StudioTimeline.seconds(v)+"s")},onClick={open=false;onSelect(v)})
            }
        }
    }
}
