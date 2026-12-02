package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.transfer.TransferPolicy
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class DownloadCompatibilityTest {
    private val original=Rendition("https://upload.wikimedia.org/a.ogv",1280,720,1000,"video/ogg","a".repeat(40))
    private val webm=Rendition("https://upload.wikimedia.org/a.webm",640,360,500,"video/webm")
    private val hd=Rendition("https://upload.wikimedia.org/b.webm",1280,720,900,"video/webm")
    private fun clip(vararg options:Rendition)=Footage(Provider.WIKIMEDIA,"42","Test","Creator",
        "https://commons.wikimedia.org/wiki/File:Test.ogv",null,10.0,"CC BY 4.0",null,"","",options.toList())
    @Test fun compatibleDefaultAndExactPreviewChoice() {
        val f=clip(webm,hd,original)
        assertEquals(hd,TransferPolicy.preferred(f))
        assertEquals(webm,TransferPolicy.preferred(f,webm.url))
        assertEquals(hd,TransferPolicy.preferred(f,original.url))
        assertTrue(TransferPolicy.options(f).contains(original))
    }
    @Test fun archiveOnlyRemainsExportable() {
        assertFalse(PreviewPolicy.compatibleMime("video/ogg"))
        assertFalse(PreviewPolicy.compatibleMime("application/ogg"))
        assertTrue(PreviewPolicy.compatibleMime("video/webm; codecs=vp9"))
        assertEquals(original,TransferPolicy.preferred(clip(original)))
        assertTrue(PreviewPolicy.options(clip(original)).isEmpty())
    }
}
