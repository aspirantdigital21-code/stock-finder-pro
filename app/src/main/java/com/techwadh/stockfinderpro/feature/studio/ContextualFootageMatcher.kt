package com.techwadh.stockfinderpro.feature.studio

import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.Provider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Metadata evidence only. Never infer missing subjects from provider search terms. */
internal object ContextualFootageMatcher {
    private val opposites=listOf(
        setOf("sunrise","dawn") to setOf("sunset","dusk"),
        setOf("daytime","daylight") to setOf("night","nighttime"),
        setOf("indoors","indoor") to setOf("outdoors","outdoor"),
        setOf("summer") to setOf("winter")
    )
    fun rank(items:List<Footage>,scene:StudioScene):List<MatchCandidate>{
        val q=SearchPolicy.clean(scene.keyword)
        val intent=VisualMatcher.intent(scene.text)
        val derived=q.equals(intent.primary,true)
        val queryGroups=VisualMatcher.conceptsFor(q)
        val extra=if(derived)intent.concepts.filter{g->queryGroups.none{it.intersect(g).isNotEmpty()}} else emptyList()
        val query=VisualMatcher.normalize(q)
        return VisualMatcher.rank(items,q,scene.seconds).map{candidate->
            val title=VisualMatcher.normalize(candidate.footage.title)
            fun has(text:String,terms:Set<String>)=terms.any{VisualMatcher.contains(text,it)}
            val incompatible=opposites.any{(a,b)->
                (has(query,a)&&!has(query,b)&&has(title,b)&&!has(title,a))||
                    (has(query,b)&&!has(query,a)&&has(title,a)&&!has(title,b))
            }
            val evidence=extra.filter{has(title,it)}.map{it.first()}
            candidate.copy(score=candidate.score+evidence.size*5-(if(incompatible)40 else 0),
                conflicting=candidate.conflicting||incompatible,contextEvidence=evidence)
        }.sortedWith(compareByDescending<MatchCandidate>{it.eligible}.thenByDescending{it.score}.thenBy{it.footage.key})
    }

    /** Exact provider identity or canonical trusted source URL; no speculative visual duplicates. */
    fun sourceIdentity(provider:Provider,url:String):String? {
        val trusted=SearchPolicy.sourceUrl(url,provider)?.toHttpUrlOrNull()?:return null
        return trusted.newBuilder().query(null).fragment(null).build().toString().trimEnd('/')
    }
    fun reusedIn(project:StudioProject,sceneIndex:Int,footage:Footage):List<Int>{
        val source=sourceIdentity(footage.provider,footage.sourceUrl)
        return project.scenes.mapIndexedNotNull{i,s->
            val clip=s.clip
            if(i==sceneIndex||clip==null)null
            else if(clip.key==footage.key||(source!=null&&sourceIdentity(footage.provider,clip.source)==source))i+1 else null
        }
    }
    fun reviewOrder(candidates:List<MatchCandidate>,project:StudioProject,sceneIndex:Int):List<MatchCandidate> =
        candidates.map{it to reusedIn(project,sceneIndex,it.footage).isNotEmpty()}
            .sortedWith(compareByDescending<Pair<MatchCandidate,Boolean>>{it.first.eligible}
                .thenBy{it.second}.thenByDescending{it.first.score}.thenBy{it.first.footage.key})
            .map{it.first}
}
