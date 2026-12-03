package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.library.ImageVideoPolicy
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import org.junit.Assert.*
import org.junit.Test

class ImageVideoPolicyTest{
    @Test fun boundsAndSampling(){
        assertTrue(ImageVideoPolicy.validInput(6000,8000,"image/jpeg"))
        assertFalse(ImageVideoPolicy.validInput(8000,8000,"image/jpeg"))
        assertFalse(ImageVideoPolicy.validInput(200,200,"image/gif"))
        assertEquals(1,ImageVideoPolicy.sampleSize(1920,1080))
        assertEquals(4,ImageVideoPolicy.sampleSize(6000,8000))
    }
    @Test fun durationAndProfiles(){
        assertEquals(240000L,ImageVideoPolicy.durationMs(List(8){30}))
        assertThrows(IllegalArgumentException::class.java){ImageVideoPolicy.durationMs(emptyList())}
        assertThrows(IllegalArgumentException::class.java){ImageVideoPolicy.durationMs(listOf(31))}
        assertThrows(IllegalArgumentException::class.java){ImageVideoPolicy.profile(60,720)}
        assertEquals(8_000_000,ImageVideoPolicy.profile(30,1080).bitrate)
    }
    @Test fun validatesSilentOutput(){
        assertTrue(ImageVideoPolicy.outputValid(RenderInputs.Probe(4980,false,1280,720),1280,720,5000))
        assertFalse(ImageVideoPolicy.outputValid(RenderInputs.Probe(4980,true,1280,720),1280,720,5000))
        assertFalse(ImageVideoPolicy.outputValid(RenderInputs.Probe(4000,false,1280,720),1280,720,5000))
    }
}
