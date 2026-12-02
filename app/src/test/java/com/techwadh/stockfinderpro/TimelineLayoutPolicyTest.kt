package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class TimelineLayoutPolicyTest {
    @Test fun dragTargetsAreBounded(){
        assertEquals(2,TimelineLayoutPolicy.dropIndex(1,120f,120f,4))
        assertEquals(3,TimelineLayoutPolicy.dropIndex(0,900f,120f,4))
        assertEquals(0,TimelineLayoutPolicy.dropIndex(3,-900f,120f,4))
        assertEquals(1,TimelineLayoutPolicy.dropIndex(1,25f,120f,4))
        assertEquals(1,TimelineLayoutPolicy.dropIndex(1,Float.NaN,120f,4))
    }
    @Test fun scrubMapsAcrossExactBoundaries(){
        val lengths=listOf(3000L,4000L,2000L)
        assertEquals(TimelineLayoutPolicy.Position(0,0),TimelineLayoutPolicy.locate(lengths,-1))
        assertEquals(TimelineLayoutPolicy.Position(1,0),TimelineLayoutPolicy.locate(lengths,3000))
        assertEquals(TimelineLayoutPolicy.Position(2,1500),TimelineLayoutPolicy.locate(lengths,8500))
        assertEquals(TimelineLayoutPolicy.Position(2,1999),TimelineLayoutPolicy.locate(lengths,9000))
        assertEquals(8500L,TimelineLayoutPolicy.absolute(lengths,2,1500))
    }
    @Test fun reorderPreservesSceneRangesAndRecalculatesTimeline(){
        val a=StudioScene("A","a",3,sourceStartMs=1000)
        val b=StudioScene("B","b",5,sourceStartMs=2000)
        val c=StudioScene("C","c",2,sourceStartMs=3000)
        val p=StudioProject(scenes=listOf(a,b,c))
        val moved=StudioTimeline.reorder(p,0,2)
        assertEquals(listOf(b,c,a),moved.scenes)
        assertEquals(listOf(0L,5000L,7000L),StudioTimeline.entries(moved).map{it.startMs})
        assertEquals(10000L,StudioTimeline.entries(moved).last().endMs)
        assertEquals(p,StudioTimeline.reorder(p,0,5))
        assertEquals(p,StudioTimeline.reorder(p,1,1))
    }
}
