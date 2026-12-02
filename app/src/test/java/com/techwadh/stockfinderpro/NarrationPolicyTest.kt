package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.NarrationPolicy as P
import org.junit.Assert.*
import org.junit.Test
class NarrationPolicyTest {
    @Test fun timelineIsNeverExtendedOrLooped(){
        assertEquals(3000L,P.endMs(3000,5000))
        assertEquals(5000L,P.endMs(7000,5000))
        assertEquals(5000L,P.endMs(5000,5000))
        assertEquals(-2000L,P.difference(3000,5000))
        assertEquals(2000L,P.difference(7000,5000))
    }
    @Test fun validatesBoundaries(){
        assertFalse(P.validDuration(249))
        assertTrue(P.validDuration(250))
        assertTrue(P.validDuration(600000))
        assertFalse(P.validDuration(600001))
        assertFalse(P.validCopy(P.MAX_BYTES+1,P.FREE_RESERVE))
        assertFalse(P.validCopy(1,P.FREE_RESERVE-1))
        assertTrue(P.validCopy(P.MAX_BYTES,P.FREE_RESERVE))
    }
}
