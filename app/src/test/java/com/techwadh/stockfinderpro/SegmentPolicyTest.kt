package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.SegmentPolicy
import org.junit.Assert.*
import org.junit.Test

class SegmentPolicyTest {
    @Test fun prefixRecoveryIsBoundedAndPreservesRange(){
        assertTrue(SegmentPolicy.recoverPrefix(3000,9000,"Remote / IllegalClippingException"))
        assertFalse(SegmentPolicy.recoverPrefix(0,4000,"IllegalClippingException"))
        assertFalse(SegmentPolicy.recoverPrefix(3000,61000,"IllegalClippingException"))
        assertFalse(SegmentPolicy.recoverPrefix(3000,9000,"IOException"))
    }
    @Test fun trimUsesExistingWholeSecondSceneModel(){
        val policy=com.techwadh.stockfinderpro.feature.player.TrimPolicy
        assertEquals(4,policy.endSeconds(3729,7729,10000))
        assertNull(policy.endSeconds(4000,3000,10000))
        assertTrue(policy.valid(3729,4,10000))
        assertFalse(policy.valid(8000,4,10000))
    }
    @Test fun durationMustMatchSelectedRange(){
        assertTrue(SegmentPolicy.validDuration(4000,4000))
        assertTrue(SegmentPolicy.validDuration(3920,4000))
        assertFalse(SegmentPolicy.validDuration(4250,4000))
        assertFalse(SegmentPolicy.validDuration(25000,4000))
        assertFalse(SegmentPolicy.validDuration(0,4000))
    }
    @Test fun smallEncoderTimingDifferenceDoesNotRejectValidThreeSecondTrim(){
        assertTrue(SegmentPolicy.validDuration(2834,3000))
        assertTrue(SegmentPolicy.validDuration(2800,3000))
        assertTrue(SegmentPolicy.validDuration(3200,3000))
        assertFalse(SegmentPolicy.validDuration(2799,3000))
        assertFalse(SegmentPolicy.validDuration(3201,3000))
        assertFalse(SegmentPolicy.validDuration(834,1000))
        assertFalse(SegmentPolicy.validDuration(0,3000))
        assertFalse(SegmentPolicy.validDuration(2000,3000))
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
