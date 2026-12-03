package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.providers.*
import com.techwadh.stockfinderpro.core.assets.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ArchiveCatalogTest{
    @Test fun fixedSearchScopeAndMetadataPath(){
        val q=ArchiveCatalogParser.queryUrl("old city\" OR *:*",ArchiveCollection.PRELINGER,2)
        assertEquals("archive.org",q.host)
        assertEquals("mediatype:movies AND collection:prelinger AND (\"old city OR\")",q.queryParameter("q"))
        assertEquals("12",q.queryParameter("rows"));assertEquals("2",q.queryParameter("page"))
        assertTrue(q.queryParameterValues("fl[]").contains("licenseurl"))
        assertEquals("https://archive.org/metadata/film-1930/metadata",ArchiveCatalogParser.metadataUrl("film-1930").toString())
        assertThrows(IllegalArgumentException::class.java){ArchiveCatalogParser.metadataUrl("../evil")}
        assertThrows(IllegalArgumentException::class.java){ArchiveCatalogParser.queryUrl("film",ArchiveCollection.ALL,101)}
    }
    @Test fun parseFiltersCollectionTypeAndUnsafeIdentity(){
        val json=JSONObject("""{"response":{"numFound":35,"docs":[{"identifier":"film-1","mediatype":"movies","title":"Historic Film","collection":["prelinger","movies"],"creator":["Creator A","Creator B"],"licenseurl":"http://creativecommons.org/licenses/by-nc/3.0/"},{"identifier":"film-2","mediatype":"movies","title":"Other","collection":"movies"},{"identifier":"book","mediatype":"texts","title":"Book","collection":"prelinger"},{"identifier":"../evil","mediatype":"movies","title":"Bad","collection":"prelinger"}]}}""")
        val p=ArchiveCatalogParser.parse(json,ArchiveCollection.PRELINGER,1)
        val item=p.items.single()
        assertEquals("INTERNET_ARCHIVE:film-1",item.identity.key)
        assertEquals("Creator A · Creator B",item.creator)
        assertEquals("https://archive.org/details/film-1",item.sourceUrl)
        assertEquals("2",p.next?.get("page"))
        assertEquals(EditEligibility.BLOCKED,ArchiveCatalogParser.rightsAssessment(item).eligibility)
        assertEquals(2,ArchiveCatalogParser.parse(json,ArchiveCollection.ALL,1).items.size)
        assertFalse(ArchiveCatalogParser.sourceAllowed(item.copy(sourceUrl="https://archive.org.evil.test/")))
        assertNull(ArchiveCatalogParser.parse(json,ArchiveCollection.ALL,100).next)
    }
    @Test fun refreshNeverClearsUploaderClaims(){
        val json=JSONObject("""{"result":{"identifier":"film-1","mediatype":"movies","title":"Film","collection":"prelinger","licenseurl":"https://creativecommons.org/publicdomain/zero/1.0/","rights":"Public domain claim"}}""")
        val item=ArchiveCatalogParser.resolved("film-1",json,ArchiveCollection.PRELINGER)!!
        assertEquals(EditEligibility.REVIEW,ArchiveCatalogParser.rightsAssessment(item).eligibility)
        assertEquals(EditEligibility.REVIEW,ArchiveCatalogParser.rightsAssessment(item.copy(licenseUrls=listOf("https://creativecommons.org.evil.test/licenses/by/4.0/"))).eligibility)
        assertNull(ArchiveCatalogParser.resolved("other",json,ArchiveCollection.ALL))
        assertNull(ArchiveCatalogParser.resolved("film-1",JSONObject("""{"result":{"identifier":"film-1","mediatype":"movies","title":"Film","collection":"other"}}"""),ArchiveCollection.PRELINGER))
    }
}
