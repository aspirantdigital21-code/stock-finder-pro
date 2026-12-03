package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import kotlinx.coroutines.*

internal data class CatalogLane(val name:String,val items:List<AssetReference>,val note:String)
internal object CombinedCatalogSearch{
    /** One explicit first-page request per eligible lane; no automatic continuation. */
    suspend fun search(kind:MediaKind,query:String,europeanaKey:String?,http:SecureHttp=SecureHttp()):List<CatalogLane> = supervisorScope{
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
        // Sequential lanes limit peak response memory and simultaneous provider requests.
        val results=mutableListOf<CatalogLane>()
        for((name,load) in lanes){
            ensureActive()
            val lane=try{
                val items=withTimeout(75_000L){load()}
                CatalogLane(name,items,items.size.toString()+" reviewable records")
            }catch(e:TimeoutCancellationException){CatalogLane(name,emptyList(),"Request timed out")}
            catch(e:CancellationException){throw e}
            catch(e:ProviderFailure){CatalogLane(name,emptyList(),e.safeMessage)}
            catch(_:Exception){CatalogLane(name,emptyList(),"Catalog unavailable or invalid response")}
            results+=lane
        }
        if(europeanaKey.isNullOrBlank())results+=CatalogLane("Europeana",emptyList(),"Skipped · API key required")
        results
    }
}
