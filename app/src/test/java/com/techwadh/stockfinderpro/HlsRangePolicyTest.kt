package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.HlsRangePolicy
import org.junit.Assert.*
import org.junit.Test

class HlsRangePolicyTest{
    @Test fun properContiguousSubrangeOnly(){
        val p=HlsRangePolicy
        assertTrue(p.valid(1000,5000,10000,3))
        assertTrue(p.valid(0,300000,400000,100))
        assertFalse(p.valid(null,5000,10000,3))
        assertFalse(p.valid(0,10000,10000,3))
        assertFalse(p.valid(0,999,10000,3))
        assertFalse(p.valid(5000,1000,10000,3))
        assertFalse(p.valid(0,300001,400000,100))
        assertFalse(p.valid(0,1000,10000,1))
        assertFalse(p.valid(0,10001,10000,3))
    }
    @Test fun verifiedTimelineAndPartialCoverage(){
        val p=HlsRangePolicy
        assertTrue(p.timelineMatches(10000,10750))
        assertFalse(p.timelineMatches(10000,10751))
        assertFalse(p.timelineMatches(10000,-1))
        assertTrue(p.partialRouteCoverage(3,2))
        assertFalse(p.partialRouteCoverage(3,3))
        assertFalse(p.partialRouteCoverage(3,0))
        assertFalse(p.partialRouteCoverage(1,1))
        assertEquals(128L*1024*1024,p.MAX_READ_BYTES)
    }
}
