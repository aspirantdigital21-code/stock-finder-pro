package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.HttpUrl

/** Fixed messages; no raw network error or hidden source URL. */
internal enum class UrlIssue(val message:String){
    URL("Use a permitted public HTTPS URL without tokens or credentials."),
    HTTP_DENIED("Source denied access or requires login. Use its official player."),
    REDIRECT("Redirects are not supported. Use the authorized final public URL."),
    HTTP("Source returned an unsuccessful HTTP response."),
    NETWORK("Could not connect to the public source. Check connection and source availability."),
    PAGE_LIMIT("Page exceeds the supported 512 KiB limit."),
    PAGE_TYPE("Source is not a supported HTML page or direct MP4/WebM file."),
    MARKUP("Page markup is unsupported or incomplete."),
    PLAYER("Embedded or active player has no supported publisher handoff. Use its official player."),
    PUBLISHER_MANIFEST("Publisher media handoff is invalid or unavailable."),
    MEDIA_ROUTE("No eligible same-origin MP4/WebM source. External, tokenized or streaming URLs are unsupported."),
    NO_VIDEO("No static HTML5 video found on this page."),
    MEDIA_TYPE("Source media MIME does not match a supported video."),
    MEDIA_SIZE("Source size is unknown, inconsistent or above 256 MiB."),
    ENCODING("Source response encoding is unsupported."),
    HLS("Unsupported HLS. Use a direct unencrypted same-origin MPEG-TS VOD playlist without additional player requirements."),
    DASH("Unsupported DASH. Use a direct unencrypted static same-origin SegmentList MPD.")
}
internal class UrlSearchFailure(val issue:UrlIssue):java.io.IOException(issue.message)
internal data class UrlDiscovery(val candidates:List<HttpUrl>,val issue:UrlIssue?)
internal data class UrlResolution(val videos:List<UrlVideo>,val issue:UrlIssue?,val rejected:Int=0,val publisher:Boolean=false)
internal object UrlSearchDiagnostics{
    fun http(status:Int):UrlIssue?=when{
        status in 300..399->UrlIssue.REDIRECT
        status in listOf(401,403,407,451)->UrlIssue.HTTP_DENIED
        status !in 200..299->UrlIssue.HTTP
        else->null
    }
    fun requireHttp(status:Int){http(status)?.let{throw UrlSearchFailure(it)}}
    fun require(condition:Boolean,issue:UrlIssue){if(!condition)throw UrlSearchFailure(issue)}
}
