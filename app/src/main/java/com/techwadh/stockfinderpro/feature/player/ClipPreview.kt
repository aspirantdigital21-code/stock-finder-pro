package com.techwadh.stockfinderpro.feature.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.Alignment
import java.io.File
import com.techwadh.stockfinderpro.core.search.Rendition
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
fun ClipPreview(clip:Footage,localFile:File?=null,onDownload:(()->Unit)?=null,onClose:()->Unit) {
    val context=LocalContext.current
    val options=remember(clip.key,localFile) { if(localFile!=null) clip.renditions.take(1) else PreviewPolicy.options(clip) }
    if(options.isEmpty()) {
        AlertDialog(onDismissRequest=onClose,title={Text("Preview unavailable")},
            text={Text("No supported MP4 or WebM rendition was provided. Open the source page to view this video.")},
            confirmButton={TextButton(onClick={
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }
            }){Text("Open source")}},dismissButton={TextButton(onClick=onClose){Text("Close")}})
        return
    }
    var selectedUrl by rememberSaveable(clip.key) { mutableStateOf(requireNotNull(PreviewPolicy.initial(options)).url) }
    val selected=options.firstOrNull{it.url==selectedUrl} ?: options.first()
    var speed by rememberSaveable(clip.key) { mutableStateOf(1f) }
    var positionMs by rememberSaveable(clip.key) { mutableLongStateOf(0L) }
    var fullscreen by rememberSaveable(clip.key) { mutableStateOf(false) }
    val expanded=fullscreen || LocalConfiguration.current.screenHeightDp<420
    var qualityMenu by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableIntStateOf(Player.STATE_IDLE) }
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val player=remember(clip.key) {
        ExoPlayer.Builder(context.applicationContext)
            .apply { if(localFile==null) setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(MediaClient.create()))) }
            .build()
    }
    fun prepare(position:Long=0L,play:Boolean=true,variant:Rendition=selected) {
        error=null
        player.setMediaItem(MediaItem.fromUri(if(localFile==null) Uri.parse(variant.url) else Uri.fromFile(localFile)),position.coerceAtLeast(0))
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
            if(event==Lifecycle.Event.ON_STOP) { positionMs=player.currentPosition; player.pause() }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        player.setPlaybackSpeed(speed)
        prepare(positionMs,positionMs==0L)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player) { while(true) { delay(500); positionMs=player.currentPosition } }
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
    Dialog(onDismissRequest={if(fullscreen) fullscreen=false else onClose()},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=!expanded)) {
        val window=(LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window,expanded) {
            val controller=window?.let{WindowCompat.getInsetsController(it,it.decorView)}
            if(expanded) {controller?.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;controller?.hide(WindowInsetsCompat.Type.systemBars())}
            onDispose {controller?.show(WindowInsetsCompat.Type.systemBars())}
        }
        Surface(modifier=if(expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth().padding(12.dp),
            shape=if(expanded) androidx.compose.ui.graphics.RectangleShape else MaterialTheme.shapes.large,
            color=if(expanded) Color.Black else MaterialTheme.colorScheme.surface,
            contentColor=if(expanded) Color.White else MaterialTheme.colorScheme.onSurface) {
            val controls=if(expanded) ButtonDefaults.textButtonColors(contentColor=Color.White) else ButtonDefaults.textButtonColors()
            Column((if(expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth()).safeDrawingPadding().padding(if(expanded) 6.dp else 12.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(if(expanded) "Fullscreen preview" else "Video preview",style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick=onClose,colors=controls){Text("Close")}
                }
                if(!expanded) Text(clip.title,style=MaterialTheme.typography.bodyMedium,maxLines=2)
                AndroidView(factory={ctx -> PlayerView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    useController=true
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    this.player=player
                }},update={it.player=player},
                    modifier=if(expanded) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().aspectRatio(16f/9))
                if(state==Player.STATE_BUFFERING && error==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { message ->
                    Text(message,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={prepare(player.currentPosition)},colors=controls){Text("Retry")}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Box {
                        TextButton(enabled=localFile==null,onClick={qualityMenu=true},colors=controls){Text("${selected.width}×${selected.height}")}
                        DropdownMenu(expanded=qualityMenu,onDismissRequest={qualityMenu=false}) {
                            options.forEach { option ->
                                DropdownMenuItem(text={Text("${option.width}×${option.height} · ${option.mime.substringAfter('/')}" )},onClick={
                                    val position=player.currentPosition
                                    val wasPlaying=player.playWhenReady
                                    selectedUrl=option.url
                                    qualityMenu=false
                                    prepare(position,wasPlaying,option)
                                })
                            }
                        }
                    }
                    Box {
                        TextButton(onClick={speedMenu=true},colors=controls){Text("${speed}x")}
                        DropdownMenu(expanded=speedMenu,onDismissRequest={speedMenu=false}) {
                            listOf(0.5f,0.75f,1f,1.25f,1.5f,2f).forEach { value ->
                                DropdownMenuItem(text={Text("${value}x")},onClick={
                                    speed=value; player.setPlaybackSpeed(value); speedMenu=false
                                })
                            }
                        }
                    }
                    if(LocalConfiguration.current.screenHeightDp>=420) TextButton(onClick={fullscreen=!fullscreen},colors=controls){Text(if(fullscreen)"Fit" else "Fullscreen")}
                }
                if(!expanded) {
                    Text(clip.provider.label+" · "+clip.creator,style=MaterialTheme.typography.bodySmall,maxLines=2)
                    Text(clip.license,style=MaterialTheme.typography.bodySmall)
                    if(onDownload!=null) TextButton(onClick={player.pause();onDownload()}){Text("Download")}
                    TextButton(onClick={
                        player.pause()
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }
                    }) { Text("Open source") }
                }
            }
        }
    }
}
