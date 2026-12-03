package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.providers.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ScienceCatalogTest{
    @Test fun fixedRequestsAndPagination(){
        val n=ScienceCatalogParser.queryUrl(ScienceSource.NASA,"moon & stars",2)
        assertEquals("images-api.nasa.gov",n.host)
        assertEquals("moon & stars",n.queryParameter("q"))
        assertEquals("video",n.queryParameter("media_type"))
        assertEquals("2",n.queryParameter("page"))
        val s=ScienceCatalogParser.queryUrl(ScienceSource.NASA_SVS,"earth",3)
        assertEquals("svs.gsfc.nasa.gov",s.host)
        assertEquals("24",s.queryParameter("offset"))
        assertEquals("12",s.queryParameter("limit"))
        assertThrows(IllegalArgumentException::class.java){ScienceCatalogParser.queryUrl(ScienceSource.NASA,"moon",101)}
        assertThrows(IllegalArgumentException::class.java){ScienceCatalogParser.resolveUrl(ScienceSource.NASA,"../evil")}
    }
    @Test fun nasaVideoOnlyAndNoUntrustedLinks(){
        val body=JSONObject("""{"collection":{"metadata":{"total_hits":30},"links":[{"rel":"next","href":"https://evil.example"}],"items":[{"data":[{"nasa_id":"Apollo-11","media_type":"video","title":"Apollo footage","center":"JSC"}],"href":"https://evil.example/a"},{"data":[{"nasa_id":"image-1","media_type":"image","title":"Image"}]},{"data":[{"nasa_id":"../evil","media_type":"video","title":"Bad"}]}]}}""")
        val p=ScienceCatalogParser.parse(ScienceSource.NASA,body,1)
        assertEquals(1,p.items.size)
        assertEquals("https://images.nasa.gov/details/Apollo-11",p.items.single().sourceUrl)
        assertEquals("2",p.next?.get("page"))
        assertTrue(ScienceCatalogParser.sourceAllowed(p.items.single()))
        assertFalse(ScienceCatalogParser.sourceAllowed(p.items.single().copy(sourceUrl="https://images.nasa.gov.evil.example/")))
        assertNull(ScienceCatalogParser.parse(ScienceSource.NASA,body,100).next)
    }
    @Test fun svsCatalogTypesAndIdentity(){
        val body=JSONObject("""{"count":20,"next":"https://evil.example","results":[{"id":5101,"result_type":"Visualization","title":"Sea Surface Temperature","url":"https://evil.example"},{"id":5102,"result_type":"Gallery","title":"Gallery"},{"id":5103,"result_type":"Produced Video","title":"Science Film"}]}""")
        val p=ScienceCatalogParser.parse(ScienceSource.NASA_SVS,body,1)
        assertEquals(listOf("5101","5103"),p.items.map{it.identity.externalId})
        assertEquals("https://svs.gsfc.nasa.gov/5101/",p.items.first().sourceUrl)
        assertEquals("2",p.next?.get("page"))
        assertNull(ScienceCatalogParser.resolved(ScienceSource.NASA_SVS,"5102",JSONObject("""{"id":5101,"page_type":"Visualization","title":"Different ID"}""")))
        assertNotNull(ScienceCatalogParser.resolved(ScienceSource.NASA_SVS,"5101",JSONObject("""{"id":5101,"page_type":"Visualization","title":"SST"}""")))
    }
}
