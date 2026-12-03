package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.core.designsystem.PremiumLayoutPolicy
import org.junit.Assert.*
import org.junit.Test

class PremiumLayoutPolicyTest {
    @Test fun adaptiveBreakpoints(){
        assertFalse(PremiumLayoutPolicy.useRail(719,800))
        assertFalse(PremiumLayoutPolicy.useRail(800,399))
        assertTrue(PremiumLayoutPolicy.useRail(720,400))
        assertTrue(PremiumLayoutPolicy.compactHeight(519))
        assertFalse(PremiumLayoutPolicy.compactHeight(520))
    }
    @Test fun boundedReadiness(){
        assertEquals(0f,PremiumLayoutPolicy.fraction(0,0),.001f)
        assertEquals(.5f,PremiumLayoutPolicy.fraction(4,8),.001f)
        assertEquals(1f,PremiumLayoutPolicy.fraction(9,8),.001f)
    }
    @Test fun selectedTabsScrollIntoViewport(){
        assertEquals(0,PremiumLayoutPolicy.selectedScroll(100,200,0,84,320))
        assertEquals(64,PremiumLayoutPolicy.selectedScroll(0,200,180,264,320))
        assertEquals(40,PremiumLayoutPolicy.selectedScroll(40,200,80,164,320))
        assertEquals(320,PremiumLayoutPolicy.selectedScroll(0,200,480,564,320))
    }
}
