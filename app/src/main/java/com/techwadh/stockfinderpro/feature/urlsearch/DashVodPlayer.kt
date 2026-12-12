package com.techwadh.stockfinderpro.feature.urlsearch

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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.ui.PlayerView

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun DashVodPlayer(plan:DashVodPlan,modifier:Modifier=Modifier){
    val context=LocalContext.current.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val client=remember(plan){DashVodNetwork.playbackClient(plan)}
    val player=remember(plan){ExoPlayer.Builder(context).build()}
    var message by remember(plan){mutableStateOf("")}
    var loading by remember(plan){mutableStateOf(false)}
    DisposableEffect(player,lifecycle){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)player.pause()}
        val listener=object:Player.Listener{
            override fun onPlayerError(error:PlaybackException){loading=false;message="DASH playback unavailable · "+error.errorCodeName}
            override fun onPlaybackStateChanged(playbackState:Int){
                loading=playbackState==Player.STATE_BUFFERING
            }
        }
        lifecycle.addObserver(observer);player.addListener(listener)
        val item=MediaItem.Builder().setUri(plan.url.toString()).setMimeType(MimeTypes.APPLICATION_MPD).build()
        player.setMediaSource(DashMediaSource.Factory(OkHttpDataSource.Factory(client)).createMediaSource(item))
        player.prepare();player.playWhenReady=false
        onDispose{
            lifecycle.removeObserver(observer);player.removeListener(listener);player.release()
            client.dispatcher.cancelAll()
        }
    }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)){
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black),contentAlignment=Alignment.Center){
            AndroidView(factory={ctx->PlayerView(ctx).apply{useController=true;this.player=player}},modifier=Modifier.fillMaxSize(),update={it.player=player})
            if(loading)CircularProgressIndicator(Modifier.size(28.dp),color=Color.White,trackColor=Color.White.copy(alpha=0.16f))
        }
        if(message.isNotBlank())Text(message,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
    }
}
