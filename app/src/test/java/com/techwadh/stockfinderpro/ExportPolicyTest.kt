package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class ExportPolicyTest {
    @Test fun dimensionsAndDefaults(){
        assertEquals(3840 to 2160,RenderGeometry.size(2160,"16:9"))
        assertEquals(2160 to 3840,RenderGeometry.size(2160,"9:16"))
        assertEquals(2160 to 2160,RenderGeometry.size(2160,"1:1"))
        assertFalse(ExportPolicy.strict(720,ExportSettings()))
        assertTrue(ExportPolicy.strict(2160,ExportSettings()))
        assertTrue(ExportPolicy.strict(720,ExportSettings(codec=ExportCodec.HEVC)))
        assertTrue(ExportPolicy.strict(720,ExportSettings(fps=24)))
        assertEquals(8000000,ExportPreset.SOCIAL.settings.bitrate)
    }
    @Test fun estimatesUseLongArithmetic(){
        val p=ExportSettings(bitrateMbps=60)
        assertTrue(ExportPolicy.estimatedBytes(600000,2160,p)>Int.MAX_VALUE.toLong())
        assertEquals(ExportPolicy.RESERVE,ExportPolicy.minimumFree(0,720,ExportSettings()))
        assertTrue(ExportPolicy.estimatedBytes(10000,2160,p)>ExportPolicy.estimatedBytes(10000,720,ExportSettings()))
    }
    @Test fun actualAverageRate(){
        assertEquals(24.0,ExportPolicy.averageFps(240,10000)!!,0.001)
        assertNull(ExportPolicy.averageFps(0,1000))
        assertNull(ExportPolicy.averageFps(30,0))
    }
}
