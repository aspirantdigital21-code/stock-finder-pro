package com.techwadh.stockfinderpro.feature.urlsearch

import android.net.Uri
import androidx.media3.common.MimeTypes
import java.util.Locale

internal enum class SniffedMediaKind(val label: String, val mimeType: String, val extension: String) {
    MP4("MP4", MimeTypes.VIDEO_MP4, "mp4"),
    WEBM("WebM", MimeTypes.VIDEO_WEBM, "webm"),
    HLS("HLS", MimeTypes.APPLICATION_M3U8, "m3u8"),
    DASH("DASH", MimeTypes.APPLICATION_MPD, "mpd"),
    VIDEO("Video", MimeTypes.VIDEO_MP4, "mp4")
}

internal data class SniffedMedia(
    val url: String,
    val kind: SniffedMediaKind,
    val referer: String,
    val userAgent: String,
    val cookies: String,
    val origin: String
) {
    val displayHost: String
        get() = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
    val displayName: String
        get() {
            val path = runCatching { Uri.parse(url).lastPathSegment.orEmpty() }.getOrDefault("")
            return if (path.isNotBlank()) path.take(42) else displayHost
        }
}

/**
 * Personal-use network ad, VAST/VMAP, popunder, and tracker blocker for the in-app browser.
 * Kept separate from BrowserPrivacyPolicy so existing unit tests remain untouched.
 */
internal object RuntimeAdBlocker {
    private val blockedDomains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com",
        "adservice.google.com", "imasdk.googleapis.com", "pagead2.googlesyndication.com",
        "google-analytics.com", "analytics.google.com", "googletagmanager.com",
        "clarity.ms", "hotjar.com", "hotjar.io", "mc.yandex.ru", "yandexadexchange.net",
        "popads.net", "popcash.net", "propellerads.com", "propellerclick.com",
        "exoclick.com", "exosrv.com", "realsrv.com", "juicyads.com", "trafficjunky.com",
        "trafficjunky.net", "adsterra.com", "highperformanceformat.com", "effectivegatecpm.com",
        "hilltopads.net", "taboola.com", "outbrain.com", "mgid.com", "revcontent.com",
        "criteo.com", "criteo.net", "pubmatic.com", "rubiconproject.com", "openx.net",
        "adnxs.com", "casalemedia.com", "advertising.com", "adcolony.com", "applovin.com",
        "vungle.com", "unityads.unity3d.com", "chartboost.com", "inmobi.com",
        "smaato.net", "spotxchange.com", "springserve.com", "smartadserver.com",
        "quantserve.com", "scorecardresearch.com", "chartbeat.com", "omtrdc.net",
        "2mdn.net", "moatads.com", "adsafeprotected.com", "doubleverify.com",
        "onclickalgo.com", "onclkds.com", "adsco.re", "tsyndicate.com", "syndication.realsrv.com",
        "trafficfactory.biz", "chaturbate.com", "bongacams.com", "adnium.com"
    )

    private val blockedPathKeywords = listOf(
        "/vast", "/vmap", "vast.xml", "vmap.xml", "/pagead/", "/adsid/",
        "prebid", "popunder", "adserver", "/adx/", "banner_ads"
    )

    private fun hostMatches(host: String, domain: String): Boolean =
        host == domain || host.endsWith(".$domain")

    fun shouldBlock(sourceHost: String, requestUrl: String, isMainFrame: Boolean): Boolean {
        if (isMainFrame) return false
        val uri = runCatching { Uri.parse(requestUrl) }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val source = sourceHost.lowercase(Locale.ROOT)

        if (blockedDomains.any { hostMatches(host, it) && !hostMatches(source, it) }) {
            return true
        }

        val lowerUrl = requestUrl.lowercase(Locale.ROOT)
        // Do not block actual video manifests or media segments
        if (lowerUrl.contains(".m3u8") || lowerUrl.contains(".mpd") ||
            lowerUrl.contains(".mp4") || lowerUrl.contains(".webm")
        ) {
            return false
        }
        return blockedPathKeywords.any { lowerUrl.contains(it) }
    }
}

/**
 * Runtime media URL sniffer for dynamic webpages (MP4, WebM, HLS .m3u8, DASH .mpd).
 * Excludes segments (.ts, .m4s) and static web assets.
 */
internal object RuntimeMediaSniffer {
    private val ignoredExtensions = setOf(
        "js", "css", "png", "jpg", "jpeg", "gif", "webp", "svg", "ico",
        "woff", "woff2", "ttf", "otf", "eot", "json", "xml", "html", "htm",
        "vtt", "srt", "ts", "m4s", "aac", "key", "txt"
    )

    fun classify(
        url: String,
        acceptHeader: String? = null,
        secFetchDest: String? = null
    ): SniffedMediaKind? {
        if (!url.startsWith("https://", ignoreCase = true) &&
            !url.startsWith("http://", ignoreCase = true)
        ) return null

        val lower = url.lowercase(Locale.ROOT)
        if (lower.contains("google-analytics") || lower.contains("doubleclick") ||
            lower.contains("googlesyndication") || lower.contains("/vast") ||
            lower.contains("/vmap")
        ) return null

        val path = runCatching { Uri.parse(url).path?.lowercase(Locale.ROOT).orEmpty() }.getOrDefault("")
        val ext = path.substringAfterLast('.', "")

        if (ext in ignoredExtensions && !lower.contains(".m3u8") && !lower.contains(".mpd")) {
            return null
        }

        return when {
            ext == "m3u8" || lower.contains(".m3u8?") || lower.contains("/hls/") && ext.isEmpty() ->
                SniffedMediaKind.HLS
            ext == "mpd" || lower.contains(".mpd?") ->
                SniffedMediaKind.DASH
            ext == "mp4" || ext == "m4v" || ext == "mov" || lower.contains(".mp4?") ->
                SniffedMediaKind.MP4
            ext == "webm" || lower.contains(".webm?") ->
                SniffedMediaKind.WEBM
            secFetchDest.equals("video", ignoreCase = true) ||
                (acceptHeader?.contains("video/", ignoreCase = true) == true) ->
                SniffedMediaKind.VIDEO
            else -> null
        }
    }

    fun isDrmManifest(manifestText: String): Boolean {
        val upper = manifestText.uppercase(Locale.ROOT)
        return upper.contains("SAMPLE-AES") ||
            upper.contains("COM.WIDEVINE") ||
            upper.contains("COM.APPLE.FPS") ||
            upper.contains("<CONTENTPROTECTION")
    }
}
