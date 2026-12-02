package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class VisualMatcherTest {
    @Test fun contextualHindi() {
        assertEquals("mountain sunrise",ScenePlanner.keyword("सुबह पहाड़ों के पीछे से सूरज निकलता है।"))
        assertEquals("horses running in meadow",ScenePlanner.keyword("हरे-भरे मैदान में घोड़े दौड़ रहे हैं।"))
        assertEquals("waves crashing on rocks",ScenePlanner.keyword("समुद्र की ऊँची लहरें चट्टानों से टकरा रही हैं।"))
        assertEquals("forest wildfire smoke",ScenePlanner.keyword("जंगल में आग लगने से चारों तरफ धुआँ फैल जाता है।"))
        assertEquals("starry night sky",ScenePlanner.keyword("रात में आसमान तारों से भर जाता है।"))
    }
    @Test fun respectsEditedQuery() {
        assertEquals(listOf("red horse"),VisualMatcher.queries("समुद्र की लहरें","red horse"))
        assertEquals(listOf("ocean waves","sea waves"),VisualMatcher.queries("समुद्र की लहरें","ocean waves"))
    }
    private fun clip(id:String,title:String,provider:Provider=Provider.WIKIMEDIA)=Footage(provider,id,title,"author","https://example.org",null,12.0,"CC0",null,"","",emptyList())
    @Test fun ranksContextAboveProviderOrder() {
        val items=listOf(clip("1","Lost in Compression.webm"),clip("2","Horse carriage"),clip("3","horses, running, meadow",Provider.PIXABAY))
        val ranked=VisualMatcher.rank(items,"horses running in meadow",4)
        assertEquals("3",ranked.first().footage.id)
        assertTrue(ranked.first().strong)
        assertEquals(0,ranked.last().matched)
    }
    @Test fun actionEvidenceOutranksGrazing() {
        val ranked=VisualMatcher.rank(listOf(clip("1","horse grazing in meadow"),clip("2","horses galloping grassland")),"horses running in meadow",4)
        assertEquals("2",ranked.first().footage.id)
        assertTrue(ranked.first().strong)
        assertFalse(ranked.last().strong)
    }
    @Test fun missingCoreSubjectIsNotEligible() {
        assertFalse(VisualMatcher.rank(listOf(clip("1","basketball hoop urban street")),"heavy rain on city streets",4).single().eligible)
        assertFalse(VisualMatcher.rank(listOf(clip("2","forest mountain drone flight")),"birds flying in forest",4).single().eligible)
        assertFalse(VisualMatcher.rank(listOf(clip("3","fireplace flames smoke woods")),"forest wildfire smoke",4).single().eligible)
        assertFalse(VisualMatcher.rank(listOf(clip("4","horse grazing meadow")),"horses running in meadow",4).single().eligible)
        assertTrue(VisualMatcher.rank(listOf(clip("5","heavy rain urban streets")),"heavy rain on city streets",4).single().eligible)
        assertTrue(VisualMatcher.rank(listOf(clip("6","birds flying forest")),"birds flying in forest",4).single().eligible)
    }
    @Test fun explicitSubjectActionContextAndDurationAreRequired() {
        assertFalse(VisualMatcher.rank(listOf(clip("1","woman walking city")),"woman walking beach",4).single().eligible)
        assertTrue(VisualMatcher.rank(listOf(clip("2","women strolling beach")),"woman walking beach",4).single().eligible)
        val short=VisualMatcher.rank(listOf(clip("3","woman walking beach")),"woman walking beach",20).single()
        assertFalse(short.eligible)
        assertTrue(short.tooShort)
        assertTrue(VisualMatcher.rank(listOf(clip("4","woman walking city")),"woman walking beach",4).single().missingEvidence.contains("beach"))
    }
    @Test fun boundedProviderLanes() {
        val s=SceneSearch.start("ocean waves",listOf("ocean waves","sea waves"),Source.ALL,true)
        assertEquals(4,s.lanes.size)
        assertTrue(s.canLoad)
        assertFalse(s.copy(lanes=s.lanes.map{it.copy(done=true)}).canLoad)
        assertTrue(SceneSearch.start("horse",listOf("horse"),Source.PIXABAY,false).lanes.isEmpty())
    }
}
