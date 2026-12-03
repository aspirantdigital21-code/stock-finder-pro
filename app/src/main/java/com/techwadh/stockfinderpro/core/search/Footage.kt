package com.techwadh.stockfinderpro.core.search

import com.techwadh.stockfinderpro.providers.Provider
import com.techwadh.stockfinderpro.providers.rightsEvidence
import com.techwadh.stockfinderpro.core.assets.LicensePolicy
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

data class Rendition(val url: String, val width: Int, val height: Int, val bytes: Long, val mime: String, val expectedSha1: String? = null)
data class Footage(val provider: Provider, val id: String, val title: String, val creator: String,
    val sourceUrl: String, val thumbnail: String?, val duration: Double, val license: String,
    val licenseUrl: String?, val credit: String, val restrictions: String, val renditions: List<Rendition>,
    val sha1: String? = null) {
    val key get() = provider.name + ":" + id
    val best get() = renditions.maxByOrNull { it.width.toLong() * it.height }
    val shortEdge get() = best?.let { minOf(it.width,it.height) } ?: 0
    val orientation get() = best?.let { if(it.width > it.height) Orientation.LANDSCAPE else if(it.width < it.height) Orientation.PORTRAIT else Orientation.SQUARE } ?: Orientation.ANY
}

enum class Source(val label:String) { ALL("All available"), WIKIMEDIA("Wikimedia"), PIXABAY("Pixabay"), PEXELS("Pexels") }
enum class Orientation(val label:String) { ANY("Any"), LANDSCAPE("Landscape"), PORTRAIT("Portrait"), SQUARE("Square") }
enum class Quality(val label:String,val edge:Int) { ANY("Any",0), HD("720p+",720), FHD("1080p+",1080), UHD("4K+",2160) }
enum class DurationFilter(val label:String,val min:Double,val max:Double) {
    ANY("Any",0.0,Double.MAX_VALUE), SHORT("Up to 10s",0.0,10.0), MEDIUM("10–30s",10.0,30.0), LONG("30s+",30.0,Double.MAX_VALUE)
}
enum class LicenseFilter(val label:String) { ALL("All (review licenses)"), OPEN("CC BY / BY-SA / CC0"), REVIEW("Needs review"), PIXABAY("Pixabay license"), PEXELS("Pexels license"), STRICT_OPEN("Open rights · strict") }
enum class Sort(val label:String) { RELEVANCE("Relevance"), QUALITY("Quality"), DURATION("Duration") }

data class Filters(val source:Source=Source.ALL,val orientation:Orientation=Orientation.ANY,
    val quality:Quality=Quality.ANY,val duration:DurationFilter=DurationFilter.ANY,
    val license:LicenseFilter=LicenseFilter.ALL,val sort:Sort=Sort.RELEVANCE) {
    fun accepts(f:Footage):Boolean {
        if (orientation != Orientation.ANY && f.orientation != orientation) return false
        if (f.shortEdge < quality.edge) return false
        if (duration != DurationFilter.ANY && (f.duration <= 0 || f.duration !in duration.min..duration.max)) return false
        val open = isOpenCandidate(f.license)
        return when(license) {
            LicenseFilter.ALL -> true
            LicenseFilter.OPEN -> f.provider == Provider.WIKIMEDIA && open
            LicenseFilter.REVIEW -> f.provider == Provider.WIKIMEDIA && !open
            LicenseFilter.PIXABAY -> f.provider == Provider.PIXABAY
            LicenseFilter.PEXELS -> f.provider == Provider.PEXELS
            LicenseFilter.STRICT_OPEN -> LicensePolicy.strictCommercialCandidate(f.provider.name,f.rightsEvidence())
        }
    }
}

fun isOpenCandidate(value:String):Boolean {
    val s=value.trim().uppercase(Locale.ROOT)
    return Regex("^CC (BY|BY-SA)( [0-9]+(?:\\.[0-9]+)?)?$").matches(s) ||
        Regex("^CC0(?: 1\\.0)?$").matches(s)
}

object SearchPolicy {
    // Bound one visible gallery window, not the number of provider pages.
    const val MAX_RESULTS = 1200
    const val MAX_SNAPSHOT_RESULTS = MAX_RESULTS + 44
    fun clean(query:String) = query.trim().replace(Regex("\\s+")," ").take(100)
    fun variations(query:String):List<String> {
        val original=clean(query)
        val alternative=when(original.lowercase(Locale.ROOT)) {
            "ocean waves" -> "sea waves"
            "rain" -> "rainfall"
            "city" -> "urban street"
            "forest" -> "woodland"
            "mountains" -> "mountain landscape"
            else -> if(original.contains(" ",true)) original.substringBeforeLast(" ") else "$original footage"
        }
        return listOf(original,clean(alternative)).filter { it.isNotBlank() }.distinctBy { it.lowercase(Locale.ROOT) }
    }
    fun mediaUrl(value:String,provider:Provider):String? {
        val url=value.toHttpUrlOrNull() ?: return null
        val hosts=when(provider) {
            Provider.WIKIMEDIA -> setOf("upload.wikimedia.org")
            Provider.PIXABAY -> setOf("cdn.pixabay.com","videos.pixabay.com","i.vimeocdn.com","player.vimeo.com")
            Provider.PEXELS -> setOf("videos.pexels.com")
        }
        return url.takeIf { it.isHttps && it.port==443 && it.host in hosts && it.username.isEmpty() && it.password.isEmpty() }?.toString()
    }
    fun thumbnailUrl(value:String,provider:Provider):String? {
        val normalized=if(value.startsWith("//")) "https:$value" else value
        if(provider==Provider.WIKIMEDIA) {
            val url=normalized.toHttpUrlOrNull() ?: return null
            if(url.isHttps && url.port==443 && url.username.isEmpty() && url.password.isEmpty() &&
                url.host in setOf("upload.wikimedia.org","thumb.wikimedia.org")) return url.toString()
            return null
        }
        if(provider==Provider.PEXELS) return normalized.toHttpUrlOrNull()?.takeIf{it.isHttps&&it.port==443&&it.host=="images.pexels.com"&&it.username.isEmpty()&&it.password.isEmpty()}?.toString()
        return mediaUrl(normalized,provider)
    }
    fun sourceUrl(value:String,provider:Provider):String? {
        val u=value.toHttpUrlOrNull() ?: return null
        return u.takeIf { it.isHttps && it.port==443 && (if(provider==Provider.PEXELS)it.host in setOf("www.pexels.com","pexels.com")&&it.encodedPath.startsWith("/video/") else it.host==provider.host) && it.username.isEmpty() && it.password.isEmpty() }?.toString()
    }
    fun appendUnique(old:List<Footage>,new:List<Footage>,filters:Filters):List<Footage> {
        val ids=old.map { it.key }.toMutableSet()
        val hashes=old.mapNotNull { it.sha1?.lowercase(Locale.ROOT) }.toMutableSet()
        val sorted=when(filters.sort) {
            Sort.RELEVANCE -> new
            Sort.QUALITY -> new.sortedByDescending { it.shortEdge }
            Sort.DURATION -> new.sortedByDescending { it.duration }
        }
        val added=sorted.filter { f -> filters.accepts(f) && f.key !in ids &&
            (f.sha1==null || f.sha1.lowercase(Locale.ROOT) !in hashes) }.filter { f ->
            if(!ids.add(f.key)) false else f.sha1?.let { hashes.add(it.lowercase(Locale.ROOT)) } ?: true
        }
        return old+added
    }
}
