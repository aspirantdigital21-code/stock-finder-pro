package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.SharedMediaLink
import org.junit.Assert.*
import org.junit.Test

class SharedMediaLinkTest{
    @Test fun onlySinglePublicUrl(){
        val url="https://media.example.org/watch"
        assertEquals(url,SharedMediaLink.parse(url))
        assertEquals(url,SharedMediaLink.parse("  "+url+"\n"))
        assertEquals("https://media.example.org/video.mp4",SharedMediaLink.parse("https://media.example.org/video.mp4"))
        for(text in listOf(null,"","watch "+url,url+"\nhttps://other.example.org/",
            "https://media.example.org/video.mp4?token=secret","https://user:pass@media.example.org/video.mp4",
            "http://media.example.org/video.mp4","https://127.0.0.1/video.mp4","file:///tmp/video.mp4",
            "javascript:alert(1)","https://youtube.com/watch","https://media.example.org/"+ "a".repeat(2048))){
            assertNull(SharedMediaLink.parse(text))
        }
    }
}
