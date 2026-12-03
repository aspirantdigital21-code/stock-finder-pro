package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class CrossDissolvePolicyTest {
    @Test fun overlapShortensTimelineAndPreservesPositiveBodies(){
        val p=CrossDissolvePolicy.plan(listOf(3000,4000,2000),1000)
        assertEquals(listOf(1000L,666L),p.overlaps)
        assertEquals(listOf(2000L,2334L,1334L),p.bodies)
        assertEquals(7334L,p.totalMs)
        assertEquals(listOf(2500L,3167L,1667L),p.cueLengths())
        assertEquals(p.totalMs,p.cueLengths().sum())
        assertEquals(7284L,p.cueLengths(listOf(950,666)).sum())
    }
    @Test fun alphaAndGates(){
        val v=VisualEffectSettings(transition=SceneTransition.DISSOLVE)
        assertEquals(1f,CrossDissolvePolicy.outgoingAlpha(0,500),.001f)
        assertEquals(.5f,CrossDissolvePolicy.outgoingAlpha(250000,500),.001f)
        assertEquals(0f,CrossDissolvePolicy.outgoingAlpha(500000,500),.001f)
        assertNotNull(CrossDissolvePolicy.blocker(v,2,false,720))
        assertNotNull(CrossDissolvePolicy.blocker(v,2,true,2160))
        assertNull(CrossDissolvePolicy.blocker(v,2,true,1080))
        assertNull(CrossDissolvePolicy.blocker(VisualEffectSettings(),2,false,2160))
        assertEquals(5500L,CrossDissolvePolicy.expected(listOf(3000,3000),v))
    }
}
