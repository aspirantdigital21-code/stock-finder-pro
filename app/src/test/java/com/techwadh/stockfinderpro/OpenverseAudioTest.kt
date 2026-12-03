package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.providers.*
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class OpenverseAudioTest{
    private val id="4bc43a04-ef46-4544-a0c1-63c63f56e276"
    private fun row()=JSONObject().put("id",id).put("title","Rain").put("mature",false)
        .put("license","by").put("license_version","4.0").put("license_url","https://creativecommons.org/licenses/by/4.0/")
        .put("creator","Artist").put("foreign_landing_url","https://example.org/rain")
        .put("source","example").put("category","sound_effect").put("duration",1234L)
        .put("url","https://evil.example/file.mp3")
    @Test fun audioQueryAndIdentity(){
        val filter=AudioDiscoveryFilter(OpenverseLicenseFilter.OPEN,AudioCategory.EFFECTS)
        val q=OpenverseAudioParser.queryUrl("rain & wind",2,filter)
        assertEquals("api.openverse.org",q.host)
        assertEquals("/v1/audio/",q.encodedPath)
        assertEquals("sound_effect",q.queryParameter("category"))
        assertEquals("cc0,by",q.queryParameter("license"))
        assertEquals("rain & wind",q.queryParameter("q"))
        assertEquals("false",q.queryParameter("mature"))
        assertEquals("2",q.queryParameter("page"))
        assertEquals("https://openverse.org/audio/"+id,OpenverseAudioParser.catalogUrl(id))
        assertThrows(IllegalArgumentException::class.java){OpenverseAudioParser.detailUrl("../bad")}
        assertThrows(IllegalArgumentException::class.java){OpenverseAudioParser.queryUrl("rain",101,filter)}
    }
    @Test fun rightsAndDuration(){
        val filter=AudioDiscoveryFilter(category=AudioCategory.EFFECTS)
        val r=OpenverseAudioParser.parseItem(row(),filter)!!
        assertEquals("OPENVERSE_AUDIO:"+id,r.identity.key)
        assertEquals(1234L,r.durationMs)
        assertEquals("CC BY 4.0",r.evidence.licenseLabel)
        assertNull(OpenverseAudioParser.parseItem(row().put("category","music"),filter))
        assertNull(OpenverseAudioParser.parseItem(row().put("license","by-nc"),filter))
        assertNull(OpenverseAudioParser.parseItem(row().put("mature",true),filter))
        assertNull(OpenverseAudioParser.parseItem(row().put("creator",""),filter))
        assertNull(OpenverseAudioParser.parseItem(row().put("license_url","https://creativecommons.org.evil.test/licenses/by/4.0/"),filter))
        assertNull(OpenverseAudioParser.parseItem(row().put("duration",-1),filter)!!.durationMs)
        assertEquals("0:01",com.techwadh.stockfinderpro.feature.explore.audioDuration(r.durationMs))
    }
    @Test fun pagesAndCuratedLinks(){
        val body=JSONObject().put("result_count",40).put("page_count",4).put("results",JSONArray().put(row()).put(row()))
        val filter=AudioDiscoveryFilter()
        val p=OpenverseAudioParser.parse(body,1,filter)
        assertEquals(1,p.items.size);assertEquals("2",p.next?.get("page"))
        assertNull(OpenverseAudioParser.parse(body,4,filter).next)
        assertEquals(5,CitizenDjCollection.entries.size)
        assertTrue(CitizenDjCollection.entries.all{CitizenDjCollections.allowed(it.url)})
        assertTrue(CitizenDjCollections.allowed(CitizenDjCollections.GUIDE))
        assertFalse(CitizenDjCollections.allowed("https://citizen-dj.labs.loc.gov.evil.test/"))
        assertFalse(CitizenDjCollections.allowed(CitizenDjCollections.HOME+"unknown/"))
    }
}
