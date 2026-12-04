package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.providers.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class CommonsImageImportTest{
    private val name="Sample.jpg"
    private val id="12345678-1234-1234-1234-123456789abc"
    private val license="https://creativecommons.org/licenses/by/4.0/"
    private val item=OpenverseImage(AssetIdentity("OPENVERSE",id),"Sample",RightsEvidence("CC BY 4.0",license,"Artist",
        "https://commons.wikimedia.org/wiki/File:"+name,"Artist","review"),"wikimedia",10,20,"","", "by","https://openverse.org/image/"+id)
    private fun body():JSONObject{
        val ext=JSONObject()
        mapOf("LicenseShortName" to "CC BY 4.0","LicenseUrl" to license,"Artist" to "Artist","Credit" to "Own work").forEach{(k,v)->ext.put(k,JSONObject().put("value",v))}
        val info=JSONObject().put("url",CommonsImagePolicy.originalUrl(name)).put("mime","image/jpeg").put("size",100)
            .put("width",10).put("height",20).put("sha1","a".repeat(40)).put("extmetadata",ext)
        return JSONObject().put("query",JSONObject().put("pages",org.json.JSONArray().put(JSONObject().put("ns",6).put("title","File:"+name).put("imageinfo",org.json.JSONArray().put(info)))))
    }
    private fun info(o:JSONObject)=o.getJSONObject("query").getJSONArray("pages").getJSONObject(0).getJSONArray("imageinfo").getJSONObject(0)
    @Test fun originalDnsFiltersAndFailsClosed(){
        fun ip(value:String)=java.net.InetAddress.getByName(value)
        val allowed=ip("185.15.58.240")
        val rejected=listOf(ip("127.0.0.1"),ip("10.0.0.1"),ip("169.254.1.2"),ip("100.64.0.1"),ip("::1"))
        var calls=0
        val delegate=object:okhttp3.Dns{
            override fun lookup(hostname:String):List<java.net.InetAddress>{
                calls++
                return rejected+allowed
            }
        }
        val dns=CommonsOriginalDns(delegate)
        assertEquals(listOf(allowed),dns.lookup("upload.wikimedia.org"))
        try{dns.lookup("example.org");fail("Unexpected host resolved")}catch(_:java.net.UnknownHostException){}
        assertEquals(1,calls)
        val blocked=CommonsOriginalDns(object:okhttp3.Dns{
            override fun lookup(hostname:String)=rejected
        })
        try{blocked.lookup("upload.wikimedia.org");fail("Non-public addresses accepted")}catch(_:java.net.UnknownHostException){}
    }
    @Test fun exactSourceAndRoute(){
        val c=requireNotNull(CommonsImageResolver.parse(item,body(),1))
        assertEquals(name,c.origin.fileName)
        assertNotNull(MediaIngestionPolicy.route(AssetIdentity("WIKIMEDIA",name),MediaKind.IMAGE,c.origin.originalUrl))
        assertNull(MediaIngestionPolicy.route(AssetIdentity("WIKIMEDIA",name),MediaKind.IMAGE,c.origin.originalUrl+"?x=1"))
        assertNull(MediaIngestionPolicy.route(AssetIdentity("OPENVERSE",id),MediaKind.IMAGE,c.origin.originalUrl))
        assertNull(CommonsImagePolicy.fileName("https://commons.wikimedia.org.evil.test/wiki/File:"+name))
        assertNull(CommonsImagePolicy.fileName("https://commons.wikimedia.org/wiki/File:Bad%2FName.jpg"))
    }
    @Test fun sourceMismatchAndRestrictionsDenied(){
        val bad=body();info(bad).put("url","https://upload.wikimedia.org/wikipedia/commons/other.jpg")
        assertNull(CommonsImageResolver.parse(item,bad,1))
        val changed=body();info(changed).getJSONObject("extmetadata").getJSONObject("LicenseUrl").put("value","https://creativecommons.org/licenses/by/3.0/")
        assertNull(CommonsImageResolver.parse(item,changed,1))
        val restricted=body();info(restricted).getJSONObject("extmetadata").put("Restrictions",JSONObject().put("value","personality rights"))
        assertNull(CommonsImageResolver.parse(item,restricted,1))
        val huge=body();info(huge).put("size",StoredMediaCodec.MAX_ITEM_BYTES+1)
        assertNull(CommonsImageResolver.parse(item,huge,1))
        assertFalse(CommonsImageResolver.eligible(item.copy(licenseCode="by-sa")))
    }
    @Test fun localV1AndSourceV2RoundTrip(){
        val origin=requireNotNull(CommonsImageResolver.parse(item,body(),1)).origin
        val local=StoredMedia(UUID.randomUUID().toString(),"Local",MediaKind.IMAGE,"image/jpeg",100,"b".repeat(64),10,20,1,"")
        assertEquals(1,JSONObject(StoredMediaCodec.encode(local)).getInt("version"))
        assertEquals(local,StoredMediaCodec.decode(StoredMediaCodec.encode(local)))
        val linked=local.copy(origin=origin)
        assertEquals(2,JSONObject(StoredMediaCodec.encode(linked)).getInt("version"))
        assertEquals(linked,StoredMediaCodec.decode(StoredMediaCodec.encode(linked)))
        assertTrue(origin.attribution().contains(license))
        assertFalse(StoredMediaCodec.valid(linked.copy(origin=origin.copy(creator=""))))
    }
}
