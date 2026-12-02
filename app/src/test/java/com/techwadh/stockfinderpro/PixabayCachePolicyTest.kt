package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.search.PixabayCachePolicy as P
import org.junit.Assert.*
import org.junit.Test

class PixabayCachePolicyTest {
    @Test fun oldCapacityNoLongerBlocksSearch() {
        assertTrue(P.canStore(128, 4L*1024*1024, 512L*1024*1024))
        assertTrue(P.canStore(2047, 100L*1024*1024, 512L*1024*1024))
    }
    @Test fun boundedStorageAndEntryLimits() {
        assertFalse(P.canStore(2048, 0, Long.MAX_VALUE))
        assertFalse(P.canStore(1, P.MAX_TOTAL_BYTES, Long.MAX_VALUE))
        assertFalse(P.canStore(1, 0, P.FREE_RESERVE))
        assertTrue(P.canStore(1, P.MAX_TOTAL_BYTES-P.RESPONSE_RESERVE, P.FREE_RESERVE+P.RESPONSE_RESERVE))
    }
}
