package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.library.LocalEditPolicy
import org.junit.Assert.*
import org.junit.Test

class LocalEditPolicyTest {
    @Test fun parsesMillisecondsWithoutFloatingPoint() {
        assertEquals(3729L, LocalEditPolicy.parseSeconds("3.729"))
        assertEquals(1000L, LocalEditPolicy.parseSeconds("1"))
        assertEquals(50L, LocalEditPolicy.parseSeconds("0.05"))
        assertEquals("3.729", LocalEditPolicy.seconds(3729))
        assertEquals("10", LocalEditPolicy.seconds(10000))
        listOf("", "-1", "1.0001", "NaN", "1e3", "999999999999", "1,5").forEach {
            assertNull(LocalEditPolicy.parseSeconds(it))
        }
    }
    @Test fun rejectsInvalidRangesAndLimits() {
        assertTrue(LocalEditPolicy.valid(3729L,9729L,10000L))
        assertTrue(LocalEditPolicy.valid(0L,600000L,700000L))
        assertFalse(LocalEditPolicy.valid(0L,600001L,700000L))
        assertFalse(LocalEditPolicy.valid(0L,999L,10000L))
        assertFalse(LocalEditPolicy.valid(3000L,2000L,10000L))
        assertFalse(LocalEditPolicy.valid(1000L,11000L,10000L))
        assertFalse(LocalEditPolicy.valid(null,1000L,10000L))
    }
}
