package com.techwadh.stockfinderpro.feature.studio

import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class SceneLane(val provider:Provider,val query:String,val cursor:Map<String,String> = emptyMap(),val done:Boolean=false)
data class SceneSearch(val query:String,val queries:List<String>,val lanes:List<SceneLane>,val items:List<Footage> = emptyList(),val notices:List<String> = emptyList()) {
    val canLoad get()=lanes.any{!it.done} && items.size<MAX_ITEMS
    companion object {
        const val MAX_ITEMS=160
        fun start(query:String,queries:List<String>,source:Source,hasPixabay:Boolean,hasPexels:Boolean=false):SceneSearch {
            val sources=buildList {
                if(source in listOf(Source.ALL,Source.WIKIMEDIA))add(Provider.WIKIMEDIA)
                if(source in listOf(Source.ALL,Source.PIXABAY)&&hasPixabay)add(Provider.PIXABAY)
                if(source in listOf(Source.ALL,Source.PEXELS)&&hasPexels)add(Provider.PEXELS)
            }
            return SceneSearch(query,queries,queries.flatMap{q->sources.map{SceneLane(it,q)}},
                notices=buildList{if(source in listOf(Source.ALL,Source.PIXABAY)&&!hasPixabay)add("Pixabay key not configured");if(source==Source.PEXELS&&!hasPexels)add("Pexels key not configured")})
        }
    }
}

class StudioSearchEngine(private val providers:FootageProviders) {
    suspend fun next(state:SceneSearch,key:String?,filters:Filters,pexelsKey:String?=null,onProgress:(SceneSearch)->Unit):SceneSearch {
        var current=state.copy(notices=emptyList())
        val notes=mutableListOf<String>()
        if(filters.source in listOf(Source.ALL,Source.PIXABAY)&&key==null)notes.add("Pixabay key not configured")
        if(filters.source==Source.PEXELS&&pexelsKey==null)notes.add("Pexels key not configured")
        for(index in state.lanes.indices) {
            coroutineContext.ensureActive()
            val lane=current.lanes[index]
            if(lane.done||current.items.size>=SceneSearch.MAX_ITEMS)continue
            try {
                val page=withContext(Dispatchers.IO) { when(lane.provider) {
                    Provider.WIKIMEDIA->providers.wikimedia(lane.query,lane.cursor)
                    Provider.PIXABAY->providers.pixabay(lane.query,key ?: error("Missing key"),lane.cursor["page"]?.toIntOrNull()?:1,filters)
                    Provider.PEXELS->providers.pexels(lane.query,pexelsKey?:throw ProviderFailure("Missing Pexels key"),lane.cursor["page"]?.toIntOrNull()?:1,filters)
                }
                }
                val next=page.next
                val updated=if(next==null||next==lane.cursor)lane.copy(done=true) else lane.copy(cursor=next)
                if(next!=null&&next==lane.cursor)notes.add(lane.provider.label+": repeated cursor")
                val previous=current.items
                val items=withContext(Dispatchers.Default){SearchPolicy.appendUnique(previous,page.items,filters).take(SceneSearch.MAX_ITEMS)}
                current=current.copy(items=items,lanes=current.lanes.mapIndexed{i,l->if(i==index)updated else l},notices=notes.toList())
                onProgress(current)
            } catch(e:CancellationException){throw e}
            catch(e:Exception){
                notes.add(lane.provider.label+": "+(if(e is ProviderFailure)e.safeMessage else "request failed")+". Retry with Load more.")
                current=current.copy(notices=notes.toList());onProgress(current)
            }
        }
        return current.copy(notices=notes.distinct())
    }
}
