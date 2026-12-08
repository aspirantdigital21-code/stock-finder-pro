package com.techwadh.stockfinderpro.feature.urlsearch

import android.net.Uri
import androidx.media3.common.MimeTypes
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

internal enum class WebSearchEngine(val label: String, val homeUrl: String, private val searchPrefix: String) {
    BRAVE("Brave", "https://search.brave.com", "https://search.brave.com/search?q="),
    GOOGLE("Google", "https://www.google.com", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com", "https://duckduckgo.com/?q=");

    fun searchUrl(query: String): String = searchPrefix + Uri.encode(query)
}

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
    val origin: String,
    val qualityLabel: String = "",
    // HLS quality copies retain the master identity rather than forming separate clip folders.
    val sourceIdentity: String = url
) {
    val displayHost: String
        get() = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
    val displayName: String
        get() {
            val path = runCatching { Uri.parse(url).lastPathSegment.orEmpty() }.getOrDefault("")
            val base = if (path.isNotBlank()) path.take(42) else displayHost
            return if (qualityLabel.isNotBlank()) "$qualityLabel · $base" else base
        }
}

internal data class SniffedSubtitle(
    val url: String,
    val mimeType: String,
    val label: String
)

internal data class HlsVariant(
    val label: String,
    val url: String,
    val bandwidth: Long
)

/**
 * Personal-use network ad, VAST/VMAP, popunder, and tracker blocker for the in-app browser.
 * Kept separate from BrowserPrivacyPolicy so existing unit tests remain untouched.
 */
internal object RuntimeAdBlocker {
    private val customHosts = CopyOnWriteArraySet<String>()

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
        "trafficfactory.biz", "chaturbate.com", "bongacams.com", "adnium.com",
        "monetag.com", "clickadu.com", "galaksion.com", "magsrv.com", "adtng.com",
        "twinrdengine.com", "adspyglass.com", "onmarshtomorrow.com", "al5sm.com",
        "notifpush.com", "pushame.com", "pushwhy.com", "dolohen.com", "o333o.com",
        "acscdn.com", "amung.us", "whos.amung.us", "histats.com", "statcounter.com",
        "livejasmin.com", "stripchat.com", "cam4.com", "camsoda.com", "myfreecams.com",
        "adserver.com", "adform.net", "adroll.com", "bidswitch.net", "indexexchange.com",
        "sharethrough.com", "triplelift.com", "yieldmo.com", "zemanta.com", "teads.tv",
        "connatix.com", "primis.tech", "aniview.com", "vdo.ai", "brid.tv"
    )

    private val blockedPathKeywords = listOf(
        "/vast", "/vmap", "vast.xml", "vmap.xml", "/pagead/", "/adsid/",
        "prebid", "popunder", "adserver", "/adx/", "banner_ads",
        "/ads/", "/pops/", "ad_banner", "adsby", "show_ads", "exoclick", "adsterra"
    )

    fun addCustomHost(rawHost: String) {
        val cleaned = rawHost.trim().lowercase(Locale.ROOT)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore(':')
        if (cleaned.isNotBlank() && cleaned.contains('.')) {
            customHosts.add(cleaned)
        }
    }

    fun customHostCount(): Int = customHosts.size

    private fun hostMatches(host: String, domain: String): Boolean =
        host == domain || host.endsWith(".$domain")

    fun shouldBlock(sourceHost: String, requestUrl: String, isMainFrame: Boolean): Boolean {
        val uri = runCatching { Uri.parse(requestUrl) }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val source = sourceHost.lowercase(Locale.ROOT)

        if (customHosts.any { hostMatches(host, it) }) return true
        if (isMainFrame) {
            return blockedDomains.any { hostMatches(host, it) }
        }
        if (blockedDomains.any { hostMatches(host, it) && !hostMatches(source, it) }) {
            return true
        }

        val lowerUrl = requestUrl.lowercase(Locale.ROOT)
        if (lowerUrl.contains(".m3u8") || lowerUrl.contains(".mpd") ||
            lowerUrl.contains(".mp4") || lowerUrl.contains(".webm")
        ) {
            return false
        }
        return blockedPathKeywords.any { lowerUrl.contains(it) }
    }
}

/**
 * Runtime media, subtitle, and HLS quality sniffer for dynamic webpages.
 */
internal object RuntimeMediaSniffer {
    private val ignoredExtensions = setOf(
        "js", "css", "png", "jpg", "jpeg", "gif", "webp", "svg", "ico",
        "woff", "woff2", "ttf", "otf", "eot", "json", "xml", "html", "htm",
        "vtt", "srt", "ts", "m4s", "aac", "key", "txt"
    )

    fun resolveOmniboxUrl(input: String, engine: WebSearchEngine): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return engine.homeUrl
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return trimmed
        }
        if (!trimmed.contains(' ') && trimmed.contains('.') && !trimmed.startsWith(".")) {
            return "https://$trimmed"
        }
        return engine.searchUrl(trimmed)
    }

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
            ext == "m3u8" || lower.contains(".m3u8?") || (lower.contains("/hls/") && ext.isEmpty()) ->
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

    fun classifySubtitle(url: String): SniffedSubtitle? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        val path = runCatching { Uri.parse(url).path?.lowercase(Locale.ROOT).orEmpty() }.getOrDefault("")
        val name = runCatching { Uri.parse(url).lastPathSegment.orEmpty() }.getOrDefault("Subtitle")
        return when {
            path.endsWith(".vtt") -> SniffedSubtitle(url, MimeTypes.TEXT_VTT, name)
            path.endsWith(".srt") -> SniffedSubtitle(url, MimeTypes.APPLICATION_SUBRIP, name)
            else -> null
        }
    }

    fun parseHlsMasterVariants(masterUrl: String, manifestText: String): List<HlsVariant> {
        if (!manifestText.contains("#EXT-X-STREAM-INF")) return emptyList()
        val lines = manifestText.lines()
        val variants = mutableListOf<HlsVariant>()
        val baseUri = runCatching { java.net.URI(masterUrl) }.getOrNull() ?: return emptyList()
        var pendingInfo: String? = null
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                pendingInfo = line
            } else if (pendingInfo != null && line.isNotBlank() && !line.startsWith("#")) {
                val res = Regex("RESOLUTION=\\d+x(\\d+)").find(pendingInfo)?.groupValues?.get(1)
                val bw = Regex("BANDWIDTH=(\\d+)").find(pendingInfo)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val label = if (res != null) "${res}p" else if (bw > 0) "${bw / 1000} kbps" else "Stream"
                val resolved = runCatching { baseUri.resolve(line).toString() }.getOrDefault(line)
                variants.add(HlsVariant(label, resolved, bw))
                pendingInfo = null
            }
        }
        return variants.distinctBy { it.url }.sortedByDescending { it.bandwidth }
    }

    fun isDrmManifest(manifestText: String): Boolean {
        val upper = manifestText.uppercase(Locale.ROOT)
        return upper.contains("SAMPLE-AES") ||
            upper.contains("COM.WIDEVINE") ||
            upper.contains("COM.APPLE.FPS") ||
            upper.contains("<CONTENTPROTECTION")
    }
}
