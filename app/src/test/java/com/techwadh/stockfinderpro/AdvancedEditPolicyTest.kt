package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.library.AdvancedEditPolicy
import org.junit.Assert.*
import org.junit.Test
class AdvancedEditPolicyTest {
    @Test fun validatesEvenBoundedDimensions() {
        assertEquals(1080 to 1920,AdvancedEditPolicy.dimensions("1080","1920"))
        assertEquals(640 to 360,AdvancedEditPolicy.dimensions("640","360"))
        assertNull(AdvancedEditPolicy.dimensions("641","360"))
        assertNull(AdvancedEditPolicy.dimensions("1920","1920"))
        assertNull(AdvancedEditPolicy.dimensions("x","720"))
    }
}
