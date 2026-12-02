package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test
class StudioProjectTest {
    @Test fun hindiAndHinglishKeywords(){
        assertEquals("ocean waves",ScenePlanner.keyword("समुद्र की लहरें"))
        assertEquals("rain",ScenePlanner.keyword("baarish ho rahi hai"))
    }
    @Test fun sceneLimitKeepsTail(){
        val s=ScenePlanner.split((1..20).joinToString("\n"){"Scene $it."})
        assertEquals(12,s.size);assertTrue(s.last().text.contains("Scene 20."))
    }
    @Test fun savedProjectRoundTrip(){
        val c=StudioClip("WIKIMEDIA:42","Horse","Wikimedia Commons","Author","https://commons.wikimedia.org/wiki/File:Horse.webm","CC BY 4.0","credit","")
        val p=StudioProject("Test","A horse.",listOf(StudioScene("A horse.","horse",5,c)))
        assertEquals(p,StudioCodec.decode(StudioCodec.encode(p)))
        assertTrue(StudioCodec.report(p).contains("CC BY 4.0"))
    }
}
