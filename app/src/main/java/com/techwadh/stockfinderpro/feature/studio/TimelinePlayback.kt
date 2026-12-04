package com.techwadh.stockfinderpro.feature.studio

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.techwadh.stockfinderpro.R
import kotlinx.coroutines.*

/** Local-only preview. Reuses the verified-file planning logic; never downloads source media. */
@Composable
internal fun TimelinePlayback(project:StudioProject,startIndex:Int,selectedOnly:Boolean,modifier:Modifier=Modifier){
    val context=LocalContext.current.applicationContext
    var plan by remember(project,selectedOnly,startIndex){mutableStateOf<RenderInputs.Plan?>(null)}
    var failure by remember(project,selectedOnly,startIndex){mutableStateOf<String?>(null)}
    val requested=remember(project,selectedOnly,startIndex){
        if(selectedOnly)project.copy(scenes=listOfNotNull(project.scenes.getOrNull(startIndex))) else project
    }
    LaunchedEffect(requested){
        try{plan=withContext(Dispatchers.IO){RenderInputs.plan(context,requested)}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){failure="Could not verify local source files."}
    }
    if(StudioImagePolicy.hasImages(requested)){Text("Use the rendered combined preview for image scenes.",modifier=modifier);return}
    val resolved=plan
    if(failure!=null)Column(modifier){Text(failure!!,color=MaterialTheme.colorScheme.error)}
    else if(resolved==null)Column(modifier,verticalArrangement=Arrangement.Center){
        LinearProgressIndicator(Modifier.fillMaxWidth());Text("Checking verified local clips…")
    }else if(resolved.issues.isNotEmpty()||resolved.segments.size!=requested.scenes.size||resolved.segments.isEmpty()){
        Column(modifier,verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Local preview · "+resolved.segments.size+"/"+requested.scenes.size+" available",style=MaterialTheme.typography.titleMedium)
            Text("Save compatible footage in Library first, or use Open clip for an individual online preview.",style=MaterialTheme.typography.bodySmall)
            resolved.issues.take(3).forEach{Text(it,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            if(resolved.issues.size>3)Text("+"+(resolved.issues.size-3)+" more issues",style=MaterialTheme.typography.labelSmall)
        }
    }else LocalPlaylist(resolved.segments,if(selectedOnly)0 else startIndex,if(selectedOnly)startIndex else 0,modifier)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun LocalPlaylist(segments:List<RenderInputs.Segment>,startIndex:Int,labelOffset:Int,modifier:Modifier){
    val context=LocalContext.current.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val lengths=remember(segments){segments.map{it.endMs-it.startMs}}
    val total=lengths.sum()
    val player=remember(segments){ExoPlayer.Builder(context).build()}
    var pos by remember(player){mutableLongStateOf(lengths.take(startIndex).sum())}
    var scene by remember(player){mutableIntStateOf(startIndex)}
    var playing by remember(player){mutableStateOf(false)}
    var state by remember(player){mutableIntStateOf(Player.STATE_IDLE)}
    var error by remember(player){mutableStateOf<String?>(null)}
    var muted by remember(player){mutableStateOf(true)}
    var scrub by remember(player){mutableStateOf<Float?>(null)}
    DisposableEffect(player,lifecycle){
        val listener=object:Player.Listener{
            override fun onIsPlayingChanged(isPlaying:Boolean){playing=isPlaying}
            override fun onPlaybackStateChanged(playbackState:Int){state=playbackState}
            override fun onMediaItemTransition(mediaItem:MediaItem?,reason:Int){scene=player.currentMediaItemIndex.coerceIn(lengths.indices)}
            override fun onPlayerError(e:PlaybackException){error="Preview failed: "+e.errorCodeName}
        }
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)player.pause()}
        player.addListener(listener);lifecycle.addObserver(observer)
        try{
            val items=segments.map{s->MediaItem.Builder().setUri(Uri.fromFile(s.file))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(s.startMs).setEndPositionMs(s.endMs).build()).build()}
            player.volume=0f
            player.setMediaItems(items,startIndex.coerceIn(items.indices),0L)
            player.prepare()
        }catch(_:Exception){error="Cannot open timeline preview"}
        onDispose{lifecycle.removeObserver(observer);player.removeListener(listener);player.release()}
    }
    LaunchedEffect(player,muted){player.volume=if(muted)0f else 1f}
    LaunchedEffect(player,lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
            while(true){
                scene=player.currentMediaItemIndex.coerceIn(lengths.indices)
                pos=if(player.playbackState==Player.STATE_ENDED)total else TimelineLayoutPolicy.absolute(lengths,scene,player.currentPosition)
                delay(if(player.isPlaying)100L else 350L)
            }
        }
    }
    fun seek(value:Long){
        val target=TimelineLayoutPolicy.locate(lengths,value)
        player.seekTo(target.item,target.offsetMs)
        scene=target.item;pos=value.coerceIn(0,total)
    }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)){
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black),contentAlignment=Alignment.Center){
            AndroidView(factory={ctx->
                (LayoutInflater.from(ctx).inflate(R.layout.sfp_preview_player,null) as PlayerView).apply{useController=false;this.player=player}
            },modifier=Modifier.fillMaxSize(),update={it.player=player})
            if(error!=null)Text(error!!,color=Color.White,style=MaterialTheme.typography.bodySmall)
        }
        val shown=(scrub?.toLong()?:pos).coerceIn(0,total)
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Scene "+(scene+labelOffset+1),Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
            Text(StudioTimeline.seconds(shown)+" / "+StudioTimeline.seconds(total)+"s",style=MaterialTheme.typography.labelSmall)
        }
        Slider(value=shown.toFloat(),onValueChange={scrub=it},onValueChangeFinished={
            scrub?.let{seek(it.toLong())};scrub=null
        },valueRange=0f..total.toFloat(),enabled=error==null&&state!=Player.STATE_IDLE)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Button(enabled=error==null&&state!=Player.STATE_IDLE,onClick={
                if(playing)player.pause()else{if(state==Player.STATE_ENDED)seek(0);player.play()}
            }){Text(if(playing)"Pause" else "Play")}
            TextButton(enabled=error==null&&state!=Player.STATE_IDLE,onClick={seek(0)}){Text("Restart")}
            Spacer(Modifier.weight(1f))
            TextButton(onClick={muted=!muted}){Text(if(muted)"Unmute" else "Mute")}
        }
        Text("Source-range preview · mixed audio and export effects appear after render.",style=MaterialTheme.typography.labelSmall)
    }
}
