package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.RenderGeometry
import org.junit.Assert.*
import org.junit.Test

class RenderGeometryTest {
    @Test fun dimensions(){
        assertEquals(1920 to 1080,RenderGeometry.size(1080,"16:9"))
        assertEquals(720 to 1280,RenderGeometry.size(720,"9:16"))
        assertEquals(480 to 480,RenderGeometry.size(480,"1:1"))
        assertEquals(854 to 480,RenderGeometry.size(480,"16:9"))
    }
    @Test fun outputDuration(){
        assertTrue(RenderGeometry.durationValid(34050,34000,8))
        assertFalse(RenderGeometry.durationValid(28000,34000,8))
        assertFalse(RenderGeometry.durationValid(0,34000,8))
    }
}
