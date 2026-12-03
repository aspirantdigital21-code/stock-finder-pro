package com.techwadh.stockfinderpro.feature.library

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.feature.studio.VisualMatcher

internal data class ReferenceMatch(val reference:AssetReference,val matched:Int,val total:Int,val score:Int,val evidence:List<String>)
/** Local title and description evidence only; never used as a rights or Studio eligibility decision. */
internal object AssetReferenceMatcher{
    fun rank(items:List<AssetReference>,query:String,kind:MediaKind?,includeUnmatched:Boolean=false):List<ReferenceMatch>{
        val q=query.trim().take(300)
        val groups=if(q.isBlank())emptyList()else VisualMatcher.intent(q).concepts
        val clean=VisualMatcher.normalize(q)
        return items.asSequence().filter{kind==null||it.kind==kind}.distinctBy{it.key}.map{r->
            val title=VisualMatcher.normalize(r.title)
            val detail=VisualMatcher.normalize(r.description)
            val hit=groups.mapNotNull{g->
                val a=g.firstOrNull{VisualMatcher.contains(title,it)}
                val b=g.firstOrNull{VisualMatcher.contains(detail,it)}
                if(a!=null)a to 2 else if(b!=null)b to 1 else null
            }
            val literal=clean.isNotBlank()&&(VisualMatcher.contains(title,clean)||VisualMatcher.contains(detail,clean))
            val score=if(groups.isEmpty())0 else hit.sumOf{it.second}*100/(groups.size*2)
            ReferenceMatch(r,hit.size,groups.size,score,hit.map{it.first}.distinct()).let{
                if(literal&&it.matched==0)it.copy(score=1,evidence=listOf(q))else it
            }
        }.filter{includeUnmatched||q.isBlank()||it.score>0}.sortedWith(compareByDescending<ReferenceMatch>{it.score}
            .thenByDescending{it.matched}.thenByDescending{it.reference.savedAt}.thenBy{it.reference.key}).toList()
    }
}
