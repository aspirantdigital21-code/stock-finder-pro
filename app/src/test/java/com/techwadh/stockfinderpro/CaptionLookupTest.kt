package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.CaptionCue
import com.techwadh.stockfinderpro.feature.studio.CaptionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptionLookupTest {
    @Test fun lookupMatchesLinearReferenceAcrossGapsAndBoundaries(){
        val cues=(0 until 120).map{i->CaptionCue(i*1100L,i*1100L+900L,"Cue "+i)}
        val times=listOf(-1L,0L,899999L,900000L,1100000L,Long.MAX_VALUE)+
            cues.flatMap{listOf(it.startMs*1000-1,it.startMs*1000,it.endMs*1000-1,it.endMs*1000)}
        times.forEach{t->
            val expected=cues.firstOrNull{t>=it.startMs*1000&&t<it.endMs*1000}?.text.orEmpty()
            assertEquals("time "+t,expected,CaptionPolicy.textAt(cues,t))
        }
        assertEquals("",CaptionPolicy.textAt(emptyList(),0))
    }
}
