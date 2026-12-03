package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import kotlinx.coroutines.*

internal data class CatalogLane(val name:String,val items:List<AssetReference>,val note:String,val elapsedMs:Long=0)
internal object CombinedCatalogSearch{
    /** One explicit first-page request per eligible lane; no automatic continuation. */
    suspend fun search(kind:MediaKind,query:String,europeanaKey:String?,http:SecureHttp=SecureHttp(),onLane:suspend (CatalogLane)->Unit={}):List<CatalogLane> = supervisorScope{
        val q=query.trim().take(100);require(q.isNotBlank())
        val lanes=mutableListOf<Pair<String,suspend ()->List<AssetReference>>>()
        fun add(name:String,block:suspend ()->List<AssetReference>){lanes.add(name to block)}
        when(kind){
            MediaKind.VIDEO->{
                ScienceSource.entries.forEach{s->add(s.label){ScienceCatalogAdapter(s,http).search(ProviderQuery(kind,q,emptyMap(),Unit),null).items.map{it.asReference()}}}
                add("Internet Archive"){ArchiveCatalogAdapter(http,ArchiveCollection.ALL).search(ProviderQuery(kind,q,emptyMap(),Unit),null).items.map{it.asReference()}}
            }
            MediaKind.IMAGE->add("Openverse images"){OpenverseImageAdapter(http).search(ProviderQuery(kind,q,emptyMap(),OpenverseImageFilter.OPEN),null).items.map{it.asReference()}}
            MediaKind.AUDIO->add("Openverse audio"){OpenverseAudioAdapter(http).search(ProviderQuery(kind,q,emptyMap(),AudioDiscoveryFilter()),null).items.map{it.asReference()}}
        }
        add("Library of Congress"){HeritageCatalogAdapter(HeritageSource.LOC,http).search(ProviderQuery(kind,q,emptyMap(),HeritageFilter(kind)),null).items.map{it.asReference()}}
        if(!europeanaKey.isNullOrBlank())add("Europeana"){HeritageCatalogAdapter(HeritageSource.EUROPEANA,http).search(ProviderQuery(kind,q,emptyMap(),HeritageFilter(kind)),europeanaKey).items.map{it.asReference()}}
        if(europeanaKey.isNullOrBlank())add("Europeana"){emptyList()}
        runLanes(lanes,onLane=onLane,skipped=if(europeanaKey.isNullOrBlank())setOf("Europeana")else emptySet())
    }

    /** Isolate provider failures, publish completed lanes immediately and propagate caller cancellation. */
    internal suspend fun runLanes(lanes:List<Pair<String,suspend ()->List<AssetReference>>>,
        timeoutMs:Long=75_000L,skipped:Set<String> = emptySet(),onLane:suspend (CatalogLane)->Unit={}):List<CatalogLane>{
        require(timeoutMs>0)
        val results=mutableListOf<CatalogLane>()
        for((name,load) in lanes){
            currentCoroutineContext().ensureActive()
            val start=System.nanoTime()
            val lane=if(name in skipped)CatalogLane(name,emptyList(),"Skipped · API key required")else try{
                val items=withTimeout(timeoutMs){load()}
                CatalogLane(name,items,items.size.toString()+" reviewable records")
            }catch(e:TimeoutCancellationException){
                // A timeout of this lane is recoverable; an enclosing timeout is not.
                currentCoroutineContext().ensureActive()
                CatalogLane(name,emptyList(),"Request timed out")
            }catch(e:CancellationException){throw e}
            catch(e:Exception){CatalogLane(name,emptyList(),CatalogCheckPolicy.failure(e).status.label)}
            val measured=lane.copy(elapsedMs=((System.nanoTime()-start)/1_000_000L).coerceAtLeast(0))
            results+=measured
            onLane(measured)
        }
        return results
    }
}
