package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.urlsearch.BrowserTransferPolicy
import org.junit.Assert.*
import org.junit.Test
class BrowserTransferPolicyTest {
    @Test fun distinctVideosOnSameHostDoNotMerge(){
        val a=BrowserTransferPolicy.sourceKey("https://example.test/video?id=1")
        assertEquals(a,BrowserTransferPolicy.sourceKey("https://example.test/video?id=1"))
        assertNotEquals(a,BrowserTransferPolicy.sourceKey("https://example.test/video?id=2"))
        assertTrue(a.matches(Regex("[0-9a-f]{64}")))
    }
    @Test fun exportNameCannotEscapeDestination(){
        val name=BrowserTransferPolicy.fileName("../../clip:1","mp4")
        assertFalse(name.contains("/"))
        assertTrue(name.endsWith(".mp4"))
    }
}
