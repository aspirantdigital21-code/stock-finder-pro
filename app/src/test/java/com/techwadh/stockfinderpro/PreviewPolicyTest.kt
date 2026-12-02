package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class PreviewPolicyTest {
    private fun rendition(height:Int,mime:String="video/webm",url:String="https://upload.wikimedia.org/a-$height.webm") =
        Rendition(url,height*16/9,height,0,mime)
    @Test fun choosesBoundedPreview() {
        val options=listOf(rendition(360),rendition(720),rendition(2160))
        assertEquals(720,PreviewPolicy.initial(options)?.height)
    }
    @Test fun normalizesRelativeThumbnailAndRejectsUntrusted() {
        assertEquals("https://upload.wikimedia.org/a.jpg",SearchPolicy.thumbnailUrl("//upload.wikimedia.org/a.jpg",Provider.WIKIMEDIA))
        assertNull(SearchPolicy.thumbnailUrl("//evil.example/a.jpg",Provider.WIKIMEDIA))
    }
    @Test fun excludesUnsupportedAndUntrustedRenditions() {
        val clip=Footage(Provider.WIKIMEDIA,"1","Test","Artist","https://commons.wikimedia.org/wiki/File:Test.webm",null,10.0,"CC BY 4.0",null,"","",
            listOf(rendition(360),rendition(480,"video/ogg"),rendition(720,url="https://evil.example/a.webm")))
        assertEquals(listOf(360),PreviewPolicy.options(clip).map{it.height})
    }
}
