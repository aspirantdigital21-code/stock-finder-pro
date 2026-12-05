package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.library.SpeedExportPolicy
import org.junit.Assert.*
import org.junit.Test

class SpeedExportPolicyTest{
    @Test fun constantSpeedDuration(){
        val p=SpeedExportPolicy
        assertEquals(40000L,p.durationMs(10000,25))
        assertEquals(5000L,p.durationMs(10000,200))
        assertEquals(2500L,p.durationMs(10000,400))
        assertEquals(13333L,p.durationMs(10000,75))
        assertEquals(10000L,p.durationMs(10000,100))
        assertNull(p.durationMs(10000,0))
        assertNull(p.durationMs(10000,110))
        assertNull(p.durationMs(Long.MAX_VALUE,100))
        assertEquals("0.25×",p.label(25))
        assertEquals("1×",p.label(100))
    }
    @Test fun sourceAndOutputBounds(){
        val p=SpeedExportPolicy
        assertTrue(p.valid(150000,25))
        assertFalse(p.valid(150001,25))
        assertTrue(p.valid(600000,400))
        assertFalse(p.valid(600001,400))
        assertTrue(p.valid(4000,400))
        assertFalse(p.valid(3997,400))
        assertFalse(p.valid(999,25))
        assertFalse(p.valid(1000,400))
    }
}
