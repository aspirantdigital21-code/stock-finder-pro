package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class SearchPolicyTest {
    private fun clip(id:String,hash:String?=null,w:Int=1920,h:Int=1080)=Footage(
        Provider.WIKIMEDIA,id,"Title","Artist","https://commons.wikimedia.org/wiki/File:A.webm",null,
        12.0,"CC BY 4.0",null,"","",listOf(Rendition("https://upload.wikimedia.org/a.webm",w,h,100,"video/webm")),hash)
    @Test fun expansionKeepsOriginalAndAlternative() {
        assertEquals(listOf("ocean waves","sea waves"),SearchPolicy.variations(" ocean  waves "))
    }
    @Test fun filtersAndLicense() {
        assertTrue(Filters(quality=Quality.FHD,orientation=Orientation.LANDSCAPE).accepts(clip("1")))
        assertFalse(Filters(quality=Quality.UHD).accepts(clip("1")))
        assertFalse(Filters(orientation=Orientation.PORTRAIT).accepts(clip("1")))
        assertTrue(isOpenCandidate("CC BY-SA 4.0"))
        assertFalse(isOpenCandidate("CC BY-NC 4.0"))
        assertFalse(isOpenCandidate("Public domain"))
    }
    @Test fun appendKeepsExistingOrderAndDeduplicates() {
        val a=clip("1","abc")
        val b=clip("2","abc")
        val c=clip("3","xyz")
        assertEquals(listOf(a,c),SearchPolicy.appendUnique(listOf(a),listOf(b,a,c),Filters()))
    }
    @Test fun restrictMediaUrls() {
        assertNotNull(SearchPolicy.mediaUrl("https://upload.wikimedia.org/a.webm",Provider.WIKIMEDIA))
        assertNull(SearchPolicy.mediaUrl("http://upload.wikimedia.org/a.webm",Provider.WIKIMEDIA))
        assertNull(SearchPolicy.mediaUrl("https://upload.wikimedia.org.evil.test/a",Provider.WIKIMEDIA))
        assertNull(SearchPolicy.mediaUrl("https://api.pexels.com/a",Provider.PEXELS))
    }
}
