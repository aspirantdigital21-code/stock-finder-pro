package com.techwadh.stockfinderpro.feature.library

import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun ImageVideoPlayer(file:File,modifier:Modifier){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val player=remember(file){ExoPlayer.Builder(context).build().apply{
        setMediaItem(MediaItem.fromUri(Uri.fromFile(file)));prepare();playWhenReady=false
    }}
    DisposableEffect(player,lifecycle){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)player.pause()}
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer);player.release()}
    }
    AndroidView(factory={PlayerView(it).apply{useController=true;this.player=player}},modifier=modifier,update={it.player=player})
}
