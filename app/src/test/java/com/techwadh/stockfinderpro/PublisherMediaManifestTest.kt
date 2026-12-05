package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class PublisherMediaManifestTest {
    private val page=requireNotNull(UrlVideoPolicy.url("https://media.example.org/watch"))
    private val valid="""{"version":1,"page":"https://media.example.org/watch","videos":[{"url":"/video.mp4","mime":"video/mp4","play":true,"download":true,"edit":true}]}"""
    @Test fun explicitEndpointOnly(){
        assertEquals("https://media.example.org/catalog.json",PublisherMediaManifest.endpoint(page,listOf("/catalog.json")).toString())
        for(headers in listOf(emptyList(),listOf("/a.json","/b.json"),listOf("//other.example.org/a.json"),
            listOf("https://other.example.org/a.json"),listOf("/a.json?token=x"),listOf("/a%2f.json"),listOf("/a.mp4"))){
            assertNull(PublisherMediaManifest.endpoint(page,headers))
        }
    }
    @Test fun permissionAndIdentity(){
        assertEquals(listOf("https://media.example.org/video.mp4"),PublisherMediaManifest.parse(page,valid).map{it.toString()})
        val variants=listOf(valid.replace("\"edit\":true","\"edit\":false"),
            valid.replace("\"download\":true","\"download\":\"true\""),
            valid.replace("/video.mp4","https://other.example.org/video.mp4"),
            valid.replace("/video.mp4","/video.mp4?token=x"),
            valid.replace("video/mp4","video/webm"),
            valid.replace("/watch","/another"),valid.replace("\"version\":1","\"version\":2"))
        variants.forEach{raw->
            assertTrue(runCatching{PublisherMediaManifest.parse(page,raw)}.isFailure)
        }
        val duplicate=JSONObject(valid)
        val items=duplicate.getJSONArray("videos")
        items.put(items.getJSONObject(0))
        assertTrue(runCatching{PublisherMediaManifest.parse(page,duplicate.toString())}.isFailure)
    }
    @Test fun unsupportedEmbeddedPageStillRejected(){
        val result=UrlVideoPolicy.inspect(page,"<iframe src='/player'></iframe>")
        assertEquals(UrlIssue.PLAYER,result.issue)
        assertTrue(result.candidates.isEmpty())
    }
}
