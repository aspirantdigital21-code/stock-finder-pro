package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.explore.*
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.transfer.TransferPolicy
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class SearchSnapshotTest {
    @Test fun restoresFullSessionAndExpiresResults() {
        val clip=Footage(Provider.WIKIMEDIA,"7","Test","Creator","https://commons.wikimedia.org/wiki/File:Test.webm",
            "https://thumb.wikimedia.org/a.jpg",10.0,"CC BY 4.0",null,"","",
            listOf(Rendition("https://upload.wikimedia.org/a.webm",640,360,100,"video/webm")))
        val filters=Filters(quality=Quality.HD)
        val snapshot=SearchSnapshot("robot",filters,Filters(),listOf(clip),
            listOf(Lane(Provider.WIKIMEDIA,"robot",mapOf("gsroffset" to "12"))),1,true,1000L,true)
        val raw=SnapshotCodec.encode(snapshot)
        assertEquals(snapshot,SnapshotCodec.decode(raw,2000L))
        val expired=SnapshotCodec.decode(raw,1000L+SnapshotCodec.TTL)
        assertEquals("robot",expired.query)
        assertEquals(filters,expired.filters)
        assertTrue(expired.results.isEmpty())
        assertFalse(expired.started)
    }
    @Test fun sizePolicyDoesNotWeakenWikimedia() {
        assertTrue(TransferPolicy.sizeAccepted(Provider.PIXABAY,100,120))
        assertFalse(TransferPolicy.sizeAccepted(Provider.WIKIMEDIA,100,120))
        assertFalse(TransferPolicy.sizeAccepted(Provider.PIXABAY,100,TransferPolicy.MAX_BYTES+1))
        assertFalse(TransferPolicy.sizeAccepted(Provider.PIXABAY,100,0))
    }
}
