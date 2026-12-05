package com.techwadh.stockfinderpro.feature.urlsearch

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SourceBrowserPanel(
    page: HttpUrl,
    onClose: () -> Unit,
    onHandoff: (BrowserMediaDeclaration) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var address by remember(page) { mutableStateOf(page.toString()) }
    var status by remember(page) { mutableStateOf("") }
    var loading by remember(page) { mutableStateOf(true) }
    var canBack by remember(page) { mutableStateOf(false) }
    var dead by remember(page) { mutableStateOf(false) }

    var adShield by remember(page) { mutableStateOf(true) }
    val filterEnabled = remember(page) { AtomicBoolean(true) }
    val blocked = remember(page) { AtomicInteger(0) }
    var blockedCount by remember(page) { mutableIntStateOf(0) }

    val detectedMap = remember(page) { ConcurrentHashMap<String, SniffedMedia>() }
    var detectedList by remember(page) { mutableStateOf<List<SniffedMedia>>(emptyList()) }
    var showDetectedSheet by remember(page) { mutableStateOf(false) }

    var activePlayerMedia by remember(page) { mutableStateOf<SniffedMedia?>(null) }
    var downloading by remember(page) { mutableStateOf(false) }
    var downloadStatus by remember(page) { mutableStateOf("") }
    var preparedMedia by remember(page) { mutableStateOf<PreparedSniffedMedia?>(null) }
    var openEditor by remember(page) { mutableStateOf(false) }
    var openAudio by remember(page) { mutableStateOf(false) }

    val sessionFolder = remember(page) { File(appContext.cacheDir, "sniffed_${UUID.randomUUID()}") }
    val saveSafLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        val ready = preparedMedia
        if (uri != null && ready != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        appContext.contentResolver.openOutputStream(uri)?.use { out ->
                            ready.file.inputStream().use { it.copyTo(out) }
                        } ?: error("Unable to open destination file.")
                    }
                    downloadStatus = "Saved MP4 to device."
                }.onFailure {
                    downloadStatus = "Save failed: ${it.message}"
                }
            }
        }
    }

    LaunchedEffect(page) {
        while (true) {
            delay(400)
            blockedCount = blocked.get()
            val latest = detectedMap.values.toList()
            if (latest.size != detectedList.size) {
                detectedList = latest
            }
        }
    }

    DisposableEffect(sessionFolder) {
        onDispose {
            runCatching { sessionFolder.deleteRecursively() }
        }
    }

    fun recordMedia(
        mediaUrl: String,
        kind: SniffedMediaKind,
        refererUrl: String,
        ua: String
    ) {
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
            val defaultUa = settings.userAgentString.orEmpty()
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(true)
                mediaPlaybackRequiresUserGesture = false
                safeBrowsingEnabled = true
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?
                ): Boolean {
                    blocked.incrementAndGet()
                    return false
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
                    val currentHost = runCatching { Uri.parse(address).host }.getOrNull() ?: page.host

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
                            val ref = request.requestHeaders["Referer"] ?: address
                            val ua = request.requestHeaders["User-Agent"] ?: defaultUa
                            recordMedia(reqUrl, kind, ref, ua)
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
                    if (!request.isForMainFrame) return false
                    val targetUrl = request.url?.toString().orEmpty()
                    val targetHost = request.url?.host.orEmpty()
                    if (filterEnabled.get() && RuntimeAdBlocker.shouldBlock(page.host, targetUrl, false)) {
                        blocked.incrementAndGet()
                        status = "Blocked ad redirect ($targetHost)."
                        return true
                    }
                    return false
                }

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    loading = true
                    address = url
                    status = ""
                }

                override fun onPageFinished(view: WebView, url: String) {
                    loading = false
                    canBack = view.canGoBack()
                    address = url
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
                    view.evaluateJavascript(scanJs) { rawJson ->
                        runCatching {
                            val decoded = org.json.JSONTokener(rawJson).nextValue() as? String ?: return@runCatching
                            val arr = JSONArray(decoded)
                            for (i in 0 until arr.length()) {
                                val u = arr.optString(i)
                                val kind = RuntimeMediaSniffer.classify(u) ?: SniffedMediaKind.VIDEO
                                recordMedia(u, kind, url, defaultUa)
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
                recordMedia(url, kind, address, userAgent.orEmpty())
                showDetectedSheet = true
            }
        }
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

    val readyToEdit = preparedMedia
    if (openEditor && readyToEdit != null) {
        UrlCreativeEditor(readyToEdit, onClose = { openEditor = false })
        return
    }
    if (openAudio && readyToEdit != null) {
        AudioExtractionPanel(readyToEdit, null, null, onClose = { openAudio = false })
        return
    }
    val playTarget = activePlayerMedia
    if (playTarget != null) {
        SniffedMediaPlayerPanel(playTarget, onClose = { activePlayerMedia = null })
        return
    }

    StudioPanel("In-app browser", "Close", onClose) {
        Text(
            address,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                enabled = !dead && canBack,
                onClick = { view.goBack() },
                modifier = Modifier.weight(1f)
            ) { Text("Back") }
            OutlinedButton(
                enabled = !dead,
                onClick = { view.reload() },
                modifier = Modifier.weight(1f)
            ) { Text("Reload") }
            Button(
                onClick = { showDetectedSheet = !showDetectedSheet },
                modifier = Modifier.weight(1.3f)
            ) {
                Text("Videos (${detectedList.size})")
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ad & tracker shield", style = MaterialTheme.typography.labelMedium)
                Text(
                    "$blockedCount ads/trackers blocked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = adShield,
                onCheckedChange = {
                    adShield = it
                    filterEnabled.set(it)
                    if (!dead) view.reload()
                },
                enabled = !dead
            )
        }

        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())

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
            Text(status, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (downloadStatus.isNotBlank()) {
            Text(downloadStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        if (readyToEdit != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { saveSafLauncher.launch("video_${System.currentTimeMillis()}.mp4") },
                    modifier = Modifier.weight(1f)
                ) { Text("Save MP4") }
                OutlinedButton(
                    onClick = { openEditor = true },
                    modifier = Modifier.weight(1f)
                ) { Text("Edit / Effects") }
                OutlinedButton(
                    onClick = { openAudio = true },
                    modifier = Modifier.weight(1f)
                ) { Text("Audio") }
            }
        }
    }

    if (showDetectedSheet) {
        AlertDialog(
            onDismissRequest = { showDetectedSheet = false },
            title = { Text("Detected videos (${detectedList.size})") },
            text = {
                if (detectedList.isEmpty()) {
                    Text("No video stream captured yet. Play the video inside the webpage so the sniffer can detect it.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(detectedList, key = { it.url }) { item ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "${item.kind.label} · ${item.displayHost}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        item.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                showDetectedSheet = false
                                                activePlayerMedia = item
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Play Ad-Free") }
                                        OutlinedButton(
                                            enabled = !downloading,
                                            onClick = {
                                                showDetectedSheet = false
                                                downloading = true
                                                downloadStatus = "Starting download..."
                                                scope.launch {
                                                    runCatching {
                                                        SniffedMediaDownloader.downloadToLocalMp4(
                                                            appContext,
                                                            item,
                                                            sessionFolder
                                                        ) { msg -> downloadStatus = msg }
                                                    }.onSuccess { result ->
                                                        preparedMedia = result
                                                        downloadStatus = "Ready! Tap Save MP4, Edit / Effects, or Audio below."
                                                    }.onFailure { err ->
                                                        downloadStatus = "Failed: ${err.message}"
                                                    }
                                                    downloading = false
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Download MP4") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetectedSheet = false }) { Text("Close") }
            }
        )
    }
}
