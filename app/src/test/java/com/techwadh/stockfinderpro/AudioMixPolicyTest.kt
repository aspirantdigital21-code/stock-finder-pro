package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test
class AudioMixPolicyTest {
    @Test fun combinedPeakHeadroom(){
        assertEquals(1f,AudioMixPolicy.headroom(0,100,0),0.0001f)
        assertEquals(0.5f,AudioMixPolicy.headroom(100,75,25),0.0001f)
        assertEquals(1f/3,AudioMixPolicy.headroom(100,100,100),0.0001f)
    }
    @Test fun fadesPreserveBoundedLinearGain(){
        assertEquals(0f,AudioMixPolicy.envelope(0.0,3000,500,500),0.001f)
        assertEquals(0.5f,AudioMixPolicy.envelope(250.0,3000,500,500),0.001f)
        assertEquals(1f,AudioMixPolicy.envelope(1500.0,3000,500,500),0.001f)
        assertEquals(0.5f,AudioMixPolicy.envelope(2750.0,3000,500,500),0.001f)
        assertEquals(0f,AudioMixPolicy.envelope(3000.0,3000,500,500),0.001f)
        assertEquals(0.25f,AudioMixPolicy.envelope(250.0,500,1000,1000),0.001f)
    }
    @Test fun sampleBounds(){
        assertEquals(16383.toShort(),AudioMixPolicy.sample(32767.toShort(),0.5f))
        assertEquals((-16384).toShort(),AudioMixPolicy.sample((-32768).toShort(),0.5f))
        assertEquals(0.toShort(),AudioMixPolicy.sample(123.toShort(),0f))
    }
}
