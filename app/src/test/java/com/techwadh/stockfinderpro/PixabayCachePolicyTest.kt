package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.search.PixabayCachePolicy as P
import org.junit.Assert.*
import org.junit.Test

class PixabayCachePolicyTest {
    @Test fun sufficientDiskAllowsSearchRegardlessOfEntryCount() {
        assertTrue(P.canStore(512L*1024*1024))
        assertTrue(P.canStore(P.FREE_RESERVE+P.RESPONSE_RESERVE))
    }
    @Test fun lowStorageIsDistinctFromCacheCapacity() {
        assertFalse(P.canStore(P.FREE_RESERVE))
        assertFalse(P.canStore(0))
    }
}
