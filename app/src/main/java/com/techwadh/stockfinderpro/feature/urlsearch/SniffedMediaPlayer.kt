package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.Clock
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.ExoPlayerAssetLoader
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

internal data class PreparedSniffedMedia(
    override val file: File,
    val source: SniffedMedia,
    override val sha256: String,
    override val probe: RenderInputs.Probe,
    override val localBytes: Long
) : PreparedLocalMedia {
    override val sourceHost: String get() = source.displayHost
    override fun credits(): String =
        "Source page: ${source.referer}\nDetected media: ${source.url}\nType: ${source.kind.label}\nLocal SHA-256: $sha256"
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object SniffedMediaDownloader {
    fun buildClient(media: SniffedMedia): OkHttpClient =
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder().apply {
                    if (media.referer.isNotBlank()) header("Referer", media.referer)
                    if (media.origin.isNotBlank()) header("Origin", media.origin)
                    if (media.userAgent.isNotBlank()) header("User-Agent", media.userAgent)
                    if (media.cookies.isNotBlank()) header("Cookie", media.cookies)
                }.build()
                chain.proceed(req)
            }
            .build()

    suspend fun downloadToLocalMp4(
        context: Context,
        media: SniffedMedia,
        folder: File,
        onProgress: (String) -> Unit
    ): PreparedSniffedMedia {
        folder.mkdirs()
        val client = buildClient(media)

        if (media.kind == SniffedMediaKind.HLS || media.kind == SniffedMediaKind.DASH) {
            onProgress("Checking stream manifest...")
            val manifestBody = withContext(Dispatchers.IO) {
                client.newCall(Request.Builder().url(media.url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("Stream unavailable (HTTP ${resp.code})")
                    resp.body?.string().orEmpty()
                }
            }
            if (RuntimeMediaSniffer.isDrmManifest(manifestBody)) {
                error("DRM-protected stream skipped (DRM bypass is disabled).")
            }

            val output = File(folder, "sniffed_${System.currentTimeMillis()}.mp4")
            withContext(Dispatchers.Main.immediate) {
                val factory = DefaultMediaSourceFactory(OkHttpDataSource.Factory(client))
                val loader = ExoPlayerAssetLoader.Factory(
                    context,
                    DefaultDecoderFactory.Builder(context).build(),
                    Clock.DEFAULT,
                    factory
                )
                val item = MediaItem.Builder()
                    .setUri(media.url)
                    .setMimeType(media.kind.mimeType)
                    .build()
                val done = CompletableDeferred<Unit>()
                val transformer = Transformer.Builder(context)
                    .setAssetLoaderFactory(loader)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            done.complete(Unit)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            done.completeExceptionally(
                                IllegalStateException("Stream export failed (${exportException.errorCodeName})")
                            )
                        }
                    })
                    .build()

                var completed = false
                try {
                    transformer.start(EditedMediaItemCompat.wrap(item), output.absolutePath)
                    val holder = ProgressHolder()
                    withTimeout(600_000L) {
                        while (!done.isCompleted) {
                            val pct = if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                                "${holder.progress}%"
                            } else {
                                "${output.length() / (1024 * 1024)} MB"
                            }
                            onProgress("Converting ${media.kind.label} to MP4 · $pct")
                            delay(300)
                        }
                        done.await()
                    }
                    completed = true
                } finally {
                    if (!completed) runCatching { transformer.cancel() }
                }
            }
            return finalizeFile(output, media)
        } else {
            val ext = if (media.kind == SniffedMediaKind.WEBM) "webm" else "mp4"
            val output = File(folder, "sniffed_${System.currentTimeMillis()}.$ext")
            withContext(Dispatchers.IO) {
                onProgress("Downloading ${media.kind.label}...")
                client.newCall(Request.Builder().url(media.url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                    val body = resp.body ?: error("Empty response body")
                    val total = body.contentLength()
                    var downloaded = 0L
                    var lastReport = 0L
                    body.byteStream().use { input ->
                        output.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                if (n == 0) continue
                                out.write(buf, 0, n)
                                downloaded += n
                                val now = System.currentTimeMillis()
                                if (now - lastReport > 300) {
                                    lastReport = now
                                    val msg = if (total > 0) {
                                        val pct = ((downloaded * 100) / total).toInt()
                                        "Downloading · $pct% (${downloaded / (1024 * 1024)} MB)"
                                    } else {
                                        "Downloading · ${downloaded / (1024 * 1024)} MB"
                                    }
                                    onProgress(msg)
                                }
                            }
                            out.fd.sync()
                        }
                    }
                }
            }
            return finalizeFile(output, media)
        }
    }

    private suspend fun finalizeFile(output: File, media: SniffedMedia): PreparedSniffedMedia =
        withContext(Dispatchers.IO) {
            val len = output.length()
            check(len > 0L) { "Downloaded file is empty." }
            val sha = hashLocalMedia(output, len) ?: error("SHA-256 verification failed.")
            val probe = RenderInputs.probe(output)
            PreparedSniffedMedia(output, media, sha, probe, len)
        }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private object EditedMediaItemCompat {
    fun wrap(item: MediaItem) = androidx.media3.transformer.EditedMediaItem.Builder(item).build()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun SniffedMediaPlayerPanel(
    media: SniffedMedia,
    onClose: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val client = remember(media) { SniffedMediaDownloader.buildClient(media) }
    val player = remember(media) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(client)))
            .build()
    }
    var message by remember(player) { mutableStateOf("") }
    var loading by remember(player) { mutableStateOf(true) }
    var speed by remember(player) { mutableFloatStateOf(1f) }

    DisposableEffect(player, lifecycle) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                loading = false
                message = "Playback failed · ${error.errorCodeName}"
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                loading = playbackState == Player.STATE_BUFFERING
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(Uri.parse(media.url))
                .setMimeType(media.kind.mimeType)
                .build()
        )
        player.prepare()
        player.playWhenReady = true
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
            client.dispatcher.cancelAll()
        }
    }

    StudioPanel("Ad-free player (${media.kind.label})", "Close", onClose) {
        Text(
            media.displayHost,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0.5f, 1f, 1.5f, 2f).forEach { s ->
                FilterChip(
                    selected = speed == s,
                    onClick = {
                        speed = s
                        player.setPlaybackSpeed(s)
                    },
                    label = { Text("${s}x") }
                )
            }
        }
        if (message.isNotBlank()) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
