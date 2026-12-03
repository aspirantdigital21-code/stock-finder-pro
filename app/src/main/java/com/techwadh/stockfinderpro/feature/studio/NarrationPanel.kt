package com.techwadh.stockfinderpro.feature.studio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun NarrationPanel(session:NarrationSession,plannedMs:Long,script:String,enabled:Boolean,onAttached:()->Unit){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val attached by rememberUpdatedState(onAttached)
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))session.startRecording()
        else session.notify("Microphone permission not granted. Audio import is still available.")
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)session.importAudio(uri)}
    var previous by remember{mutableStateOf<NarrationAsset?>(session.asset)}
    LaunchedEffect(session.asset){
        if(session.asset!=null&&session.asset!=previous)attached()
        previous=session.asset
    }
    val asset=session.asset
    val editable=enabled&&!session.busy
    Text("Voiceover",style=MaterialTheme.typography.titleLarge)
    Text("Narrate your storyboard. Audio starts at the beginning. Set the original footage level in Audio mixer.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    ElevatedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(if(session.recording)"Recording" else if(asset!=null)"Narration attached" else "Add narration",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                Text(if(session.recording)StudioTimeline.seconds(session.elapsed)+"s" else asset?.let{StudioTimeline.seconds(it.durationMs)+"s"}?:"Optional",style=MaterialTheme.typography.labelMedium,color=if(session.recording)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
            if(session.recording){
                LinearProgressIndicator(progress={(session.elapsed.toFloat()/NarrationPolicy.MAX_MS).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                Button(onClick=session::stopRecording,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError)){Text("Stop recording")}
                TextButton(onClick={session.abortRecording("Recording discarded")}){Text("Discard take")}
            }else{
                if(asset!=null){
                    Text(asset.name,maxLines=2,style=MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(enabled=editable,onClick={session.play()},modifier=Modifier.weight(1f)){Text(if(session.playing)"Stop" else "Listen")}
                        TextButton(enabled=editable,onClick=session::remove,modifier=Modifier.weight(1f)){Text("Remove")}
                    }
                    HorizontalDivider()
                }
                if(session.missingSaved)TextButton(enabled=editable,onClick=session::remove){Text("Remove missing attachment")}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Button(enabled=editable,onClick={
                        if(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)session.startRecording()
                        else permission.launch(Manifest.permission.RECORD_AUDIO)
                    },modifier=Modifier.weight(1f)){Text(if(asset==null)"Record" else "New take")}
                    OutlinedButton(enabled=editable,onClick={picker.launch(arrayOf("audio/*"))},modifier=Modifier.weight(1f)){Text("Import")}
                }
            }
            if(session.working)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(session.message.isNotBlank())Text(session.message,style=MaterialTheme.typography.bodySmall)
        }
    }
    if(asset!=null&&plannedMs>0){
        Card(Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text("Timeline sync",style=MaterialTheme.typography.titleMedium)
                Text("Storyboard · "+StudioTimeline.seconds(plannedMs)+"s",style=MaterialTheme.typography.labelMedium)
                LinearProgressIndicator(progress={1f},modifier=Modifier.fillMaxWidth())
                Text("Voiceover · "+StudioTimeline.seconds(asset.durationMs)+"s",style=MaterialTheme.typography.labelMedium)
                LinearProgressIndicator(progress={(asset.durationMs.toFloat()/plannedMs).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                val delta=NarrationPolicy.difference(asset.durationMs,plannedMs)
                Text(when{delta>0->StudioTimeline.seconds(delta)+"s beyond video will be trimmed";delta<0->StudioTimeline.seconds(-delta)+"s of video after narration will be silent";else->"Narration and planned video lengths match"},style=MaterialTheme.typography.bodySmall)
                Text("No looping, speed changes or automatic scene retiming.",style=MaterialTheme.typography.labelSmall)
            }
        }
    }
    if(script.isNotBlank()){
        var showScript by remember{mutableStateOf(false)}
        OutlinedButton(onClick={showScript=!showScript},modifier=Modifier.fillMaxWidth()){Text(if(showScript)"Hide recording script" else "Show recording script")}
        if(showScript)Text(script,style=MaterialTheme.typography.bodyMedium)
    }
    Text(if(session.persistent)"Microphone is used only while recording in Studio. Valid audio is saved privately with this project. Original audio files are unchanged." else "Unsaved draft: audio stays in this render session. Original audio files are unchanged.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
