package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class CaptionPolicyTest{
    @Test fun cuesUsePreparedDurationsAndBlankGaps(){
        val cues=CaptionPolicy.cues(listOf("पहला दृश्य","","Third"),listOf(2834L,1000L,3000L))
        assertEquals(listOf(CaptionCue(0,2834,"पहला दृश्य"),CaptionCue(3834,6834,"Third")),cues)
        assertEquals("पहला दृश्य",CaptionPolicy.textAt(cues,2833999))
        assertEquals("",CaptionPolicy.textAt(cues,2834000))
        assertEquals("Third",CaptionPolicy.textAt(cues,3834000))
        assertEquals("",CaptionPolicy.textAt(cues,6834000))
        assertTrue(CaptionPolicy.srt(cues).contains("00:00:03,834 --> 00:00:06,834"))
    }
    @Test fun longTextChunksCoverFullScene(){
        val text=(1..35).joinToString(" "){"word"+it}
        val parts=CaptionPolicy.chunks(text)
        assertTrue(parts.size>1)
        assertEquals(text,parts.joinToString(" "))
        val cues=CaptionPolicy.cues(listOf(text),listOf(3000))
        assertEquals(0L,cues.first().startMs)
        assertEquals(3000L,cues.last().endMs)
        assertTrue(cues.zipWithNext().all{(a,b)->a.endMs==b.startMs})
    }
    @Test fun unicodeSurrogatePairsAreNotSplit(){
        val text="😀".repeat(80)
        val parts=CaptionPolicy.chunks(text)
        assertEquals(text,parts.joinToString(""))
        assertTrue(parts.all{it.length%2==0})
    }
    @Test fun defaultsPreserveExistingRender(){
        assertFalse(CaptionSettings().active)
        assertTrue(CaptionSettings(title="Opening").active)
        assertTrue(CaptionSettings(enabled=true).active)
    }
}
