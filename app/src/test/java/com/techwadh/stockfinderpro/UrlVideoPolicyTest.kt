package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.UnknownHostException

class UrlVideoPolicyTest{
    private val page=requireNotNull(UrlVideoPolicy.url("https://media.example.org/page"))
    @Test fun urlAndOriginRules(){
        assertNotNull(UrlVideoPolicy.url("https://media.example.org/movie.mp4"))
        listOf("http://media.example.org/a.mp4","https://127.0.0.1/a.mp4","https://localhost/a.mp4",
            "https://user@media.example.org/a.mp4","https://media.example.org:8443/a.mp4","https://media.example.org/a.mp4?token=x",
            "https://media.example.org/a%2f.mp4","https://youtube.com/video.mp4","https://a.googlevideo.com/a.mp4",
            "https://media.example.org/a.mp4#x").forEach{assertNull(it,UrlVideoPolicy.url(it))}
        assertEquals("video/mp4",UrlVideoPolicy.mime(requireNotNull(page.resolve("/a.mp4"))))
        assertNull(UrlVideoPolicy.mime(requireNotNull(page.resolve("/a.m3u8"))))
    }
    @Test fun staticVideoDiscoveryOnly(){
        val html="""<html><body><video controls src="/a.mp4"></video><video><source src='/b.webm' type='video/webm'><source src="https://other.example.org/x.mp4"></video><a href="/c.mp4">Link</a></body></html>"""
        assertEquals(listOf("https://media.example.org/a.mp4","https://media.example.org/b.webm"),UrlVideoPolicy.discover(page,html).map{it.toString()})
        assertTrue(UrlVideoPolicy.discover(page,"<script><video src='/a.mp4'></video></script>").isEmpty())
        assertTrue(UrlVideoPolicy.discover(page,"<!-- <video src='/a.mp4'></video> -->").isEmpty())
        assertTrue(UrlVideoPolicy.discover(page,"<iframe src='/player'></iframe><video src='/a.mp4'></video>").isEmpty())
        assertTrue(UrlVideoPolicy.discover(page,"<video src='/a.mp4?token=x'></video>").isEmpty())
        assertTrue(UrlVideoPolicy.discover(page,"<source src='/a.mp4'>").isEmpty())
    }
    @Test fun inertHeadTextAndSpecificDiagnostics(){
        val normal="""<!DOCTYPE html><html><head><title>My video</title><style>.v{color:red} /* <video src='/fake.mp4'></video> */</style></head><body><video controls src="/owned.mp4"></video></body></html>"""
        val good=UrlVideoPolicy.inspect(page,normal)
        assertEquals(listOf("https://media.example.org/owned.mp4"),good.candidates.map{it.toString()})
        assertNull(good.issue)
        assertEquals(UrlIssue.MARKUP,UrlVideoPolicy.inspect(page,"<style>unfinished").issue)
        assertEquals(UrlIssue.PLAYER,UrlVideoPolicy.inspect(page,"<style>.v{color:red}</style><video src='/a.mp4'></video><iframe src='/player'></iframe>").issue)
        assertEquals(UrlIssue.MEDIA_ROUTE,UrlVideoPolicy.inspect(page,"<video src='https://other.example.org/a.mp4'></video>").issue)
        assertEquals(UrlIssue.NO_VIDEO,UrlVideoPolicy.inspect(page,"<title>Only title</title>").issue)
        assertEquals(UrlIssue.HTTP_DENIED,UrlSearchDiagnostics.http(403))
        assertEquals(UrlIssue.REDIRECT,UrlSearchDiagnostics.http(302))
        assertEquals(UrlIssue.HTTP,UrlSearchDiagnostics.http(404))
        assertNull(UrlSearchDiagnostics.http(206))
    }
    @Test fun boundedProbe(){
        assertEquals(100L,UrlVideoPolicy.totalFromProbe(206,1,"bytes 0-0/100"))
        assertEquals(100L,UrlVideoPolicy.totalFromProbe(200,100,null))
        assertNull(UrlVideoPolicy.totalFromProbe(206,2,"bytes 0-0/100"))
        assertNull(UrlVideoPolicy.totalFromProbe(302,100,null))
        assertNull(UrlVideoPolicy.totalFromProbe(200,UrlVideoPolicy.MAX_VIDEO+1,null))
    }
    @Test fun dnsDenyPrivateAndWrongHost(){
        fun ip(v:String)=InetAddress.getByName(v)
        val public=ip("185.15.58.240")
        val blocked=listOf(ip("127.0.0.1"),ip("10.0.0.1"),ip("169.254.1.2"),ip("100.64.0.1"),ip("::1"))
        val dns=UrlPublicDns("media.example.org",object:okhttp3.Dns{
            override fun lookup(hostname:String)=blocked+public
        })
        assertEquals(listOf(public),dns.lookup("media.example.org"))
        try{dns.lookup("other.example.org");fail("Wrong host allowed")}catch(_:UnknownHostException){}
        val none=UrlPublicDns("media.example.org",object:okhttp3.Dns{
            override fun lookup(hostname:String)=blocked
        })
        try{none.lookup("media.example.org");fail("Private IP allowed")}catch(_:UnknownHostException){}
    }
}
