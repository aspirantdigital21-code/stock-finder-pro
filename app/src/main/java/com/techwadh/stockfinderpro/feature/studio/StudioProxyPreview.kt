package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.Rendition
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import com.techwadh.stockfinderpro.feature.player.ClipPreview
import java.io.File

internal data class StudioProxyResult(val file:File,val info:RenderInputs.Probe,val source:TransferRecord?)

@Composable
internal fun StudioProxyPanel(settings:CreativeSettings,ready:Int,count:Int,approved:Boolean,missingAudio:Boolean,
    voice:NarrationAsset?,music:NarrationAsset?,running:Boolean,plannedMs:Long){
    val (w,h)=StudioProxyPolicy.size(settings.ratio)
    Text("Combined preview",style=MaterialTheme.typography.titleLarge)
    Text("Review the actual mixed audio and video before your final export.",style=MaterialTheme.typography.bodySmall)
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Preview profile",style=MaterialTheme.typography.titleMedium)
            Text(w.toString()+" × "+h+" · AVC / AAC · 2 Mbps target",style=MaterialTheme.typography.labelMedium)
            Text(StudioTimeline.seconds(plannedMs)+"s planned · "+ready+"/"+count+" source ranges ready",style=MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress={if(count>0)ready.toFloat()/count else 0f},modifier=Modifier.fillMaxWidth())
            HorizontalDivider()
            ProxyTrack("Original footage",if(settings.mute)"Muted" else settings.mix.source.percent.toString()+"%")
            ProxyTrack("Voiceover",voice?.let{settings.mix.voice.percent.toString()+"% · "+StudioTimeline.seconds(it.durationMs)+"s"}?:"Not attached")
            ProxyTrack("Music",music?.let{settings.mix.music.percent.toString()+"% · "+if(settings.mix.loopMusic)"Loop" else "Once"}?:"Not attached")
            ProxyTrack("Visual effects",if(settings.visual.active)"Enabled" else "Off")
            ProxyTrack("Text / titles",if(settings.captions.active)"Enabled" else "Off")
        }
    }
    CrossDissolvePolicy.blocker(settings.visual,count,settings.mute,StudioProxyPolicy.EDGE)?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
    if(missingAudio)Text("Replace or remove missing audio in Voiceover / Audio mixer.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
    if(ready!=count||!approved)Text("Return to Ranges to review rights and prepare all selected source ranges first.",style=MaterialTheme.typography.bodySmall)
    if(running)Text("Generating private preview…",style=MaterialTheme.typography.bodyMedium)
    Text("On-demand rendered preview, not real-time editing. It uses the same timing, mixer, captions and effects as export, but lower resolution, source frame cadence and AVC encoding. Changes require a new preview.",style=MaterialTheme.typography.bodySmall)
    Text("No additional downloads. The preview cannot be exported from this panel and is removed with the render session. Final export settings are unchanged.",style=MaterialTheme.typography.labelSmall)
}

@Composable
private fun ProxyTrack(name:String,value:String){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(name,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
        Text(value,style=MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun StudioProxyPlayer(result:StudioProxyResult,onClose:()->Unit){
    val file=result.file;val info=result.info;val source=result.source
    if(source==null){StudioRenderedLocalPlayer(file,info,"Combined review preview",onClose);return}
    val clip=Footage(source.provider,"studio-proxy","Combined review preview","",source.source,null,info.durationMs/1000.0,
        "",null,"","",listOf(Rendition(file.toURI().toString(),info.width,info.height,file.length(),"video/mp4")))
    ClipPreview(clip,localFile=file,showSource=false,onClose=onClose)
}
