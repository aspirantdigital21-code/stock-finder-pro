package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StudioTimelineTest {
    private val clip=StudioClip("PIXABAY:1","Clip","Pixabay","Creator","https://pixabay.com/videos/","License","Credit","",durationMs=9000)
    @Test fun rangesAndMove(){
        val p=StudioProject(scenes=listOf(StudioScene("First","one",4,clip,2000),StudioScene("Second","two",5)))
        assertEquals(StudioTimeline.Status.READY,StudioTimeline.status(p.scenes[0]))
        assertEquals(StudioTimeline.Status.SHORT,StudioTimeline.status(p.scenes[0].copy(sourceStartMs=6000)))
        assertEquals(4000L,StudioTimeline.entries(p)[1].startMs)
        assertEquals("Second",StudioTimeline.move(p,0,1).scenes.first().text)
        assertEquals(p,StudioTimeline.move(p,0,-1))
        assertTrue(StudioTimeline.srt(p).contains("00:00:04,000 --> 00:00:09,000"))
        assertEquals(9000L,JSONObject(StudioTimeline.json(p)).getLong("totalMs"))
    }
    @Test fun compatiblePersistence(){
        val p=StudioProject(scenes=listOf(StudioScene("Scene","keyword",4,clip,1250)))
        assertEquals(p,StudioCodec.decode(StudioCodec.encode(p)))
        val old=JSONObject(StudioCodec.encode(p))
        val scene=old.getJSONArray("scenes").getJSONObject(0)
        scene.remove("sourceStartMs");scene.getJSONObject("clip").remove("durationMs")
        val restored=StudioCodec.decode(old.toString()).scenes.first()
        assertEquals(0L,restored.sourceStartMs)
        assertEquals(StudioTimeline.Status.UNKNOWN,StudioTimeline.status(restored))
        assertNull(StudioTimeline.parseStart("NaN"))
        assertNull(StudioTimeline.parseStart("-1"))
        assertEquals(1250L,StudioTimeline.parseStart("1.25")!!)
    }
}
