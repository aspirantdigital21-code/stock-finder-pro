package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.providers.*
import com.techwadh.stockfinderpro.feature.library.AssetReferenceMatcher
import com.techwadh.stockfinderpro.core.media.StaleSessionCleanup
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class Phase4RegressionTest{
    private fun ref(id:String,title:String)=AssetReferencePolicy.make(
        AssetIdentity("NASA_SVS",id),MediaKind.VIDEO,title,"NASA","Review required","NASA","",
        "https://svs.gsfc.nasa.gov/"+id+"/")
    @Test fun partialLanesAndFailureIsolation()=runBlocking{
        val a=ref("1","Mountain");val b=ref("2","Ocean")
        val published=mutableListOf<CatalogLane>()
        val lanes:List<Pair<String,suspend ()->List<AssetReference>>> = listOf(
            "First" to suspend {listOf(a)},
            "Error" to suspend {throw IllegalStateException("internal error")},
            "Timeout" to suspend {delay(1000);emptyList<AssetReference>()},
            "Skipped" to suspend {error("Skipped lane must not execute")},
            "Last" to suspend {listOf(b)}
        )
        val result=CombinedCatalogSearch.runLanes(lanes,timeoutMs=100,skipped=setOf("Skipped"),onLane={published.add(it)})
        assertEquals(result,published)
        assertEquals(listOf(a,b),result.flatMap{it.items})
        assertEquals("Request timed out",result[2].note)
        assertTrue(result[3].note.startsWith("Skipped"))
    }
    @Test fun callerCancellationPropagatesAndKeepsPublishedLane()=runBlocking{
        val a=ref("1","Mountain");val published=mutableListOf<CatalogLane>()
        val lanes:List<Pair<String,suspend ()->List<AssetReference>>> = listOf(
            "First" to suspend {listOf(a)},
            "Cancelled" to suspend {throw CancellationException("cancel")},
            "Never" to suspend {error("Cancellation must stop the next lane")}
        )
        try{
            CombinedCatalogSearch.runLanes(lanes,onLane={published.add(it)})
            fail("Cancellation was swallowed")
        }catch(_:CancellationException){assertEquals(listOf(a),published.flatMap{it.items})}
    }
    @Test fun combinedRankingRetainsUnmatchedWithoutChangingSavedFilter(){
        val a=ref("1","Mountain");val b=ref("2","Ocean")
        assertEquals(listOf(a),AssetReferenceMatcher.rank(listOf(b,a),"mountain",MediaKind.VIDEO).map{it.reference})
        val combined=AssetReferenceMatcher.rank(listOf(b,a),"mountain",MediaKind.VIDEO,includeUnmatched=true)
        assertEquals(listOf(a,b),combined.map{it.reference})
        assertEquals(0,combined.last().score)
        assertTrue(AssetReferenceMatcher.rank(listOf(a),"mountain",MediaKind.AUDIO,includeUnmatched=true).isEmpty())
    }
    @Test fun reviewBoundaryAndCleanup(){
        assertFalse(CoverrApproval.apiEnabled())
        assertNull(AssetReferencePolicy.source(AssetIdentity("COVERR","1"),MediaKind.VIDEO))
        assertNull(AssetReferencePolicy.source(AssetIdentity("NASA_SVS","1"),MediaKind.IMAGE))
        val now=StaleSessionCleanup.MIN_AGE_MS*2
        val id="12345678-1234-1234-1234-123456789abc"
        assertTrue(StaleSessionCleanup.eligible("image_video_"+id,1,now))
        assertFalse(StaleSessionCleanup.eligible("image_video_"+id,now-1,now))
        assertFalse(StaleSessionCleanup.eligible("project_audio_"+id,1,now))
    }
}
