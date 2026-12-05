package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.junit.Assert.*
import org.junit.Test

class DashVodPolicyTest{
    private val url=requireNotNull(UrlVideoPolicy.url("https://media.example.org/video/index.mpd"))
    private val video="""<AdaptationSet id="v" mimeType="video/mp4"><Representation id="v1" bandwidth="1000000" codecs="avc1.64001f" width="1280" height="720"><SegmentList timescale="1" duration="5"><Initialization sourceURL="init.mp4"/><SegmentURL media="one.m4s"/><SegmentURL media="two.m4s"/></SegmentList></Representation></AdaptationSet>"""
    private val audio="""<AdaptationSet id="a" mimeType="audio/mp4"><Representation id="a1" bandwidth="128000" codecs="mp4a.40.2"><SegmentList timescale="1" duration="5"><Initialization sourceURL="audio-init.mp4"/><SegmentURL media="audio-one.m4s"/><SegmentURL media="audio-two.m4s"/></SegmentList></Representation></AdaptationSet>"""
    private fun mpd(body:String=video)="""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" type="static" profiles="urn:mpeg:dash:profile:isoff-main:2011" mediaPresentationDuration="PT10S" minBufferTime="PT1S"><Period start="PT0S">$body</Period></MPD>"""
    @Test fun completeManifestSnapshot(){
        val text=mpd(video+audio)
        val plan=DashVodPolicy.parse(url,text)
        assertEquals(text,plan.manifest)
        assertEquals(10000L,plan.durationMs)
        assertEquals(6,plan.resources.size)
        assertTrue(plan.audio)
        assertEquals("video/mp4",plan.resources[url.resolve("init.mp4")])
        assertFalse(DashVodPolicy.parse(url,mpd()).audio)
    }
    @Test fun rejectsUnsafeAndUnsupportedMpd(){
        val good=mpd()
        val bad=listOf(good.replace("type=\"static\"","type=\"dynamic\""),
            good.replace("<Representation","<ContentProtection/><Representation"),
            good.replace("SegmentList","SegmentTemplate"),
            good.replace("one.m4s","https://other.example.org/one.m4s"),
            good.replace("one.m4s","one.m4s?token=x"),
            good.replace("two.m4s","one.m4s"),
            good.replace("PT10S","PT30S"),
            good.replace("<Period","<BaseURL>https://other.example.org/</BaseURL><Period"),
            "<!DOCTYPE MPD [<!ENTITY a SYSTEM \"file:///tmp/x\">]>"+good,
            good.replace("one.m4s","&amp;.m4s"),mpd(audio),mpd(video+video))
        bad.forEach{assertTrue(runCatching{DashVodPolicy.parse(url,it)}.isFailure)}
    }
}
