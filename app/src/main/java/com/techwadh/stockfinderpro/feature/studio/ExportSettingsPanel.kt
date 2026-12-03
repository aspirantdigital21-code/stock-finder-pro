package com.techwadh.stockfinderpro.feature.studio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun ExportSettingsPanel(edge:Int,ratio:String,settings:ExportSettings,capability:EncoderCapabilities.Check?,
    durationMs:Long,enabled:Boolean,onChange:(Int,String,ExportSettings)->Unit){
    val (w,h)=RenderGeometry.size(edge,ratio)
    Text("Export profile",style=MaterialTheme.typography.titleMedium)
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Presets",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                ExportPreset.entries.forEach{p->FilterChip(selected=edge==p.edge&&settings==p.settings,onClick={onChange(p.edge,ratio,p.settings)},label={Text(p.label)},enabled=enabled)}
            }
            Text("Aspect ratio",style=MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf("16:9","9:16","1:1").forEach{v->FilterChip(selected=ratio==v,onClick={onChange(edge,v,settings)},label={Text(v)},enabled=enabled)}
            }
            Text("Resolution · "+w+" × "+h,style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf(480,720,1080,2160).forEach{v->FilterChip(selected=edge==v,onClick={onChange(v,ratio,settings)},label={Text(if(v==2160)"2160p / 4K" else v.toString()+"p")},enabled=enabled)}
            }
            Text("Codec · MP4 / AAC",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                ExportCodec.entries.forEach{c->FilterChip(selected=settings.codec==c,onClick={onChange(edge,ratio,settings.copy(codec=c))},label={Text(c.label,maxLines=1)},modifier=Modifier.weight(1f),enabled=enabled)}
            }
            Text("FPS cap",style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf(0,24,25,30,50,60).forEach{fps->FilterChip(selected=settings.fps==fps,onClick={onChange(edge,ratio,settings.copy(fps=fps))},label={Text(if(fps==0)"Source" else fps.toString())},enabled=enabled)}
            }
            Text("Drops frames toward selected rate. Does not create missing frames or guarantee constant FPS.",style=MaterialTheme.typography.labelSmall)
            Text("Video bitrate · "+if(settings.bitrateMbps==0)"Auto" else settings.bitrateMbps.toString()+" Mbps",style=MaterialTheme.typography.labelMedium)
            Slider(value=settings.bitrateMbps.toFloat(),onValueChange={onChange(edge,ratio,settings.copy(bitrateMbps=it.toInt()))},valueRange=0f..60f,steps=59,enabled=enabled)
            Text("0 = automatic · actual bitrate varies with content and encoder.",style=MaterialTheme.typography.labelSmall)
        }
    }
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Device & storage",style=MaterialTheme.typography.titleSmall)
            if(capability==null){LinearProgressIndicator(Modifier.fillMaxWidth());Text("Checking encoder capabilities…",style=MaterialTheme.typography.labelSmall)}
            else{
                Text(if(capability.supported)"Advertised encoder support" else "No advertised support",color=if(capability.supported)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,style=MaterialTheme.typography.titleSmall)
                Text(capability.names.firstOrNull()?:capability.error.orEmpty(),style=MaterialTheme.typography.labelSmall)
                if(capability.names.size>1)Text("+"+(capability.names.size-1)+" other compatible encoders",style=MaterialTheme.typography.labelSmall)
            }
            Text("Estimated file budget · "+String.format(Locale.ROOT,"%.1f MiB",ExportPolicy.estimatedBytes(durationMs.coerceIn(0,600000),edge,settings)/1048576.0),style=MaterialTheme.typography.bodyMedium)
            Text("Includes estimated overhead; real size, heat and speed depend on hardware. 4K may upscale source footage. HEVC playback compatibility varies.",style=MaterialTheme.typography.labelSmall)
            OutlinedButton(enabled=enabled,onClick={onChange(720,ratio,ExportSettings())},modifier=Modifier.fillMaxWidth()){Text("Reset to compatible")}
        }
    }
}
