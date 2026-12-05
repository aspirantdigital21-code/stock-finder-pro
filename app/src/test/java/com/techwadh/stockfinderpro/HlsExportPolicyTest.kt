package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.HlsExportPolicy
import org.junit.Assert.*
import org.junit.Test

class HlsExportPolicyTest{
    @Test fun fullVodBoundaries(){
        val p=HlsExportPolicy
        assertFalse(p.eligible(999))
        assertTrue(p.eligible(1000))
        assertTrue(p.eligible(600000))
        assertFalse(p.eligible(600001))
        assertTrue(p.validOutput(10000,10750,1))
        assertFalse(p.validOutput(10000,10751,1))
        assertFalse(p.validOutput(10000,9249,1))
        assertFalse(p.validOutput(10000,10000,0))
        assertTrue(p.validOutput(10000,10000,p.MAX_OUTPUT_BYTES))
        assertFalse(p.validOutput(10000,10000,p.MAX_OUTPUT_BYTES+1))
        assertFalse(p.validOutput(600001,600001,1))
    }
}
