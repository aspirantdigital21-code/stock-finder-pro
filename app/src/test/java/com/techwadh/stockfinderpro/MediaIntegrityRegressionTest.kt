package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.core.transfer.TransferPolicy as P
import org.junit.Assert.*
import org.junit.Test

class MediaIntegrityRegressionTest {
    @Test fun rejectsEmptyTruncatedExpandedOrInvalidMarker(){
        val sha="a".repeat(40)
        assertTrue(P.verifiedSize(100,100,sha))
        assertFalse(P.verifiedSize(99,100,sha))
        assertFalse(P.verifiedSize(101,100,sha))
        assertFalse(P.verifiedSize(0,0,sha))
        assertFalse(P.verifiedSize(100,100,"invalid"))
        assertFalse(P.verifiedSize(P.MAX_BYTES+1,P.MAX_BYTES+1,sha))
        assertFalse(P.validHash("b".repeat(40),sha))
    }
}
