package com.techwadh.stockfinderpro.feature.explore

import android.content.Context
import androidx.compose.runtime.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*

private data class Lane(val provider:Provider,val query:String,var cursor:Map<String,String> = emptyMap(),var finished:Boolean=false)

class SearchSession(context:Context,private val scope:CoroutineScope) {
    private val credentials=CredentialStore(context)
    private val providers=FootageProviders(SecureHttp(),PixabayCache(context))
    private var lanes=emptyList<Lane>()
    private var task:Job?=null
    private var rounds=0
    private var activeFilters=Filters()
    var query by mutableStateOf(""); private set
    var filters by mutableStateOf(Filters()); private set
    var results by mutableStateOf(emptyList<Footage>()); private set
    var busy by mutableStateOf(false); private set
    var started by mutableStateOf(false); private set
    var status by mutableStateOf("Search footage from Wikimedia and Pixabay."); private set
    var notices by mutableStateOf(emptyList<String>()); private set
    var canLoad by mutableStateOf(false); private set

    fun changeQuery(value:String) { if(!busy) query=value.take(100) }
    fun changeFilters(value:Filters) { if(!busy) filters=value }
    fun cancel() { task?.cancel() }
    fun start() {
        if(busy) return
        val q=SearchPolicy.clean(query)
        if(q.isBlank()) { status="Enter a search keyword."; return }
        query=q; activeFilters=filters; results=emptyList(); notices=emptyList(); rounds=0; started=true
        lanes=buildList {
            if(filters.source!=Source.PIXABAY && filters.license!=LicenseFilter.PIXABAY)
                SearchPolicy.variations(q).forEach { add(Lane(Provider.WIKIMEDIA,it)) }
            if(filters.source!=Source.WIKIMEDIA && filters.license in listOf(LicenseFilter.ALL,LicenseFilter.PIXABAY))
                add(Lane(Provider.PIXABAY,q))
        }
        if(lanes.isEmpty()) { status="No provider matches these filters."; canLoad=false; return }
        load()
    }
    fun more() { if(canLoad && !busy) load() }
    private fun load() {
        if(busy) return
        busy=true;canLoad=false;notices=emptyList();rounds++
        task=scope.launch {
            try {
                val batch=mutableListOf<Footage>()
                for(lane in lanes.filter { !it.finished }) {
                    ensureActive()
                    status="Searching ${lane.provider.label}…"
                    try {
                        val page=when(lane.provider) {
                            Provider.WIKIMEDIA -> providers.wikimedia(lane.query,lane.cursor)
                            Provider.PIXABAY -> {
                                val key=withContext(Dispatchers.IO) { credentials.read(Provider.PIXABAY.name) }
                                    ?: throw ProviderFailure("Add an API key in Settings")
                                providers.pixabay(lane.query,key,lane.cursor["page"]?.toIntOrNull() ?: 1,activeFilters)
                            }
                            Provider.PEXELS -> error("Not enabled for Explore")
                        }
                        batch.addAll(page.items)
                        // Commit each successful lane immediately so cancellation cannot discard completed pages.
                        results=SearchPolicy.appendUnique(results,page.items,activeFilters)
                        if(page.next==null || page.next==lane.cursor) lane.finished=true else lane.cursor=page.next
                        if(page.cached) notices=notices+"Pixabay · cached response (24-hour policy)"
                    } catch(e:CancellationException) { throw e }
                    catch(e:ProviderFailure) { notices=notices+"${lane.provider.label}: ${e.safeMessage}" }
                    catch(_:Exception) { notices=notices+"${lane.provider.label}: connection, cache or response error" }
                }
                status=if(results.isEmpty()) "No matching footage yet. Adjust filters or load more." else "${results.size} matching clips"
            } catch(e:CancellationException) {
                status="Cancelled · ${results.size} clips retained"
                throw e
            } finally {
                busy=false;task=null
                canLoad=rounds<SearchPolicy.MAX_PAGE_ROUNDS && results.size<SearchPolicy.MAX_RESULTS && lanes.any { !it.finished }
            }
        }
    }
}
