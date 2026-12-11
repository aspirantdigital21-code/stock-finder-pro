package com.techwadh.stockfinderpro.feature.urlsearch

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techwadh.stockfinderpro.feature.studio.StudioPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

private const val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SourceBrowserPanel(
    page: HttpUrl,
    onClose: () -> Unit,
    onHandoff: (BrowserMediaDeclaration) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var searchEngine by remember { mutableStateOf(WebSearchEngine.BRAVE) }
    var addressInput by remember(page) { mutableStateOf(page.toString()) }
    var currentUrl by remember(page) { mutableStateOf(page.toString()) }
    var status by remember(page) { mutableStateOf("") }
    var loading by remember(page) { mutableStateOf(true) }
    var canBack by remember(page) { mutableStateOf(false) }
    var dead by remember(page) { mutableStateOf(false) }

    var adShield by remember(page) { mutableStateOf(true) }
    var desktopMode by remember(page) { mutableStateOf(false) }
    val filterEnabled = remember(page) { AtomicBoolean(true) }
    val blocked = remember(page) { AtomicInteger(0) }
    var blockedCount by remember(page) { mutableIntStateOf(0) }
    var customBlockInput by remember { mutableStateOf("") }

    val detectedMap = remember(page) { ConcurrentHashMap<String, SniffedMedia>() }
    val subtitleMap = remember(page) { ConcurrentHashMap<String, SniffedSubtitle>() }
    var detectedList by remember(page) { mutableStateOf<List<SniffedMedia>>(emptyList()) }
    var subtitleList by remember(page) { mutableStateOf<List<SniffedSubtitle>>(emptyList()) }

    var showDetectedSheet by remember(page) { mutableStateOf(false) }
    var showDownloadsSheet by remember(page) { mutableStateOf(false) }
    var showSettingsSheet by remember(page) { mutableStateOf(false) }
    var showHomeSheet by remember(page) { mutableStateOf(false) }

    var variantParent by remember(page) { mutableStateOf<SniffedMedia?>(null) }
    var variantsLoading by remember(page) { mutableStateOf(false) }
    var variantOptions by remember(page) { mutableStateOf<List<HlsVariant>>(emptyList()) }

    var activePlayerMedia by remember(page) { mutableStateOf<SniffedMedia?>(null) }
    var customWebFullscreenView by remember(page) { mutableStateOf<View?>(null) }
    var customWebFullscreenCallback by remember(page) { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var downloadTasks by remember(page) { mutableStateOf<List<SniffedDownloadTask>>(emptyList()) }
    var pendingSaveMedia by remember(page) { mutableStateOf<PreparedSniffedMedia?>(null) }
    var editingMedia by remember(page) { mutableStateOf<PreparedSniffedMedia?>(null) }
    var audioMedia by remember(page) { mutableStateOf<PreparedSniffedMedia?>(null) }

    val sessionFolder = remember(page) { File(appContext.cacheDir, "sniffed_${UUID.randomUUID()}") }
    val saveSafLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        val ready = pendingSaveMedia
        if (uri != null && ready != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        appContext.contentResolver.openOutputStream(uri)?.use { out ->
                            ready.file.inputStream().use { it.copyTo(out) }
                        } ?: error("Unable to open destination file.")
                    }
                    status = "Saved MP4 to device."
                }.onFailure {
                    status = "Save failed: ${it.message}"
                }
            }
        }
    }

    // Background Download Queue Worker
    LaunchedEffect(page) {
        while (true) {
        val running = downloadTasks.any { it.state == DownloadTaskState.RUNNING }
        if (running) { delay(300); continue }
        val next = downloadTasks.firstOrNull { it.state == DownloadTaskState.QUEUED }; if (next == null) { delay(300); continue }

        downloadTasks = downloadTasks.map {
                SniffedDownloadForegroundService.clearCancelled(next.id)
                SniffedDownloadForegroundService.updateOrStart(appContext, next.id, next.title, "Starting...", -1)
            if (it.id == next.id) it.copy(state = DownloadTaskState.RUNNING, statusText = "Starting...") else it
        }
        val parts = next.clipLabel.split("-")
        val clipStart = parts.getOrNull(0)?.toLongOrNull()
        val clipEnd = parts.getOrNull(1)?.toLongOrNull()

        runCatching {
            SniffedMediaDownloader.downloadToLocalMp4(
                appContext,
                next.media,
                sessionFolder,
                clipStartMs = clipStart,
                clipEndMs = clipEnd
            ) { msg ->
                downloadTasks = downloadTasks.map {
                                    if (SniffedDownloadForegroundService.isCancelled(next.id)) {
                                        throw IllegalStateException("Download cancelled")
                                    }
                                    val pct = Regex("(\\d{1,3})%").find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100) ?: -1
                                    SniffedDownloadForegroundService.updateOrStart(appContext, next.id, next.title, msg, pct)
                    if (it.id == next.id) it.copy(statusText = msg) else it
                }
            }
        }.onSuccess { ready ->
                                runCatching { BrowserTransferBridge.recordCompleted(appContext, next.id, next.title, next.media.referer.ifBlank { next.media.url }, next.clipLabel, ready.file) }
            downloadTasks = downloadTasks.map {
                if (it.id == next.id) it.copy(
                    state = DownloadTaskState.COMPLETED,
                    statusText = "Ready (${ready.localBytes / (1024 * 1024)} MB)",
                    result = ready
                ) else it
            }
        }.onFailure { err ->
            downloadTasks = downloadTasks.map {
                if (it.id == next.id) it.copy(
                    state = DownloadTaskState.FAILED,
                    statusText = err.message ?: "Download failed"
                ) else it
            }
        }
    }

    }

    fun enqueueDownload(media: SniffedMedia, clipStartMs: Long? = null, clipEndMs: Long? = null) {
        val clipTag = if (clipStartMs != null && clipEndMs != null) "$clipStartMs-$clipEndMs" else ""
        val titleSuffix = if (clipTag.isNotBlank()) " (Clip ${(clipEndMs!! - clipStartMs!!) / 1000}s)" else ""
        val task = SniffedDownloadTask(
            id = UUID.randomUUID().toString(),
            media = media,
            title = "${media.kind.label} · ${media.displayName}$titleSuffix",
            clipLabel = clipTag
        )
        downloadTasks = downloadTasks + task
        status = "Added to Downloads queue."
    }

    LaunchedEffect(page) {
        while (true) {
            delay(400)
            blockedCount = blocked.get()
            val latestMedia = detectedMap.values.toList()
            if (latestMedia.size != detectedList.size) detectedList = latestMedia
            val latestSubs = subtitleMap.values.toList()
            if (latestSubs.size != subtitleList.size) subtitleList = latestSubs
        }
    }

    DisposableEffect(sessionFolder) {
        onDispose { runCatching { sessionFolder.deleteRecursively() } }
    }

    fun recordMedia(mediaUrl: String, kind: SniffedMediaKind, refererUrl: String, ua: String) {
        val cleanUrl = mediaUrl.trim()
        if (cleanUrl.isBlank() || detectedMap.containsKey(cleanUrl)) return
        val originStr = runCatching {
            val u = Uri.parse(refererUrl)
            if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}" else ""
        }.getOrDefault("")
        val cookies = runCatching { CookieManager.getInstance().getCookie(cleanUrl).orEmpty() }.getOrDefault("")
        detectedMap[cleanUrl] = SniffedMedia(
            url = cleanUrl,
            kind = kind,
            referer = refererUrl,
            userAgent = ua,
            cookies = cookies,
            origin = originStr
        )
    }

    val view = remember(page) {
        WebView(context).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            val mobileUa = settings.userAgentString.orEmpty()
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mediaPlaybackRequiresUserGesture = false
                safeBrowsingEnabled = true
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null) {
                        customWebFullscreenView = view
                        customWebFullscreenCallback = callback
                    }
                }

                override fun onHideCustomView() {
                    customWebFullscreenView = null
                    customWebFullscreenCallback?.onCustomViewHidden()
                    customWebFullscreenCallback = null
                }

                override fun onPermissionRequest(request: PermissionRequest) {
                    request.deny()
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    callback?.invoke(origin, false, false)
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val reqUrl = request.url?.toString().orEmpty()
                    val currentHost = runCatching { Uri.parse(currentUrl).host }.getOrNull() ?: page.host

                    if (filterEnabled.get() &&
                        RuntimeAdBlocker.shouldBlock(currentHost, reqUrl, request.isForMainFrame)
                    ) {
                        blocked.incrementAndGet()
                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
                    }

                    if (request.method.equals("GET", ignoreCase = true)) {
                        val accept = request.requestHeaders["Accept"]
                        val dest = request.requestHeaders["Sec-Fetch-Dest"]
                        val kind = RuntimeMediaSniffer.classify(reqUrl, accept, dest)
                        if (kind != null) {
                            val ref = request.requestHeaders["Referer"] ?: currentUrl
                            val ua = request.requestHeaders["User-Agent"] ?: (if (desktopMode) DESKTOP_UA else mobileUa)
                            recordMedia(reqUrl, kind, ref, ua)
                        } else {
                            val sub = RuntimeMediaSniffer.classifySubtitle(reqUrl)
                            if (sub != null) subtitleMap[reqUrl] = sub
                        }
                    }
                    return null
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val scheme = request.url?.scheme?.lowercase().orEmpty()
                    if (scheme !in listOf("https", "http", "about", "blob", "data")) {
                        blocked.incrementAndGet()
                        return true
                    }
                    val targetUrl = request.url?.toString().orEmpty()
                    val targetHost = request.url?.host.orEmpty()
                    if (filterEnabled.get() && RuntimeAdBlocker.shouldBlock(page.host, targetUrl, request.isForMainFrame)) {
                        blocked.incrementAndGet()
                        status = "Blocked ad redirect ($targetHost)."
                        return true
                    }
                    return false
                }

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    loading = true
                    if (url != currentUrl) {
                        detectedMap.clear()
                        subtitleMap.clear()
                        detectedList = emptyList()
                        subtitleList = emptyList()
                    }
                    currentUrl = url
                    addressInput = url
                    status = ""
                }

                override fun onPageFinished(view: WebView, url: String) {
                    loading = false
                    canBack = view.canGoBack()
                    currentUrl = url
                    addressInput = url
                    val scanJs = """
                        (function(){
                          var found=[];
                          document.querySelectorAll('video, source').forEach(function(el){
                            var s = el.currentSrc || el.src || el.getAttribute('src');
                            if(s && s.indexOf('http')===0) found.push(s);
                          });
                          return JSON.stringify(found);
                        })();
                    """.trimIndent()
                    val activeUa = if (desktopMode) DESKTOP_UA else mobileUa
                    view.evaluateJavascript(scanJs) { rawJson ->
                        runCatching {
                            val decoded = org.json.JSONTokener(rawJson).nextValue() as? String ?: return@runCatching
                            val arr = JSONArray(decoded)
                            for (i in 0 until arr.length()) {
                                val u = arr.optString(i)
                                val kind = RuntimeMediaSniffer.classify(u) ?: SniffedMediaKind.VIDEO
                                recordMedia(u, kind, url, activeUa)
                            }
                        }
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (request.isForMainFrame) {
                        loading = false
                        status = "Page load issue (${error.description})."
                    }
                }

                override fun onReceivedSslError(
                    view: WebView,
                    handler: SslErrorHandler,
                    error: SslError
                ) {
                    handler.cancel()
                    loading = false
                    status = "Secure connection rejected."
                }

                override fun onRenderProcessGone(
                    view: WebView,
                    detail: RenderProcessGoneDetail
                ): Boolean {
                    dead = true
                    loading = false
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.destroy()
                    status = "Browser renderer stopped. Close and reopen."
                    return true
                }
            }

            setDownloadListener { url, userAgent, _, mimeType, _ ->
                val kind = RuntimeMediaSniffer.classify(url, mimeType, "video") ?: SniffedMediaKind.MP4
                recordMedia(url, kind, currentUrl, userAgent.orEmpty())
                showDetectedSheet = true
            }
        }
    }

    fun navigateTo(inputText: String) {
        if (dead) return
        focus.clearFocus()
        val target = RuntimeMediaSniffer.resolveOmniboxUrl(inputText, searchEngine)
        addressInput = target
        view.loadUrl(target)
    }

    DisposableEffect(view, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (!dead) when (event) {
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        view.loadUrl(page.toString())
        onDispose {
            lifecycle.removeObserver(observer)
            if (!dead) {
                view.stopLoading()
                view.onPause()
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
        }
    }

    val fsView = customWebFullscreenView
    if (fsView != null) {
        Dialog(
            onDismissRequest = {
                customWebFullscreenView = null
                customWebFullscreenCallback?.onCustomViewHidden()
                customWebFullscreenCallback = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(fsView)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    val editTarget = editingMedia
    if (editTarget != null) {
        UrlCreativeEditor(editTarget, onClose = { editingMedia = null })
        return
    }
    val audioTarget = audioMedia
    if (audioTarget != null) {
        AudioExtractionPanel(audioTarget, null, null, onClose = { audioMedia = null })
        return
    }
    val playTarget = activePlayerMedia
    if (playTarget != null) {
        SniffedMediaPlayerPanel(
            media = playTarget,
            subtitles = subtitleList,
            onQueueClipDownload = { m, startMs, endMs -> enqueueDownload(m, startMs, endMs) },
            onClose = { activePlayerMedia = null }
        )
        return
    }

    StudioPanel("Web Video Browser", "Close", onClose) {
        // Omnibox Search / URL Bar
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                singleLine = true,
                label = { Text("Search (${searchEngine.label}) or URL") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
            Button(
                enabled = !dead,
                onClick = { navigateTo(addressInput) },
                modifier = Modifier.heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium
            ) { Text("Go") }
        }

        // Action Bar: Back, Reload, Home, Videos, Downloads, Settings
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(enabled = !dead && canBack, onClick = { view.goBack() }, shape = MaterialTheme.shapes.medium) { Text("Back") }
            OutlinedButton(enabled = !dead, onClick = { view.reload() }, shape = MaterialTheme.shapes.medium) { Text("Reload") }
            OutlinedButton(enabled = !dead, onClick = { showHomeSheet = true }, shape = MaterialTheme.shapes.medium) { Text("Home") }
            Button(onClick = { showDetectedSheet = true }, shape = MaterialTheme.shapes.medium) {
                Text("Videos (${detectedList.size})")
            }
            OutlinedButton(onClick = { showDownloadsSheet = true }, shape = MaterialTheme.shapes.medium) {
                val activeCount = downloadTasks.count { it.state == DownloadTaskState.RUNNING || it.state == DownloadTaskState.QUEUED }
                val label = if (activeCount > 0) "Downloads ($activeCount active)" else "Downloads (${downloadTasks.size})"
                Text(label)
            }
            OutlinedButton(onClick = { showSettingsSheet = true }, shape = MaterialTheme.shapes.medium) {
                Text(if (adShield) "Shield ON ($blockedCount)" else "Settings")
            }
        }

        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)

        if (!dead) {
            AndroidView(
                factory = { view },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }

    // 1. Detected Videos Sheet
    if (showDetectedSheet) {
        AlertDialog(
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            onDismissRequest = { showDetectedSheet = false },
            title = { Text("Detected videos (${detectedList.size})") },
            text = {
                if (detectedList.isEmpty()) {
                    Text("No video stream detected on this page yet. Tap Play inside the webpage to trigger detection.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(detectedList, key = { it.url }) { item ->
                            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${item.kind.label} · ${item.displayHost}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(item.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = {
                                                showDetectedSheet = false
                                                activePlayerMedia = item
                                            },
                                            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                                        ) { Text("Play Ad-Free") }
                                        OutlinedButton(
                                            onClick = {
                                                showDetectedSheet = false
                                                enqueueDownload(item)
                                                showDownloadsSheet = true
                                            },
                                            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                                        ) { Text("Download MP4") }
                                    }
                                    if (item.kind == SniffedMediaKind.HLS) {
                                        TextButton(
                                            onClick = {
                                                variantParent = item
                                                variantOptions = emptyList()
                                                variantsLoading = true
                                                scope.launch {
                                                    variantOptions = runCatching {
                                                        SniffedMediaDownloader.fetchHlsVariants(item)
                                                    }.getOrDefault(emptyList())
                                                    variantsLoading = false
                                                }
                                            }, shape = MaterialTheme.shapes.medium
                                        ) { Text("Select HLS Quality (1080p/720p/480p)") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDetectedSheet = false }, shape = MaterialTheme.shapes.medium) { Text("Close") } }
        )
    }

    // 2. HLS Quality Selector Dialog
    val hlsParent = variantParent
    if (hlsParent != null) {
        AlertDialog(
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            onDismissRequest = { variantParent = null },
            title = { Text("HLS Stream Qualities") },
            text = {
                if (variantsLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.primary)
                        Text("Loading qualities...")
                    }
                } else if (variantOptions.isEmpty()) {
                    Text("Single quality stream (use Play Ad-Free or Download MP4 directly).")
                } else {
                    LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(variantOptions, key = { it.url }) { v ->
                            val variantMedia = hlsParent.copy(url = v.url, qualityLabel = v.label)
                            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Row(
                                    Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(v.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                                    TextButton(onClick = {
                                        variantParent = null
                                        showDetectedSheet = false
                                        activePlayerMedia = variantMedia
                                    }, shape = MaterialTheme.shapes.medium) { Text("Play") }
                                    OutlinedButton(onClick = {
                                        variantParent = null
                                        showDetectedSheet = false
                                        enqueueDownload(variantMedia)
                                        showDownloadsSheet = true
                                    }, shape = MaterialTheme.shapes.medium) { Text("DL") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { variantParent = null }, shape = MaterialTheme.shapes.medium) { Text("Close") } }
        )
    }

    // 3. Downloads Queue & Editor/Save Dialog
    if (showDownloadsSheet) {
        AlertDialog(
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            onDismissRequest = { showDownloadsSheet = false },
            title = { Text("Downloads (${downloadTasks.size})") },
            text = {
                if (downloadTasks.isEmpty()) {
                    Text("No downloads yet. Open Videos (N) or use Live Trim inside the player to queue MP4 downloads.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(downloadTasks.reversed(), key = { it.id }) { task ->
                            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(task.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(task.statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (task.state == DownloadTaskState.RUNNING) {
                                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                                    }
                                    val ready = task.result
                                    if (task.state == DownloadTaskState.COMPLETED && ready != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(
                                                onClick = {
                                                    pendingSaveMedia = ready
                                                    saveSafLauncher.launch("video_${System.currentTimeMillis()}.mp4")
                                                },
                                                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                                            ) { Text("Save") }
                                            OutlinedButton(
                                                onClick = {
                                                    showDownloadsSheet = false
                                                    editingMedia = ready
                                                },
                                                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                                            ) { Text("Edit") }
                                            OutlinedButton(
                                                onClick = {
                                                    showDownloadsSheet = false
                                                    audioMedia = ready
                                                },
                                                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium
                                            ) { Text("Audio") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDownloadsSheet = false }, shape = MaterialTheme.shapes.medium) { Text("Close") } }
        )
    }

    // 4. Browser Settings Dialog (Search Engine, Ad Shield, Custom Host Block, Desktop Mode, Clear Session)
    if (showSettingsSheet) {
        AlertDialog(
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            onDismissRequest = { showSettingsSheet = false },
            title = { Text("Browser & Player Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Default Search Engine", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WebSearchEngine.entries.forEach { eng ->
                            FilterChip(
                                selected = searchEngine == eng,
                                onClick = { searchEngine = eng },
                                label = { Text(eng.label) },
                                shape = MaterialTheme.shapes.medium,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Ad & tracker shield", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("$blockedCount blocked · ${RuntimeAdBlocker.customHostCount()} custom hosts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = adShield,
                            onCheckedChange = {
                                adShield = it
                                filterEnabled.set(it)
                                if (!dead) view.reload()
                            }
                        )
                    }

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Desktop Mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("Request desktop video players", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = desktopMode,
                            onCheckedChange = {
                                desktopMode = it
                                if (!dead) {
                                    view.settings.userAgentString = if (it) DESKTOP_UA else null
                                    view.reload()
                                }
                            }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = customBlockInput,
                            onValueChange = { customBlockInput = it },
                            singleLine = true,
                            label = { Text("Block ad host (e.g. ads.site.com)") },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.large,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                        Button(onClick = {
                            if (customBlockInput.isNotBlank()) {
                                RuntimeAdBlocker.addCustomHost(customBlockInput)
                                customBlockInput = ""
                                status = "Custom ad host blocked."
                            }
                        }, shape = MaterialTheme.shapes.medium) { Text("Add") }
                    }

                    OutlinedButton(
                        onClick = {
                            if (!dead) {
                                view.clearCache(true)
                                view.clearHistory()
                            }
                            CookieManager.getInstance().removeAllCookies(null)
                            detectedMap.clear()
                            subtitleMap.clear()
                            detectedList = emptyList()
                            subtitleList = emptyList()
                            status = "Browser cache, cookies & session cleared."
                            showSettingsSheet = false
                        },
                        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium
                    ) { Text("Clear Cache & Session") }
                }
            },
            confirmButton = { TextButton(onClick = { showSettingsSheet = false }, shape = MaterialTheme.shapes.medium) { Text("Done") } }
        )
    }

    // 5. Home Shortcuts Dialog
    if (showHomeSheet) {
        AlertDialog(
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            onDismissRequest = { showHomeSheet = false },
            title = { Text("Quick Launch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WebSearchEngine.entries.forEach { eng ->
                        OutlinedButton(
                            onClick = {
                                showHomeSheet = false
                                searchEngine = eng
                                navigateTo(eng.homeUrl)
                            },
                            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium
                        ) { Text("Open ${eng.label} Search") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHomeSheet = false }, shape = MaterialTheme.shapes.medium) { Text("Close") } }
        )
    }
}
