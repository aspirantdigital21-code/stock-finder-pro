package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.feature.library.AssetReferenceMatcher
import org.junit.Assert.*
import org.junit.Test

class AssetReferenceTest{
    private fun ref(id:String="1",title:String="Mountain sunrise",description:String="")=
        AssetReferencePolicy.make(AssetIdentity("NASA_SVS",id),MediaKind.VIDEO,title,"NASA","Review required","Credit",description,"https://svs.gsfc.nasa.gov/"+id+"/")
    @Test fun roundTripAndUpdate(){
        val a=ref()
        val saved=AssetReferencePolicy.upsert(emptyList(),a,10)
        assertEquals(saved,AssetReferencePolicy.decode(AssetReferencePolicy.encode(saved)))
        val updated=AssetReferencePolicy.upsert(saved,a.copy(title="New title"),20)
        assertEquals(1,updated.size);assertEquals("New title",updated.single().title)
        assertEquals(20L,updated.single().savedAt)
        assertThrows(IllegalArgumentException::class.java){AssetReferencePolicy.decode("""{"version":2,"items":[]}""")}
    }
    @Test fun sourceAndCapacity(){
        assertFalse(AssetReferencePolicy.valid(ref().copy(sourceUrl="https://svs.gsfc.nasa.gov.evil.test/1/")))
        assertFalse(AssetReferencePolicy.valid(ref().copy(kind=MediaKind.AUDIO)))
        assertNull(AssetReferencePolicy.source(AssetIdentity("COVERR","1"),MediaKind.VIDEO))
        val list=(1..200).map{ref(it.toString())}
        assertThrows(IllegalStateException::class.java){AssetReferencePolicy.upsert(list,ref("201"),1)}
        assertEquals(200,AssetReferencePolicy.upsert(list,ref("1"),1).size)
        assertThrows(IllegalArgumentException::class.java){AssetReferencePolicy.encode(listOf(ref(),ref()))}
    }
    @Test fun metadataMatchAndKind(){
        val a=ref("1","Mountain sunrise")
        val b=ref("2","Landscape","Mountain sunrise")
        val c=ref("3","Ocean")
        val rows=AssetReferenceMatcher.rank(listOf(c,b,a),"mountain",MediaKind.VIDEO)
        assertEquals(listOf(a,b),rows.map{it.reference})
        assertTrue(rows.first().score>rows.last().score)
        assertEquals(a,AssetReferenceMatcher.rank(listOf(a,c),"पहाड़",MediaKind.VIDEO).first().reference)
        assertTrue(AssetReferenceMatcher.rank(listOf(a),"mountain",MediaKind.IMAGE).isEmpty())
    }
}
