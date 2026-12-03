package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.MediaKind
import com.techwadh.stockfinderpro.providers.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class HeritageCatalogTest{
    @Test fun fixedEndpointsAndCredentialSeparation(){
        val e=HeritageParser.queryUrl(HeritageSource.EUROPEANA,"railway",2,HeritageFilter(MediaKind.VIDEO))
        assertEquals("api.europeana.eu",e.host);assertEquals("TYPE:VIDEO",e.queryParameter("qf"))
        assertEquals("13",e.queryParameter("start"));assertEquals("open",e.queryParameter("reusability"))
        assertNull(e.queryParameter("wskey"))
        assertEquals("test-key-123",HeritageParser.request(HeritageSource.EUROPEANA,e,"test-key-123").header("X-Api-Key"))
        val loc=HeritageParser.queryUrl(HeritageSource.LOC,"railway",2,HeritageFilter(MediaKind.AUDIO))
        assertEquals("/audio/",loc.encodedPath);assertEquals("2",loc.queryParameter("sp"))
        assertNull(HeritageParser.request(HeritageSource.LOC,loc,null).header("X-Api-Key"))
        assertThrows(IllegalArgumentException::class.java){HeritageParser.request(HeritageSource.EUROPEANA,loc,"test-key-123")}
        assertThrows(IllegalArgumentException::class.java){HeritageParser.request(HeritageSource.LOC,loc,"test-key-123")}
    }
    @Test fun europeanaFiltersRightsAndIdentity(){
        val body=JSONObject("""{"success":true,"totalResults":30,"items":[{"id":"/123/abc","type":"IMAGE","title":["Railway"],"rights":["http://creativecommons.org/publicdomain/mark/1.0/"]},{"id":"/123/nd","type":"IMAGE","title":["Restricted"],"rights":["https://creativecommons.org/licenses/by-nd/4.0/"]},{"id":"/123/../evil","type":"IMAGE","title":["Bad"]},{"id":"/123/audio","type":"SOUND","title":["Audio"]}]}""")
        val p=HeritageParser.parse(HeritageSource.EUROPEANA,body,1,HeritageFilter())
        assertEquals(1,p.items.size);assertEquals("https://www.europeana.eu/en/item/123/abc",p.items.single().sourceUrl)
        assertEquals("2",p.next?.get("page"));assertTrue(HeritageParser.allowedSource(p.items.single()))
        val all=HeritageParser.parse(HeritageSource.EUROPEANA,body,1,HeritageFilter(openOnly=false))
        assertEquals(2,all.items.size);assertTrue(HeritageParser.rightsLabel(all.items.last()).contains("NC / ND"))
        assertFalse(HeritageParser.allowedSource(p.items.single().copy(sourceUrl="https://www.europeana.eu.evil.test/")))
    }
    @Test fun locIdentityFormatAndPagination(){
        val body=JSONObject("""{"pagination":{"of":30,"total":3},"results":[{"id":"http://www.loc.gov/item/1234/","title":"Photo","online_format":["image"],"contributor":["Artist"]},{"id":"https://www.loc.gov/item/5678/","title":"Restricted","online_format":["image"],"access_restricted":true},{"id":"https://evil.test/item/9/","title":"Bad","online_format":["image"]},{"id":"https://www.loc.gov/item/999/","title":"Wrong kind","online_format":["audio"]}]}""")
        val p=HeritageParser.parse(HeritageSource.LOC,body,1,HeritageFilter())
        assertEquals(1,p.items.size);assertEquals("https://www.loc.gov/item/1234/",p.items.single().sourceUrl)
        assertEquals(30,p.total);assertEquals("2",p.next?.get("page"))
        assertNull(HeritageParser.parse(HeritageSource.LOC,body,3,HeritageFilter()).next)
        assertNull(HeritageParser.locId("https://www.loc.gov/item/1234/?x=1"))
        assertNull(HeritageParser.resolvedLoc("different",JSONObject("""{"item":{"id":"https://www.loc.gov/item/1234/","title":"Photo","online_format":["image"]}}"""),MediaKind.IMAGE))
    }
}
