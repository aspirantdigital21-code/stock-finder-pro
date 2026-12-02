package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.library.CompressionPolicy
import com.techwadh.stockfinderpro.feature.library.CompressionPolicy.Mode
import org.junit.Assert.*
import org.junit.Test

class CompressionPolicyTest {
    @Test fun presetsScaleAndAutoPreservesDefault() {
        assertNull(CompressionPolicy.bitrate(Mode.AUTO,720,""))
        for(edge in listOf(480,720,1080)){
            val small=CompressionPolicy.bitrate(Mode.SMALL,edge,"")!!
            val balanced=CompressionPolicy.bitrate(Mode.BALANCED,edge,"")!!
            val high=CompressionPolicy.bitrate(Mode.HIGH,edge,"")!!
            assertTrue(small<balanced && balanced<high)
        }
        assertEquals(1500000,CompressionPolicy.bitrate(Mode.SMALL,720,"")!!)
        assertEquals(9000000,CompressionPolicy.bitrate(Mode.HIGH,1080,"")!!)
        assertNull(CompressionPolicy.bitrate(Mode.SMALL,2160,""))
    }
    @Test fun customBoundsAndInvalidInputs() {
        assertEquals(250000,CompressionPolicy.bitrate(Mode.CUSTOM,720,"250")!!)
        assertEquals(20000000,CompressionPolicy.bitrate(Mode.CUSTOM,720,"20000")!!)
        listOf("","249","20001","-300","1e3","2.5","9999999999").forEach {
            assertNull(CompressionPolicy.bitrate(Mode.CUSTOM,720,it))
        }
    }
    @Test fun estimatesAndStorage() {
        val silent=CompressionPolicy.estimateBytes(2000000,10000,false)
        assertEquals(2615536L,silent)
        assertTrue(CompressionPolicy.estimateBytes(2000000,10000,true)>silent)
        assertEquals(0L,CompressionPolicy.estimateBytes(2000000,0,false))
        assertEquals(64L*1024*1024,CompressionPolicy.requiredFreeBytes(null))
        assertTrue(CompressionPolicy.requiredFreeBytes(200000000L)>400000000L)
        assertEquals(2000000L,CompressionPolicy.averageBitrate(2500000,10000))
        assertEquals(0L,CompressionPolicy.averageBitrate(0,0))
    }
}
