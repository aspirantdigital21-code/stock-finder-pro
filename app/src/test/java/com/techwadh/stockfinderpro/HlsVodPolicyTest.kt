package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.junit.Assert.*
import org.junit.Test

class HlsVodPolicyTest{
    private val url=requireNotNull(UrlVideoPolicy.url("https://media.example.org/video/index.m3u8"))
    private val good="""#EXTM3U
#EXT-X-VERSION:3
#EXT-X-TARGETDURATION:6
#EXT-X-PLAYLIST-TYPE:VOD
#EXTINF:6.0,
one.ts
#EXTINF:2.5,
two.ts
#EXT-X-ENDLIST
"""
    @Test fun snapshotPreservesEverySegment(){
        val p=HlsVodPolicy.parse(url,good)
        assertEquals(good,p.playlist)
        assertEquals(8500L,p.durationMs)
        assertEquals(setOf("https://media.example.org/video/one.ts","https://media.example.org/video/two.ts"),p.segments.map{it.toString()}.toSet())
    }
    @Test fun unsupportedOrUnsafePlaylistRejected(){
        val bad=listOf(good.replace("#EXT-X-ENDLIST",""),
            good.replace("one.ts","https://other.example.org/one.ts"),good.replace("one.ts","one.ts?token=x"),
            good.replace("one.ts","one.m4s"),good.replace("one.ts","#EXT-X-KEY:METHOD=AES-128,URI=\"key\"\none.ts"),
            good.replace("one.ts","#EXT-X-DATERANGE:ID=\"ad\"\none.ts"),
            good.replace("one.ts","#EXT-X-BYTERANGE:100@0\none.ts"),
            good.replace("#EXTINF:6.0,","#EXT-X-STREAM-INF:BANDWIDTH=1000"),
            good.replace("#EXTINF:6.0,","#EXTINF:70.0,"),
            good.replace("one.ts","one.ts\nextra.ts"),good.replace("one.ts","//other.example.org/one.ts"))
        bad.forEach{assertTrue(runCatching{HlsVodPolicy.parse(url,it)}.isFailure)}
    }
}
