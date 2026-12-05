package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.HttpUrl

/** Strict single-rendition MPEG-TS VOD, no key, ad/interstitial or master tags. */
internal data class HlsVodPlan(val url:HttpUrl,val playlist:String,val segments:Set<HttpUrl>,val durationMs:Long)
internal object HlsVodPolicy{
    const val MAX_PLAYLIST=128L*1024
    const val MAX_SEGMENTS=600
    const val MAX_SEGMENT_BYTES=32L*1024*1024
    const val MAX_READ_BYTES=512L*1024*1024
    const val MAX_DURATION_MS=7_200_000L
    fun isPlaylist(url:HttpUrl)=url.encodedPath.endsWith(".m3u8",ignoreCase=true)
    fun parse(url:HttpUrl,raw:String):HlsVodPlan{
        require(isPlaylist(url)&&UrlVideoPolicy.url(url.toString())==url)
        require(raw.toByteArray(Charsets.UTF_8).size in 1L..MAX_PLAYLIST)
        require(raw.all{it=='\r'||it=='\n'||it.code in 32..126})
        val lines=raw.lines().filter{it.isNotEmpty()}
        require(lines.firstOrNull()=="#EXTM3U"&&lines.lastOrNull()=="#EXT-X-ENDLIST")
        var target:Long?=null
        var version=false
        var sequence=false
        var type=false
        var independent=false
        var pending:Long?=null
        var total=0L
        var count=0
        val routes=linkedSetOf<HttpUrl>()
        for(line in lines.drop(1).dropLast(1)){
            require(line.length in 1..2048&&line==line.trim())
            when{
                line.startsWith("#EXT-X-TARGETDURATION:")->{
                    require(target==null&&count==0&&pending==null)
                    target=line.substringAfter(':').toLongOrNull()?.takeIf{it in 1..60}?:error("Target duration")
                }
                line.startsWith("#EXT-X-VERSION:")->{
                    require(!version&&count==0&&pending==null&&line.substringAfter(':').toIntOrNull()?.let{it in 1..6}==true)
                    version=true
                }
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:")->{
                    require(!sequence&&count==0&&pending==null&&line.substringAfter(':').toLongOrNull()?.let{it in 0L..1_000_000L}==true)
                    sequence=true
                }
                line=="#EXT-X-PLAYLIST-TYPE:VOD"->{require(!type&&count==0&&pending==null);type=true}
                line=="#EXT-X-INDEPENDENT-SEGMENTS"->{require(!independent&&count==0&&pending==null);independent=true}
                line.startsWith("#EXTINF:")->{
                    require(pending==null&&target!=null)
                    val info=line.substringAfter(':')
                    require(info.endsWith(","))
                    val value=info.dropLast(1)
                    require(value.matches(Regex("[0-9]{1,2}(\\.[0-9]{1,6})?")))
                    val ms=(value.toDouble()*1000).toLong()
                    require(ms in 1L..(requireNotNull(target)*1000+499))
                    pending=ms
                }
                line.startsWith("#")->error("Unsupported HLS tag")
                else->{
                    val duration=requireNotNull(pending)
                    require(!line.startsWith("//")&&line.none{it in "%\\?#&"||it.code !in 33..126})
                    val segment=url.resolve(line)?.let{UrlVideoPolicy.url(it.toString())}?:error("Invalid segment")
                    require(UrlVideoPolicy.sameOrigin(url,segment)&&segment.encodedPath.endsWith(".ts",ignoreCase=true))
                    routes+=segment
                    count++;total+=duration;pending=null
                    require(count<=MAX_SEGMENTS&&total<=MAX_DURATION_MS)
                }
            }
        }
        require(pending==null&&target!=null&&count>0)
        // Preserve the exact validated playlist; no filtering or rewriting.
        return HlsVodPlan(url,raw,routes.toSet(),total)
    }
}
