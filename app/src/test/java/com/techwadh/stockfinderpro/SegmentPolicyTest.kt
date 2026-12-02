package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.SegmentPolicy
import org.junit.Assert.*
import org.junit.Test

class SegmentPolicyTest {
    @Test fun durationMustMatchSelectedRange(){
        assertTrue(SegmentPolicy.validDuration(4000,4000))
        assertTrue(SegmentPolicy.validDuration(3920,4000))
        assertFalse(SegmentPolicy.validDuration(4250,4000))
        assertFalse(SegmentPolicy.validDuration(25000,4000))
        assertFalse(SegmentPolicy.validDuration(0,4000))
    }
    @Test fun nullMessageStillHasDiagnostic(){
        assertEquals("IllegalStateException / IOException",SegmentPolicy.failureType(IllegalStateException(java.io.IOException())))
        assertEquals("NullPointerException",SegmentPolicy.failureType(NullPointerException()))
    }
    @Test fun nonzeroSeekRequiresRangeResponse(){
        assertTrue(SegmentPolicy.acceptsRange(null,200))
        assertTrue(SegmentPolicy.acceptsRange("bytes=0-",200))
        assertTrue(SegmentPolicy.acceptsRange("bytes=1024-",206))
        assertFalse(SegmentPolicy.acceptsRange("bytes=1024-",200))
    }
}
