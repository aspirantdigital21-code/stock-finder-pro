package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.transfer.TransferPolicy
import com.techwadh.stockfinderpro.feature.studio.*
import com.techwadh.stockfinderpro.providers.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PexelsIntegrationTest {
    private val body=JSONObject("""{"id":123,"url":"https://www.pexels.com/video/woman-walking-beach-123/","image":"https://images.pexels.com/videos/123/pic.jpg","duration":15,"user":{"name":"Creator"},"video_files":[{"file_type":"video/mp4","width":1280,"height":720,"link":"https://videos.pexels.com/video-files/123/clip.mp4"},{"file_type":"video/mp4","width":1920,"height":1080,"link":"https://evil.test/clip.mp4"}]}""")
    @Test fun singleVideoLookupUsesDocumentedEndpoint(){
        val url=PexelsParser.videoLookupUrl("2499611")
        assertEquals("https://api.pexels.com/v1/videos/videos/2499611",url.toString())
        assertNull(url.queryParameter("key"))
        for(id in listOf("0","-1","abc","1/2","001")) {
            assertThrows(IllegalArgumentException::class.java){PexelsParser.videoLookupUrl(id)}
        }
    }
    @Test fun parsesTrustedMediaAndAttribution(){
        val clip=requireNotNull(PexelsParser.video(body))
        assertEquals("PEXELS:123",clip.key)
        assertEquals("woman walking beach",clip.title)
        assertEquals("Creator",clip.creator)
        assertTrue(clip.credit.contains(clip.sourceUrl))
        assertEquals(1,clip.renditions.size)
        assertEquals(1,TransferPolicy.options(clip).size)
        assertTrue(Filters(license=LicenseFilter.PEXELS).accepts(clip))
        assertFalse(Filters(license=LicenseFilter.PIXABAY).accepts(clip))
        assertFalse(TransferPolicy.canExportOriginal(Provider.PEXELS))
        assertTrue(TransferPolicy.canExportOriginal(Provider.PIXABAY))
        assertNull(SearchPolicy.mediaUrl("https://images.pexels.com/video.mp4",Provider.PEXELS))
        assertNull(SearchPolicy.sourceUrl("https://api.pexels.com/video/123/",Provider.PEXELS))
    }
    @Test fun scenesAndBackupSupportPexels(){
        val s=SceneSearch.start("beach",listOf("beach"),Source.ALL,true,true)
        assertEquals(3,s.lanes.size)
        assertEquals(listOf(Provider.PEXELS),SceneSearch.start("beach",listOf("beach"),Source.PEXELS,true,true).lanes.map{it.provider})
        val clip=requireNotNull(PexelsParser.video(body))
        val ref=StudioClip(clip.key,clip.title,clip.provider.label,clip.creator,clip.sourceUrl,clip.license,clip.credit,clip.restrictions,clip.thumbnail,15000)
        val p=StudioProject(title="Beach",scenes=listOf(StudioScene("Beach","beach",4,ref)),source=Source.PEXELS)
        assertEquals(p,ProjectBackup.decode(ProjectBackup.encode(listOf(p))).single())
    }
    @Test fun paginationRejectsUntrustedNextLink(){
        val page=JSONObject().put("videos",org.json.JSONArray().put(body)).put("next_page","https://api.pexels.com/v1/videos/search?page=2")
        assertEquals(mapOf("page" to "2"),PexelsParser.page(page,1,false).next)
        page.put("next_page","https://evil.test/?page=2")
        assertNull(PexelsParser.page(page,1,false).next)
    }
}
