package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.library.*
import org.junit.Assert.*
import org.junit.Test

class LocalFilterPolicyTest{
    @Test fun neutralAndPresets(){
        val neutral=LocalFilterSettings()
        assertFalse(neutral.active)
        assertEquals(neutral,LocalFilterPreset.ORIGINAL.settings)
        assertEquals(-100,LocalFilterPreset.MONO.settings.saturation)
        assertTrue(LocalFilterPreset.entries.filter{it!=LocalFilterPreset.ORIGINAL}.all{it.settings.active})
        assertEquals(6,LocalFilterPreset.entries.map{it.settings}.toSet().size)
        assertEquals("brightness=0; contrast=0; saturation=0",neutral.report())
    }
    @Test fun adjustmentBounds(){
        assertTrue(LocalFilterSettings(-50,50,-100).active)
        assertTrue(LocalFilterSettings(50,-50,100).active)
        for(values in listOf(listOf(-51,0,0),listOf(51,0,0),listOf(0,-51,0),listOf(0,51,0),listOf(0,0,-101),listOf(0,0,101))){
            assertTrue(runCatching{LocalFilterSettings(values[0],values[1],values[2])}.isFailure)
        }
    }
}
