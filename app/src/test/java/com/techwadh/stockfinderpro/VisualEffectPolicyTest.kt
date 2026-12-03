package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class VisualEffectPolicyTest {
    @Test fun defaultIsNeutral(){
        val options=VisualEffectSettings()
        assertFalse(options.active)
        val s=VisualEffectPolicy.Schedule(listOf(3000L,4000L),options)
        assertEquals(1f,s.frame(3000000).gain,0.001f)
        assertEquals(1f,s.frame(5000000).zoom,0.001f)
        assertEquals(7000000L,s.totalUs)
    }
    @Test fun dipPreservesDurationAndBothSides(){
        val s=VisualEffectPolicy.Schedule(listOf(3000L,4000L),VisualEffectSettings(transition=SceneTransition.DIP_BLACK))
        assertEquals(1f,s.frame(0).gain,0.001f)
        assertEquals(0.5f,s.frame(2750000).gain,0.001f)
        assertEquals(0f,s.frame(3000000).gain,0.001f)
        assertEquals(0.5f,s.frame(3250000).gain,0.001f)
        assertEquals(1f,s.frame(3500000).gain,0.001f)
        assertEquals(1f,s.frame(7000000).gain,0.001f)
    }
    @Test fun shortSceneFadeAndZoomStayBounded(){
        val s=VisualEffectPolicy.Schedule(listOf(1000L),VisualEffectSettings(fadeMs=2000,intro=true,outro=true,zoom=ZoomMotion.IN,zoomPercent=20))
        assertEquals(0f,s.frame(0).gain,0.001f)
        assertEquals(1f,s.frame(500000).gain,0.001f)
        assertEquals(0f,s.frame(1000000).gain,0.001f)
        assertEquals(1.1f,s.frame(500000).zoom,0.001f)
        assertEquals(1.2f,s.frame(2000000).zoom,0.001f)
        assertEquals(1f,s.frame(-1).zoom,0.001f)
    }
    @Test fun zoomOutResetsAtSceneBoundary(){
        val s=VisualEffectPolicy.Schedule(listOf(2000L,3000L),VisualEffectSettings(zoom=ZoomMotion.OUT,zoomPercent=30))
        assertEquals(1.15f,s.frame(1000000).zoom,0.001f)
        assertEquals(1.3f,s.frame(2000000).zoom,0.001f)
        assertEquals(1f,s.frame(5000000).zoom,0.001f)
    }
}
