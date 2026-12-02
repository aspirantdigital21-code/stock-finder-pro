package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.core.transfer.TransferIoPolicy as P
import org.junit.Assert.*
import org.junit.Test
class TransferIoPolicyTest {
    @Test fun checksAtBoundedByteInterval(){
        assertFalse(P.shouldCheck(65536,0))
        assertTrue(P.shouldCheck(P.CHECK_INTERVAL,0))
        assertFalse(P.shouldCheck(10*P.CHECK_INTERVAL+1,10*P.CHECK_INTERVAL))
        assertTrue(P.shouldCheck(11*P.CHECK_INTERVAL,10*P.CHECK_INTERVAL))
    }
    @Test fun preservesExtraSpaceBetweenChecks(){
        assertEquals(17L*1024*1024,P.requiredSpace(16L*1024*1024))
    }
}
