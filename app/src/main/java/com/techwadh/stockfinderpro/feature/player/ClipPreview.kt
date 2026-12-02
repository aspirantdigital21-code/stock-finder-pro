package com.techwadh.stockfinderpro.feature.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.techwadh.stockfinderpro.core.media.*
import com.techwadh.stockfinderpro.core.search.Footage
import kotlinx.coroutines.delay

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun ClipPreview(clip:Footage,onClose:()->Unit) {
    val context=LocalContext.current
    val options=remember(clip.key) { PreviewPolicy.options(clip) }
    if(options.isEmpty()) {
        AlertDialog(onDismissRequest=onClose,title={Text("Preview unavailable")},
            text={Text("No supported MP4 or WebM rendition was provided. Open the source page to view this video.")},
            confirmButton={TextButton(onClick={
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }
            }){Text("Open source")}},dismissButton={TextButton(onClick=onClose){Text("Close")}})
        return
    }
    var selected by remember(clip.key) { mutableStateOf(requireNotNull(PreviewPolicy.initial(options))) }
    var speed by remember { mutableStateOf(1f) }
    var fullscreen by remember { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableIntStateOf(Player.STATE_IDLE) }
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val player=remember(clip.key) {
        ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(MediaClient.create())))
            .build()
    }
    fun prepare(position:Long=0L,play:Boolean=true) {
        error=null
        player.setMediaItem(MediaItem.fromUri(selected.url),position.coerceAtLeast(0))
        player.prepare()
        player.playWhenReady=play
    }
    DisposableEffect(player,lifecycle) {
        val listener=object:Player.Listener {
            override fun onPlaybackStateChanged(playbackState:Int) { state=playbackState }
            override fun onPlayerError(playbackError:PlaybackException) {
                error="Playback failed ("+playbackError.errorCodeName+"). Retry or choose another quality."
            }
        }
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_STOP) player.pause()
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        prepare()
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(state,selected.url,error) {
        if(state==Player.STATE_BUFFERING && error==null) {
            delay(25000)
            if(player.playbackState==Player.STATE_BUFFERING) {
                player.pause()
                player.stop()
                error="Buffering timed out. Retry or select a smaller rendition."
            }
        }
    }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(modifier=if(fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().padding(12.dp),
            shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(if(fullscreen) "Fullscreen preview" else "Video preview",style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick=onClose){Text("Close")}
                }
                if(!fullscreen) Text(clip.title,style=MaterialTheme.typography.bodyMedium,maxLines=2)
                AndroidView(factory={ctx -> PlayerView(ctx).apply {
                    useController=true
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    this.player=player
                }},update={it.player=player},
                    modifier=if(fullscreen) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().aspectRatio(16f/9))
                if(state==Player.STATE_BUFFERING && error==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { message ->
                    Text(message,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={prepare(player.currentPosition)}){Text("Retry")}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Box {
                        TextButton(onClick={qualityMenu=true}){Text("${selected.width}×${selected.height}")}
                        DropdownMenu(expanded=qualityMenu,onDismissRequest={qualityMenu=false}) {
                            options.forEach { option ->
                                DropdownMenuItem(text={Text("${option.width}×${option.height} · ${option.mime.substringAfter('/')}" )},onClick={
                                    val position=player.currentPosition
                                    val wasPlaying=player.playWhenReady
                                    selected=option
                                    qualityMenu=false
                                    prepare(position,wasPlaying)
                                })
                            }
                        }
                    }
                    Box {
                        TextButton(onClick={speedMenu=true}){Text("${speed}x")}
                        DropdownMenu(expanded=speedMenu,onDismissRequest={speedMenu=false}) {
                            listOf(0.5f,0.75f,1f,1.25f,1.5f,2f).forEach { value ->
                                DropdownMenuItem(text={Text("${value}x")},onClick={
                                    speed=value; player.setPlaybackSpeed(value); speedMenu=false
                                })
                            }
                        }
                    }
                    TextButton(onClick={fullscreen=!fullscreen}){Text(if(fullscreen)"Fit" else "Fullscreen")}
                }
                if(!fullscreen) {
                    Text(clip.provider.label+" · "+clip.creator,style=MaterialTheme.typography.bodySmall,maxLines=2)
                    Text(clip.license,style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={
                        player.pause()
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }
                    }) { Text("Open source") }
                }
            }
        }
    }
}
