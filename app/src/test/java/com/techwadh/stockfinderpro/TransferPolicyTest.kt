package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.core.transfer.TransferPolicy
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class TransferPolicyTest {
    @Test fun newThumbnailHostAllowedOnlyForImages() {
        val url="https://thumb.wikimedia.org/wikipedia/commons/thumb/a/test.jpg"
        assertEquals(url,SearchPolicy.thumbnailUrl(url,Provider.WIKIMEDIA))
        assertEquals(url,SearchPolicy.thumbnailUrl(url.removePrefix("https:"),Provider.WIKIMEDIA))
        assertNull(SearchPolicy.mediaUrl(url,Provider.WIKIMEDIA))
        assertNull(SearchPolicy.thumbnailUrl("https://thumb.wikimedia.org.evil.test/a.jpg",Provider.WIKIMEDIA))
        assertNull(SearchPolicy.thumbnailUrl("http://thumb.wikimedia.org/a.jpg",Provider.WIKIMEDIA))
    }
    @Test fun strongEtagAndRange() {
        assertEquals("\"abc\"",TransferPolicy.strongEtag("\"abc\""))
        assertNull(TransferPolicy.strongEtag("W/\"abc\""))
        assertEquals(TransferPolicy.Range(100,999,1000),TransferPolicy.parseRange("bytes 100-999/1000"))
        assertNull(TransferPolicy.parseRange("bytes 100-1000/1000"))
        assertNull(TransferPolicy.parseRange("bytes 100-999/*"))
    }
    @Test fun checksSignaturesAndSha1() {
        assertTrue(TransferPolicy.signature(byteArrayOf(26,69,-33,-93),"webm"))
        assertTrue(TransferPolicy.signature("0000ftyp0000".toByteArray(),"mp4"))
        assertFalse(TransferPolicy.signature("<html>error".toByteArray(),"mp4"))
        val hash="a".repeat(40)
        assertTrue(TransferPolicy.validHash(hash,hash))
        assertFalse(TransferPolicy.validHash(hash,"b".repeat(40)))
        assertTrue(TransferPolicy.validHash(null,hash))
    }
}
