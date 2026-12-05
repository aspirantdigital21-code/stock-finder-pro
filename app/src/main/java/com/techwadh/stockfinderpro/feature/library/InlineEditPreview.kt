package com.techwadh.stockfinderpro.feature.library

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
import com.techwadh.stockfinderpro.feature.studio.editEffects
import com.techwadh.stockfinderpro.feature.studio.LocalColorEffects
import kotlinx.coroutines.delay
import java.io.File

/** One local player, with a lower-resolution version of the export effects pipeline. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun InlineEditPreview(file:File,start:Long,end:Long,width:Int,height:Int,fill:Boolean,
    rotation:Int,mirror:Boolean,mute:Boolean,rendered:Boolean=false,modifier:Modifier=Modifier,speedPercent:Int=SpeedExportPolicy.NORMAL,localFilters:LocalFilterSettings=LocalFilterSettings()) {
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scale=minOf(1f,720f/maxOf(width,height).coerceAtLeast(1))
    val w=(width*scale/2).toInt().coerceAtLeast(1)*2
    val h=(height*scale/2).toInt().coerceAtLeast(1)*2
    val effects=remember(w,h,fill,rotation,mirror,rendered,localFilters){
        if(rendered)emptyList() else editEffects(w,h,fill,rotation,mirror)+LocalColorEffects.build(localFilters)
    }
    var error by remember(file.path){mutableStateOf<String?>(null)}
    var playing by remember(file.path){mutableStateOf(false)}
    var pos by remember(file.path){mutableLongStateOf(start)}
    var ready by remember(file.path){mutableStateOf(false)}
    val player=remember(file.path){ExoPlayer.Builder(context.applicationContext).build()}
    val latestStart by rememberUpdatedState(start)
    val latestEnd by rememberUpdatedState(end)
    DisposableEffect(player,lifecycle){
        val listener=object:Player.Listener{
            override fun onIsPlayingChanged(isPlaying:Boolean){playing=isPlaying}
            override fun onPlaybackStateChanged(playbackState:Int){ready=playbackState==Player.STATE_READY}
            override fun onPlayerError(e:PlaybackException){error="Preview unavailable: "+e.errorCodeName}
        }
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)player.pause()}
        player.addListener(listener);lifecycle.addObserver(observer)
        player.setVideoEffects(effects)
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)),start)
        player.volume=if(mute)0f else 1f
        player.prepare()
        onDispose{lifecycle.removeObserver(observer);player.removeListener(listener);player.release()}
    }
    LaunchedEffect(player,effects){
        if(!rendered){
            player.setVideoEffects(effects)
            if(!player.isPlaying&&player.playbackState==Player.STATE_READY)player.seekTo(player.currentPosition)
        }
    }
    LaunchedEffect(player,mute){player.volume=if(mute)0f else 1f}
    LaunchedEffect(player,rendered,speedPercent){
        player.setPlaybackSpeed(if(rendered)1f else speedPercent/100f)
    }
    LaunchedEffect(player,start,end){
        delay(180)
        if(end>start&&(player.currentPosition<start||player.currentPosition>=end||!player.isPlaying))player.seekTo(start)
    }
    LaunchedEffect(player,lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
        while(true){
            delay(if(player.isPlaying)100L else 500L)
            pos=player.currentPosition
            if(player.isPlaying&&latestEnd>latestStart&&pos>=latestEnd)player.seekTo(latestStart)
            if(player.playbackState==Player.STATE_ENDED&&player.playWhenReady&&latestEnd>latestStart){
                player.seekTo(latestStart);player.play()
            }
        }
    }
        }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(if(rendered)"Rendered MP4" else "Live edit preview",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
            Text("${width}×${height}",style=MaterialTheme.typography.labelSmall)
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black),contentAlignment=Alignment.Center){
            AndroidView(factory={ctx->
                (LayoutInflater.from(ctx).inflate(R.layout.sfp_preview_player,null) as PlayerView).apply{
                    useController=false;this.player=player
                }
            },modifier=Modifier.fillMaxSize(),update={it.player=player})
            if(error!=null)Text(error!!,color=Color.White,style=MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            TextButton(enabled=(ready||player.playbackState==Player.STATE_ENDED)&&error==null&&end>start,onClick={
                if(playing)player.pause() else {if(player.currentPosition<start||player.currentPosition>=end)player.seekTo(start);player.play()}
            }){Text(if(playing)"Pause" else "Play")}
            TextButton(enabled=ready&&error==null,onClick={player.seekTo(start)}){Text("Restart")}
            Text(LocalEditPolicy.seconds(pos)+"s",Modifier.weight(1f),style=MaterialTheme.typography.labelSmall)
            if(error!=null)TextButton(onClick={error=null;player.prepare();player.seekTo(start)}){Text("Retry")}
        }
        if(!rendered)Text("Edit preview · "+SpeedExportPolicy.label(speedPercent)+" playback · final quality appears after render.",style=MaterialTheme.typography.labelSmall)
    }
}
