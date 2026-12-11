package com.techwadh.stockfinderpro.feature.urlsearch

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import java.io.File

/** No WebView, ads integration, cookies, credentials or DRM configuration. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun UrlVideoPlayer(video:UrlVideo,local:File?,modifier:Modifier=Modifier,localMime:String=video.mime,
    onMarkIn:((Long,Long)->Unit)?=null,onMarkOut:((Long,Long)->Unit)?=null){
    val context=LocalContext.current.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val network=remember(video,local){if(local==null)UrlVideoNetwork.playbackClient(video)else null}
    val player=remember(video,local){
        ExoPlayer.Builder(context).apply{
            network?.let{setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(it)))}
        }.build()
    }
    var message by remember(player){mutableStateOf("")}
    var speed by remember(player){mutableStateOf(1f)}
    var loading by remember(player){mutableStateOf(false)}
    var ready by remember(player){mutableStateOf(false)}
    DisposableEffect(player,lifecycle){
        val listener=object:Player.Listener{
            override fun onPlayerError(error:PlaybackException){message="Playback unavailable · "+error.errorCodeName}
            override fun onPlaybackStateChanged(playbackState:Int){loading=playbackState==Player.STATE_BUFFERING;ready=playbackState==Player.STATE_READY&&player.isCurrentMediaItemSeekable&&player.duration>0}
        }
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)player.pause()}
        player.addListener(listener);lifecycle.addObserver(observer)
        player.setMediaItem(MediaItem.Builder().setUri(if(local==null)Uri.parse(video.media.toString())else Uri.fromFile(local))
            .setMimeType(if(local==null)video.mime else localMime).build())
        player.prepare()
        player.playWhenReady=false
        onDispose{
            lifecycle.removeObserver(observer);player.removeListener(listener);player.release()
            network?.dispatcher?.cancelAll()
        }
    }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)){
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black),contentAlignment=Alignment.Center){
            AndroidView(factory={ctx->PlayerView(ctx).apply{useController=true;this.player=player}},
                modifier=Modifier.fillMaxSize(),update={it.player=player})
            if(loading)CircularProgressIndicator(Modifier.size(28.dp),color=Color.White,trackColor=Color.White.copy(alpha=0.16f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf(.5f,1f,1.5f,2f).forEach{rate->
                FilterChip(selected=speed==rate,onClick={speed=rate;player.setPlaybackSpeed(rate)},label={Text(rate.toString()+"×")},
                     shape=MaterialTheme.shapes.medium,
                     colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,
                         selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
            }
        }
        if(onMarkIn!=null&&onMarkOut!=null){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=ready,onClick={player.pause();onMarkIn(player.currentPosition,player.duration)},modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium){Text("Set IN")}
                OutlinedButton(enabled=ready,onClick={player.pause();onMarkOut(player.currentPosition,player.duration)},modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium){Text("Set OUT")}
            }
        }
        if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
    }
}
