package com.techwadh.stockfinderpro.feature.urlsearch

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.media3.transformer.EditedMediaItem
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
import java.util.Locale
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

internal enum class DownloadTaskState { QUEUED, RUNNING, COMPLETED, FAILED }

internal data class SniffedDownloadTask(
    val id: String,
    val media: SniffedMedia,
    val title: String,
    val clipLabel: String = "",
    val state: DownloadTaskState = DownloadTaskState.QUEUED,
    val statusText: String = "Queued...",
    val result: PreparedSniffedMedia? = null
)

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

    suspend fun fetchHlsVariants(media: SniffedMedia): List<HlsVariant> = withContext(Dispatchers.IO) {
        if (media.kind != SniffedMediaKind.HLS) return@withContext emptyList()
        val client = buildClient(media)
        val body = client.newCall(Request.Builder().url(media.url).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            resp.body?.string().orEmpty()
        }
        if (RuntimeMediaSniffer.isDrmManifest(body)) return@withContext emptyList()
        RuntimeMediaSniffer.parseHlsMasterVariants(media.url, body)
    }

    suspend fun downloadToLocalMp4(
        context: Context,
        media: SniffedMedia,
        folder: File,
        clipStartMs: Long? = null,
        clipEndMs: Long? = null,
        onProgress: (String) -> Unit
    ): PreparedSniffedMedia {
        folder.mkdirs()
        val client = buildClient(media)
        val isClipped = clipStartMs != null && clipEndMs != null && clipEndMs > clipStartMs

        if (media.kind == SniffedMediaKind.HLS || media.kind == SniffedMediaKind.DASH || isClipped) {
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
                val itemBuilder = MediaItem.Builder()
                    .setUri(media.url)
                    .setMimeType(media.kind.mimeType)
                if (isClipped) {
                    itemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clipStartMs!!)
                            .setEndPositionMs(clipEndMs!!)
                            .build()
                    )
                }
                val item = itemBuilder.build()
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
                                IllegalStateException("Export failed (${exportException.errorCodeName})")
                            )
                        }
                    })
                    .build()

                var completed = false
                try {
                    transformer.start(EditedMediaItem.Builder(item).build(), output.absolutePath)
                    val holder = ProgressHolder()
                    withTimeout(600_000L) {
                        while (!done.isCompleted) {
                            val pct = if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                                "${holder.progress}%"
                            } else {
                                "${output.length() / (1024 * 1024)} MB"
                            }
                            val label = if (isClipped) "Trimming clip to MP4" else "Converting ${media.kind.label} to MP4"
                            onProgress("$label · $pct")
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

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun SniffedMediaPlayerPanel(
    media: SniffedMedia,
    subtitles: List<SniffedSubtitle> = emptyList(),
    onQueueClipDownload: ((SniffedMedia, Long, Long) -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(appContext) { appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val client = remember(media) { SniffedMediaDownloader.buildClient(media) }
    val player = remember(media) {
        ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(client)))
            .build()
    }

    var message by remember(player) { mutableStateOf("") }
    var loading by remember(player) { mutableStateOf(true) }
    var speed by remember(player) { mutableFloatStateOf(1f) }
    var fullscreen by remember(player) { mutableStateOf(false) }
    var gestureBanner by remember(player) { mutableStateOf("") }
    var subEnabled by remember(player) { mutableStateOf(subtitles.isNotEmpty()) }

    var markInMs by remember(player) { mutableStateOf<Long?>(null) }
    var markOutMs by remember(player) { mutableStateOf<Long?>(null) }

    LaunchedEffect(gestureBanner) {
        if (gestureBanner.isNotBlank()) {
            delay(1100)
            gestureBanner = ""
        }
    }

    LaunchedEffect(fullscreen) {
        activity?.requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(player, lifecycle, subEnabled) {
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

        val currentPos = player.currentPosition.coerceAtLeast(0L)
        val builder = MediaItem.Builder()
            .setUri(Uri.parse(media.url))
            .setMimeType(media.kind.mimeType)
        if (subEnabled && subtitles.isNotEmpty()) {
            val subConfigs = subtitles.map { s ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.url))
                    .setMimeType(s.mimeType)
                    .setLabel(s.label)
                    .setSelectionFlags(androidx.media3.common.C.SELECTION_FLAG_DEFAULT)
                    .build()
            }
            builder.setSubtitleConfigurations(subConfigs)
        }
        player.setMediaItem(builder.build())
        if (currentPos > 0L) player.seekTo(currentPos)
        player.prepare()
        player.playWhenReady = true

        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
        }
    }

    DisposableEffect(player) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            player.release()
            client.dispatcher.cancelAll()
        }
    }

    @Composable
    fun VideoSurface(surfaceModifier: Modifier) {
        Box(
            surfaceModifier
                .background(Color.Black)
                .pointerInput(player) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val isLeft = offset.x < size.width / 2f
                            val delta = if (isLeft) -10_000L else 10_000L
                            val target = (player.currentPosition + delta).coerceAtLeast(0L)
                            player.seekTo(target)
                            gestureBanner = if (isLeft) "-10s" else "+10s"
                        }
                    )
                }
                .pointerInput(player) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val isLeft = change.position.x < size.width / 2f
                        if (isLeft) {
                            val win = activity?.window ?: return@detectVerticalDragGestures
                            val lp = win.attributes
                            val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                            val next = (cur - dragAmount / 600f).coerceIn(0.05f, 1f)
                            lp.screenBrightness = next
                            win.attributes = lp
                            gestureBanner = "Brightness ${(next * 100).toInt()}%"
                        } else {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val step = if (dragAmount < -18f) 1 else if (dragAmount > 18f) -1 else 0
                            if (step != 0) {
                                val nextVol = (curVol + step).coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                gestureBanner = "Volume ${(nextVol * 100) / maxVol}%"
                            }
                        }
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize()
            )
            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White, trackColor = Color.White.copy(alpha = 0.16f))
            }
            if (gestureBanner.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                ) {
                    Text(
                        gestureBanner,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            OutlinedButton(
                shape = MaterialTheme.shapes.medium,
                onClick = { fullscreen = !fullscreen },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Text(if (fullscreen) "Exit Full" else "Fullscreen", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            VideoSurface(Modifier.fillMaxSize())
        }
    }

    StudioPanel("Ad-free player (${media.kind.label})", "Close", onClose) {
        Text(
            "${media.displayHost} · Double-tap L/R ±10s · Swipe L/R Brightness/Vol",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!fullscreen) {
            VideoSurface(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        // Speed & Subtitle controls
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0.5f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                FilterChip(
                    selected = speed == s,
                    onClick = {
                        speed = s
                        player.setPlaybackSpeed(s)
                    },
                    label = { Text("${s}x") },
                    shape = MaterialTheme.shapes.medium,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
            if (subtitles.isNotEmpty()) {
                FilterChip(
                    selected = subEnabled,
                    onClick = { subEnabled = !subEnabled },
                    label = { Text("CC (${subtitles.size})") },
                    shape = MaterialTheme.shapes.medium,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        // Live Stream Trim controls (Set IN / Set OUT / Download Clip)
        if (onQueueClipDownload != null) {
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val inStr = markInMs?.let { formatMs(it) } ?: "--:--"
                    val outStr = markOutMs?.let { formatMs(it) } ?: "--:--"
                    val validClip = markInMs != null && markOutMs != null && markOutMs!! > markInMs!!
                    val lenStr = if (validClip) " · ${(markOutMs!! - markInMs!!) / 1000}s clip" else ""
                    Text("Live Stream Trim: IN $inStr · OUT $outStr$lenStr", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { markInMs = player.currentPosition.coerceAtLeast(0L) },
                            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                        ) { Text("Set IN") }
                        OutlinedButton(
                            onClick = { markOutMs = player.currentPosition.coerceAtLeast(0L) },
                            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                        ) { Text("Set OUT") }
                        Button(
                            enabled = validClip,
                            onClick = {
                                onQueueClipDownload(media, markInMs!!, markOutMs!!)
                            },
                            modifier = Modifier.weight(1.3f), shape = MaterialTheme.shapes.medium
                        ) { Text("Clip MP4") }
                    }
                }
            }
        }

        if (message.isNotBlank()) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

internal class SniffedDownloadKeepAliveWorker(
    appContext: android.content.Context,
    workerParams: androidx.work.WorkerParameters
) : androidx.work.Worker(appContext, workerParams) {
    override fun doWork(): Result = Result.success()
}

internal class SniffedDownloadForegroundService : android.app.Service() {
    private var currentTaskId: String = ""

    override fun onBind(intent: android.content.Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val action = intent?.action.orEmpty()
        if (action == ACTION_CANCEL) {
            val cancelId = intent?.getStringExtra(EXTRA_TASK_ID).orEmpty().ifBlank { currentTaskId }
            if (cancelId.isNotBlank()) {
                cancelledTaskIds.add(cancelId)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val taskId = intent?.getStringExtra(EXTRA_TASK_ID).orEmpty()
        if (taskId.isNotBlank()) {
            currentTaskId = taskId
            cancelledTaskIds.remove(taskId)
        }
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Downloading media" }
        val status = intent?.getStringExtra(EXTRA_STATUS).orEmpty().ifBlank { "Downloading..." }
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, -1) ?: -1

        val notification = buildNotification(taskId.ifBlank { currentTaskId }, title, status, progress)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    private fun buildNotification(taskId: String, title: String, status: String, progress: Int): android.app.Notification {
        val cancelIntent = android.content.Intent(this, SniffedDownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val cancelPendingIntent = android.app.PendingIntent.getService(
            this,
            NOTIFICATION_ID + 1,
            cancelIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )

        val builder = androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(status)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)

        if (progress in 0..100) {
            builder.setProgress(100, progress, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun ensureChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val mgr = getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val channel = android.app.NotificationChannel(
                CHANNEL_ID,
                "Media Downloads",
                android.app.NotificationManager.IMPORTANCE_LOW
            )
            mgr.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "sfp_sniffed_downloads_fg"
        private const val NOTIFICATION_ID = 7901
        private const val ACTION_CANCEL = "com.techwadh.stockfinderpro.action.CANCEL_SNIFFED_DOWNLOAD"
        private const val EXTRA_TASK_ID = "extra_task_id"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_STATUS = "extra_status"
        private const val EXTRA_PROGRESS = "extra_progress"

        @Volatile
        private var cancelledTaskIds = mutableSetOf<String>()

        fun isCancelled(taskId: String): Boolean = cancelledTaskIds.contains(taskId)

        fun clearCancelled(taskId: String) {
            cancelledTaskIds.remove(taskId)
        }

        fun updateOrStart(context: android.content.Context, taskId: String, title: String, status: String, progress: Int = -1) {
            runCatching {
                val workReq = androidx.work.OneTimeWorkRequestBuilder<SniffedDownloadKeepAliveWorker>().build()
                androidx.work.WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork("sniffed_dl_$taskId", androidx.work.ExistingWorkPolicy.REPLACE, workReq)
            }
            runCatching {
                val intent = android.content.Intent(context.applicationContext, SniffedDownloadForegroundService::class.java).apply {
                    putExtra(EXTRA_TASK_ID, taskId)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_STATUS, status)
                    putExtra(EXTRA_PROGRESS, progress)
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    context.applicationContext.startForegroundService(intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            }
        }

        fun stop(context: android.content.Context, taskId: String? = null) {
            if (taskId != null) {
                cancelledTaskIds.remove(taskId)
                runCatching {
                    androidx.work.WorkManager.getInstance(context.applicationContext).cancelUniqueWork("sniffed_dl_$taskId")
                }
            }
            runCatching {
                val stopIntent = android.content.Intent(context.applicationContext, SniffedDownloadForegroundService::class.java)
                context.applicationContext.stopService(stopIntent)
            }
        }
    }
}
