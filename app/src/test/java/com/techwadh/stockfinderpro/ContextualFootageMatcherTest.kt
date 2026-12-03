package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.*
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.providers.Provider
import org.junit.Assert.*
import org.junit.Test

class ContextualFootageMatcherTest {
    private fun clip(id:String,title:String)=Footage(Provider.PEXELS,id,title,"Artist","https://www.pexels.com/video/test-"+id+"/",null,12.0,"Pexels License",null,"","",emptyList())
    private fun ref(f:Footage)=StudioClip(f.key,f.title,f.provider.label,f.creator,f.sourceUrl,f.license,f.credit,f.restrictions)
    @Test fun explicitKeywordsRemainAuthoritative(){
        val scene=StudioScene("घोड़े मैदान में दौड़ रहे हैं","woman reading book",4)
        val result=ContextualFootageMatcher.rank(listOf(clip("1","horses running meadow"),clip("2","woman reading book")),scene)
        assertEquals("2",result.first().footage.id)
        assertTrue(result.first().eligible)
        assertFalse(result.last().eligible)
        assertEquals(3,result.first().matchedEvidence.size)
        assertTrue(result.first().contextEvidence.isEmpty())
    }
    @Test fun knownReuseIsDeprioritizedButNotDiscarded(){
        val used=clip("1","horses running meadow")
        val fresh=clip("2","horse galloping grassland")
        val scene=StudioScene("horses running meadow","horses running meadow",4)
        val p=StudioProject(scenes=listOf(scene.copy(clip=ref(used)),scene))
        val ranked=ContextualFootageMatcher.reviewOrder(ContextualFootageMatcher.rank(listOf(used,fresh),scene),p,1)
        assertEquals(listOf("2","1"),ranked.map{it.footage.id})
        assertEquals(listOf(1),ContextualFootageMatcher.reusedIn(p,1,used))
        assertTrue(ContextualFootageMatcher.reusedIn(p,0,used).isEmpty())
        assertEquals(listOf(1),ContextualFootageMatcher.reusedIn(p,1,used.copy(id="99",sourceUrl=used.sourceUrl+"?test=1")))
    }
    @Test fun unmatchedFreshClipDoesNotDisplaceUsedEligible(){
        val used=clip("1","horses running meadow")
        val weak=clip("2","mountain landscape")
        val scene=StudioScene("horses running meadow","horses running meadow",4)
        val p=StudioProject(scenes=listOf(scene.copy(clip=ref(used)),scene))
        assertEquals("1",ContextualFootageMatcher.reviewOrder(ContextualFootageMatcher.rank(listOf(used,weak),scene),p,1).first().footage.id)
    }
    @Test fun conflictingMetadataAndDurationRemainGated(){
        val scene=StudioScene("sunrise mountain","sunrise mountain",4)
        val result=ContextualFootageMatcher.rank(listOf(clip("1","sunset mountain"),clip("2","sunrise mountain").copy(duration=2.0)),scene)
        assertTrue(result.first{it.footage.id=="1"}.conflicting)
        assertTrue(result.first{it.footage.id=="2"}.tooShort)
        assertTrue(result.none{it.eligible})
    }
}
