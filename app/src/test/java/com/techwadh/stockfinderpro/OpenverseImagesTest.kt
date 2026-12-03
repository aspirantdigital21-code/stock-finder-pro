package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.providers.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class OpenverseImagesTest{
    private val id="4bc43a04-ef46-4544-a0c1-63c63f56e276"
    private fun row()=JSONObject().put("id",id).put("title","Tree").put("mature",false)
        .put("license","by").put("license_version","4.0").put("license_url","https://creativecommons.org/licenses/by/4.0/")
        .put("creator","Artist").put("foreign_landing_url","https://commons.wikimedia.org/wiki/File:Tree.jpg")
        .put("source","wikimedia").put("thumbnail","https://evil.example/image.jpg")
    @Test fun requestsAndThumbnailIsolation(){
        val q=OpenverseImageParser.queryUrl("tree & sky",2,OpenverseImageFilter.OPEN)
        assertEquals("api.openverse.org",q.host);assertEquals("cc0,by",q.queryParameter("license"))
        assertEquals("false",q.queryParameter("mature"));assertEquals("2",q.queryParameter("page"))
        val thumb=OpenverseImageParser.thumbUrl(id)
        assertEquals("https://api.openverse.org/v1/images/"+id+"/thumb/",thumb)
        assertTrue(OpenverseImageParser.allowedThumbnail(thumb.toHttpUrl()))
        assertFalse(OpenverseImageParser.allowedThumbnail((thumb+"?full_size=true").toHttpUrl()))
        assertFalse(OpenverseImageParser.allowedThumbnail(thumb.replace("api.openverse.org","api.openverse.org.evil.test").toHttpUrl()))
        assertFalse(OpenverseImageParser.allowedThumbnail(OpenverseImageParser.detailUrl(id)))
        assertThrows(IllegalArgumentException::class.java){OpenverseImageParser.detailUrl("../evil")}
    }
    @Test fun conservativeLicenseAndMaturity(){
        val filter=OpenverseImageFilter.OPEN
        val r=OpenverseImageParser.parseItem(row(),filter)!!
        assertEquals(OpenverseImageParser.thumbUrl(id),r.thumbnail)
        assertEquals("CC BY 4.0",r.evidence.licenseLabel)
        assertNull(OpenverseImageParser.parseItem(row().put("mature",true),filter))
        assertNull(OpenverseImageParser.parseItem(row().apply{remove("mature")},filter))
        assertNull(OpenverseImageParser.parseItem(row().put("creator",""),filter))
        assertNull(OpenverseImageParser.parseItem(row().put("license","by-nc"),filter))
        assertNull(OpenverseImageParser.parseItem(row().put("license_version","3.0"),filter))
        assertNull(OpenverseImageParser.parseItem(row().put("foreign_landing_url","https://user:pass@example.org/a"),filter))
        assertNull(OpenverseImageParser.parseItem(row().put("license_url","https://creativecommons.org.evil.test/licenses/by/4.0/"),filter))
    }
    @Test fun paginationUsesCountsAndDeduplicates(){
        val body=JSONObject().put("result_count",100).put("page_count",9)
            .put("results",JSONArray().put(row()).put(row()))
        val p=OpenverseImageParser.parse(body,1,OpenverseImageFilter.OPEN)
        assertEquals(1,p.items.size);assertEquals("2",p.next?.get("page"))
        assertNull(OpenverseImageParser.parse(body,9,OpenverseImageFilter.OPEN).next)
    }
}
