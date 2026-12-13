package com.techwadh.stockfinderpro.feature.player

import android.content.Intent
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import android.content.res.Configuration
import android.net.Uri
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.techwadh.stockfinderpro.R
import com.techwadh.stockfinderpro.core.media.*
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.Rendition
import kotlinx.coroutines.delay
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun ClipPreview(clip:Footage,localFile:File?=null,onDownload:((Rendition)->Unit)?=null,trim:TrimRequest?=null,showSource:Boolean=true,onClose:()->Unit) {
    val context=LocalContext.current
    val options=remember(clip.key,localFile) { if(localFile!=null) clip.renditions.take(1) else PreviewPolicy.options(clip) }
    if(options.isEmpty()) {
        AlertDialog(shape=MaterialTheme.shapes.extraLarge,containerColor=MaterialTheme.colorScheme.surface,onDismissRequest=onClose,title={Text("Preview unavailable")},
            text={Text("No supported rendition was provided. Open the source page to view this video.")},
            confirmButton={TextButton(onClick={
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }
            },shape=MaterialTheme.shapes.medium){Text("Open source")}},dismissButton={TextButton(onClick=onClose,shape=MaterialTheme.shapes.medium){Text("Close")}})
        return
    }

    var selectedUrl by rememberSaveable(clip.key,localFile?.path) {
        mutableStateOf(requireNotNull(PreviewPolicy.initial(options)).url)
    }
    val selected=options.firstOrNull{it.url==selectedUrl} ?: options.first()
    var speed by rememberSaveable(clip.key) { mutableStateOf(1f) }
    var positionMs by rememberSaveable(clip.key) { mutableLongStateOf(trim?.startMs ?: 0L) }
    var shouldPlay by rememberSaveable(clip.key) { mutableStateOf(trim==null) }
    var inMs by rememberSaveable(clip.key){mutableLongStateOf(trim?.startMs?:0L)}
    var rangeSeconds by rememberSaveable(clip.key){mutableIntStateOf(trim?.seconds?:1)}
    var durationMs by remember{mutableLongStateOf(0L)}
    var seekable by remember{mutableStateOf(false)}
    var rangePlaying by remember{mutableStateOf(false)}
    var trimNotice by remember{mutableStateOf("")}
    val outMs=inMs+rangeSeconds*1000L
    val validTrim=TrimPolicy.valid(inMs,rangeSeconds,durationMs)
    fun stamp(ms:Long)=String.format(java.util.Locale.ROOT,"%.3f",ms/1000.0).trimEnd('0').trimEnd('.')+"s"
    var fullscreen by rememberSaveable(clip.key) { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableIntStateOf(Player.STATE_IDLE) }
    val configuration=LocalConfiguration.current
    val landscape=configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
    val lifecycle=LocalLifecycleOwner.current.lifecycle

    // One player for the lifetime of this preview; orientation does not key or prepare it.
    val player=remember(clip.key,localFile?.path) {
        ExoPlayer.Builder(context.applicationContext)
            .apply { if(localFile==null) setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(MediaClient.create()))) }
            .build()
    }
    fun prepare(position:Long=0L,play:Boolean=true,variant:Rendition=selected) {
        error=null
        durationMs=0L;seekable=false;rangePlaying=false
        player.setMediaItem(MediaItem.fromUri(if(localFile==null) Uri.parse(variant.url) else Uri.fromFile(localFile)),position.coerceAtLeast(0))
        player.prepare()
        player.playWhenReady=play
    }
    DisposableEffect(player,lifecycle) {
        val listener=object:Player.Listener {
            override fun onPlaybackStateChanged(playbackState:Int) { state=playbackState }
            override fun onPlayWhenReadyChanged(playWhenReady:Boolean,reason:Int) { shouldPlay=playWhenReady }
            override fun onPlayerError(playbackError:PlaybackException) {
                error="Playback failed ("+playbackError.errorCodeName+"). Retry or choose another quality."
            }
        }
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_STOP) {
                positionMs=player.currentPosition
                player.pause()
            }
        }
        val resumePlaying=shouldPlay
        player.addListener(listener)
        lifecycle.addObserver(observer)
        player.setPlaybackSpeed(speed)
        prepare(positionMs,resumePlaying)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player,lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
        while(true) {
            delay(if(trim!=null&&player.isPlaying)80L else 500L)
            positionMs=player.currentPosition
            durationMs=player.duration.takeIf{it>0}?:0L
            seekable=player.isCurrentMediaItemSeekable
            if(rangePlaying&&(positionMs>=inMs+rangeSeconds*1000L||player.playbackState==Player.STATE_ENDED)){
                player.pause();rangePlaying=false
            }
        }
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
    LaunchedEffect(landscape) {
        qualityMenu=false
        speedMenu=false
    }

    // One Activity-root host, with stable player and texture across rotations.
    BoxWithConstraints(Modifier.fillMaxSize().zIndex(10f),contentAlignment=Alignment.Center) {
        val auto=PlayerLayoutPolicy.autoFullscreen(landscape,maxWidth.value,maxHeight.value)
        val expanded=PlayerLayoutPolicy.expanded(fullscreen,landscape,maxWidth.value,maxHeight.value)
        BackHandler { if(fullscreen&&!auto) fullscreen=false else onClose() }
        val window=context.findActivity()?.window
        val controller=remember(window) { window?.let{WindowCompat.getInsetsController(it,it.decorView)} }
        DisposableEffect(controller,expanded) {
            val oldLightStatus=controller?.isAppearanceLightStatusBars
            val oldLightNav=controller?.isAppearanceLightNavigationBars
            val oldBehavior=controller?.systemBarsBehavior
            if(expanded) {
                controller?.isAppearanceLightStatusBars=false
                controller?.isAppearanceLightNavigationBars=false
                controller?.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose {
                if(expanded) {
                    controller?.show(WindowInsetsCompat.Type.systemBars())
                    if(oldLightStatus!=null) controller?.isAppearanceLightStatusBars=oldLightStatus
                    if(oldLightNav!=null) controller?.isAppearanceLightNavigationBars=oldLightNav
                    if(oldBehavior!=null) controller?.systemBarsBehavior=oldBehavior
                }
            }
        }
        Box(Modifier.matchParentSize().background(if(expanded) Color.Black else Color.Black.copy(alpha=0.60f))
            .clickable(interactionSource=remember{MutableInteractionSource()},indication=null,onClick={}))
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),contentAlignment=Alignment.Center) {
            val panelWidth=minOf((maxWidth-24.dp).coerceAtLeast(1.dp),460.dp)
            val panelHeight=minOf((maxHeight-24.dp).coerceAtLeast(1.dp),panelWidth*9f/16f+(if(trim!=null)300.dp else 220.dp))
            Surface(modifier=(if(expanded) Modifier.fillMaxSize() else Modifier.width(panelWidth).height(panelHeight)).clipToBounds(),
                shape=if(expanded) RectangleShape else MaterialTheme.shapes.extraLarge,
                color=if(expanded) Color.Black else MaterialTheme.colorScheme.surface,
                contentColor=if(expanded) Color.White else MaterialTheme.colorScheme.onSurface) {
                val controls=if(expanded) ButtonDefaults.textButtonColors(contentColor=Color.White) else ButtonDefaults.textButtonColors()
                Column(Modifier.fillMaxSize().padding(if(expanded) 4.dp else 10.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text(if(expanded) clip.title else if(trim!=null)"Trim footage" else "Video preview",modifier=Modifier.weight(1f),
                            style=if(expanded) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                            maxLines=1,overflow=TextOverflow.Ellipsis)
                        TextButton(onClick=onClose,colors=controls,shape=MaterialTheme.shapes.medium){Text("Close")}
                    }
                    if(!expanded) Text(clip.title,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)

                    // Same AndroidView call site and texture surface in both layouts.
                    AndroidView(factory={ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.sfp_preview_player,FrameLayout(ctx),false) as PlayerView).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            useController=true
                            setShowNextButton(false)
                            setShowPreviousButton(false)
                            this.player=player
                        }
                    },update={view -> if(view.player!==player) view.player=player},
                        modifier=Modifier.fillMaxWidth().weight(1f).clipToBounds())

                    if(state==Player.STATE_BUFFERING && error==null) LinearProgressIndicator(Modifier.fillMaxWidth(),color=if(expanded) Color.White else MaterialTheme.colorScheme.primary,trackColor=if(expanded) Color.White.copy(alpha=0.16f) else MaterialTheme.colorScheme.surfaceVariant)
                    error?.let { message ->
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(message,modifier=Modifier.weight(1f),
                                color=if(expanded) Color.White else MaterialTheme.colorScheme.error,
                                style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                            TextButton(onClick={prepare(player.currentPosition)},colors=controls,shape=MaterialTheme.shapes.medium){Text("Retry")}
                        }
                    }
                    if(trim!=null){
                        Text("IN "+stamp(inMs)+" · OUT "+stamp(outMs)+" · "+rangeSeconds+"s",style=MaterialTheme.typography.labelLarge,color=if(expanded) Color.White else MaterialTheme.colorScheme.primary,maxLines=1)
                        Text("Position "+stamp(positionMs)+" / "+(if(durationMs>0)stamp(durationMs) else "…")+" · whole-second scene length",style=MaterialTheme.typography.labelSmall,color=if(expanded) Color.White.copy(alpha=0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            TextButton(enabled=durationMs>0&&positionMs>=0&&positionMs+1000<=durationMs&&error==null,onClick={
                                player.pause();rangePlaying=false
                                inMs=player.currentPosition.coerceIn(0L,durationMs-1000L)
                                rangeSeconds=minOf(rangeSeconds,((durationMs-inMs)/1000L).coerceAtMost(300L).toInt())
                                trimNotice=""
                            },modifier=Modifier.weight(1f),colors=controls,shape=MaterialTheme.shapes.medium,contentPadding=PaddingValues(2.dp)){Text("Set IN",maxLines=1)}
                            TextButton(enabled=durationMs>0&&error==null,onClick={
                                player.pause();rangePlaying=false
                                val value=TrimPolicy.endSeconds(inMs,player.currentPosition,durationMs)
                                if(value==null)trimNotice="OUT must give a valid 1–300s range." else {rangeSeconds=value;trimNotice=""}
                            },modifier=Modifier.weight(1f),colors=controls,shape=MaterialTheme.shapes.medium,contentPadding=PaddingValues(2.dp)){Text("Set OUT",maxLines=1)}
                            TextButton(enabled=validTrim&&seekable&&error==null,onClick={
                                player.seekTo(inMs);rangePlaying=true;player.play()
                            },modifier=Modifier.weight(1f),colors=controls,shape=MaterialTheme.shapes.medium,contentPadding=PaddingValues(2.dp)){Text("Play range",maxLines=1)}
                        }
                        if(trimNotice.isNotBlank())Text(trimNotice,style=MaterialTheme.typography.labelSmall)
                        else if(durationMs>0&&!seekable)Text("Source is not seekable; use playback to mark points.",style=MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            TextButton(onClick={player.pause();rangePlaying=false;inMs=trim.startMs;rangeSeconds=trim.seconds;trimNotice=""},colors=controls,shape=MaterialTheme.shapes.medium,modifier=Modifier.weight(1f)){Text("Reset")}
                            Button(enabled=validTrim&&error==null,onClick={
                                player.pause();rangePlaying=false;trim.apply(inMs,rangeSeconds,durationMs);onClose()
                            },modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium,contentPadding=PaddingValues(4.dp)){Text("Apply range",maxLines=1)}
                        }
                    } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                        Box {
                            if(localFile==null) TextButton(onClick={qualityMenu=true},colors=controls,shape=MaterialTheme.shapes.medium){Text("${selected.width}×${selected.height}")}
                            else Text("${selected.width}×${selected.height}",modifier=Modifier.padding(horizontal=8.dp),style=MaterialTheme.typography.labelMedium)
                            DropdownMenu(expanded=qualityMenu,onDismissRequest={qualityMenu=false}) {
                                options.forEach { option ->
                                    DropdownMenuItem(text={Text("${option.width}×${option.height} · ${option.mime.substringAfter('/')}")},onClick={
                                        val position=player.currentPosition
                                        val playing=player.playWhenReady
                                        selectedUrl=option.url
                                        qualityMenu=false
                                        if(option.url!=selected.url) prepare(position,playing,option)
                                    })
                                }
                            }
                        }
                        Box {
                            TextButton(onClick={speedMenu=true},colors=controls,shape=MaterialTheme.shapes.medium){Text("${speed}x")}
                            DropdownMenu(expanded=speedMenu,onDismissRequest={speedMenu=false}) {
                                listOf(0.5f,0.75f,1f,1.25f,1.5f,2f).forEach { value ->
                                    DropdownMenuItem(text={Text("${value}x")},onClick={
                                        speed=value;player.setPlaybackSpeed(value);speedMenu=false
                                    })
                                }
                            }
                        }
                        if(!auto) TextButton(onClick={fullscreen=!fullscreen},colors=controls,shape=MaterialTheme.shapes.medium){Text(if(fullscreen)"Exit full" else "Fullscreen")}
                        if(expanded&&onDownload!=null) TextButton(onClick={player.pause();onDownload(selected)},colors=controls,shape=MaterialTheme.shapes.medium){Text(if(clip.provider==com.techwadh.stockfinderpro.providers.Provider.PEXELS)"Save asset" else "Download")}
                    }
                    if(!expanded&&trim==null&&showSource) {
                        Text(clip.provider.label+" · "+clip.creator,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(clip.license,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    if(!expanded&&trim==null&&(onDownload!=null||showSource)) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        if(onDownload!=null) TextButton(onClick={player.pause();onDownload(selected)},shape=MaterialTheme.shapes.medium){Text(if(clip.provider==com.techwadh.stockfinderpro.providers.Provider.PEXELS)"Save asset" else "Download")}
                        if(showSource)TextButton(onClick={
                            player.pause()
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(clip.sourceUrl))) }
                        },shape=MaterialTheme.shapes.medium){Text("Open source")}
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity():Activity?=when(this) {
    is Activity -> this
    is ContextWrapper -> if(baseContext===this) null else baseContext.findActivity()
    else -> null
}
