package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.feature.explore.*
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class PaginationPolicyTest {
    @Test fun continuesPastOldLimits() {
        assertTrue(PaginationPolicy.canLoad(true,true,103))
        assertTrue(PaginationPolicy.canLoad(true,true,160))
        assertEquals(9,PaginationPolicy.nextPixabayPage(8,500,20))
        assertEquals(25,PaginationPolicy.nextPixabayPage(24,500,20))
        assertNull(PaginationPolicy.nextPixabayPage(25,500,20))
        assertNull(PaginationPolicy.nextPixabayPage(1,500,0))
        assertEquals(26,PaginationPolicy.nextPixabayPage(25,600,20))
    }
    @Test fun distinguishesGalleryWindowFromProviderEnd() {
        assertTrue(PaginationPolicy.windowFull(true,true,1200))
        assertFalse(PaginationPolicy.windowFull(true,false,1200))
        assertFalse(PaginationPolicy.canLoad(true,false,103))
        assertTrue(PaginationPolicy.canLoad(true,true,0))
    }
    @Test fun preservesRestoredCursorBeyondOldRoundLimit() {
        val lane=Lane(Provider.PIXABAY,"trees",mapOf("page" to "12"),false,500,2200)
        val old=SearchSnapshot("trees",Filters(),Filters(),emptyList(),listOf(lane),11,true,1000L,false)
        assertEquals(old,SnapshotCodec.decode(SnapshotCodec.encode(old),2000L))
    }
    @Test fun appendDoesNotTruncateAtOld160Limit() {
        val list=(1..200).map { id -> Footage(Provider.PIXABAY,id.toString(),"Tree","Creator",
            "https://pixabay.com/videos/tree-$id/",null,10.0,"Pixabay Content License",null,"","",
            listOf(Rendition("https://cdn.pixabay.com/video/$id.mp4",640,360,100,"video/mp4"))) }
        assertEquals(200,SearchPolicy.appendUnique(emptyList(),list,Filters()).size)
    }
}
