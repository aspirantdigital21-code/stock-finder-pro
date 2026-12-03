package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class StudioProxyPolicyTest{
    @Test fun fixedCompatibleProfileKeepsAspectRatio(){
        assertEquals(854 to 480,StudioProxyPolicy.size("16:9"))
        assertEquals(480 to 854,StudioProxyPolicy.size("9:16"))
        assertEquals(480 to 480,StudioProxyPolicy.size("1:1"))
        assertEquals(ExportCodec.AVC,StudioProxyPolicy.profile.codec)
        assertEquals(0,StudioProxyPolicy.profile.fps)
        assertEquals(2_000_000,StudioProxyPolicy.BITRATE)
        assertTrue(StudioProxyPolicy.minimumFree(60_000)>ExportPolicy.RESERVE)
        assertTrue(StudioProxyPolicy.minimumFree(60_000)<ExportPolicy.minimumFree(60_000,2160,ExportPreset.UHD.settings))
    }
    @Test fun refusesIncompleteOrUnapprovedPreview(){
        assertTrue(StudioProxyPolicy.canGenerate(8,8,true,false,false,true))
        assertFalse(StudioProxyPolicy.canGenerate(7,8,true,false,false,true))
        assertFalse(StudioProxyPolicy.canGenerate(8,8,false,false,false,true))
        assertFalse(StudioProxyPolicy.canGenerate(8,8,true,true,false,true))
        assertFalse(StudioProxyPolicy.canGenerate(8,8,true,false,true,true))
        assertFalse(StudioProxyPolicy.canGenerate(8,8,true,false,false,false))
        assertFalse(StudioProxyPolicy.canGenerate(0,0,true,false,false,true))
    }
}
