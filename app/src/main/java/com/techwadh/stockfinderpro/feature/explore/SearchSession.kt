package com.techwadh.stockfinderpro.feature.explore

import android.content.Context
import androidx.compose.runtime.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

class SearchSession(context:Context,private val scope:CoroutineScope) {
    private val credentials=CredentialStore(context)
    private val providers=FootageProviders(SecureHttp(),PixabayCache(context))
    private var lanes=emptyList<Lane>()
    private var task:Job?=null
    private var rounds=0
    private var activeFilters=Filters()
    private var timestamp=0L
    private val store=SnapshotStore(context)
    private val writes=Channel<SearchSnapshot>(Channel.CONFLATED)
    var ready by mutableStateOf(false); private set
    var persistenceWarning by mutableStateOf(false); private set
    var query by mutableStateOf(""); private set
    var filters by mutableStateOf(Filters()); private set
    var results by mutableStateOf(emptyList<Footage>()); private set
    var busy by mutableStateOf(false); private set
    var started by mutableStateOf(false); private set
    var status by mutableStateOf("Search footage from Wikimedia and Pixabay."); private set
    var notices by mutableStateOf(emptyList<String>()); private set
    var canLoad by mutableStateOf(false); private set

    init {
        scope.launch {
            val old=withContext(Dispatchers.IO){store.read()}
            if(old!=null) {
                query=old.query; filters=old.filters; activeFilters=old.active; results=old.results
                lanes=old.lanes; rounds=old.rounds; started=old.started; timestamp=old.timestamp
                status=if(started) "${results.size} restored clips"+if(old.interrupted) " · interrupted search" else ""
                    else "Search footage from Wikimedia and Pixabay."
                canLoad=started&&rounds<SearchPolicy.MAX_PAGE_ROUNDS&&results.size<SearchPolicy.MAX_RESULTS&&lanes.any{!it.finished}
            }
            ready=true
        }
        scope.launch(Dispatchers.IO) {
            for(snapshot in writes) {
                try { store.write(snapshot); withContext(Dispatchers.Main){persistenceWarning=false} }
                catch(e:CancellationException){throw e}
                catch(_:Exception){withContext(Dispatchers.Main){persistenceWarning=true}}
            }
        }
    }
    private fun persist() {
        if(!ready)return
        writes.trySend(SearchSnapshot(query,filters,activeFilters,results,lanes.map{it.copy(cursor=it.cursor.toMap())},
            rounds,started,timestamp,busy))
    }
    fun changeQuery(value:String) { if(ready&&!busy) {query=value.take(100);persist()} }
    fun changeFilters(value:Filters) { if(ready&&!busy) {filters=value;persist()} }
    fun cancel() { task?.cancel() }
    fun start() {
        if(!ready||busy) return
        val q=SearchPolicy.clean(query)
        if(q.isBlank()) { status="Enter a search keyword."; return }
        query=q; activeFilters=filters; results=emptyList(); notices=emptyList(); rounds=0; started=true; timestamp=System.currentTimeMillis()
        lanes=buildList {
            if(filters.source!=Source.PIXABAY && filters.license!=LicenseFilter.PIXABAY)
                SearchPolicy.variations(q).forEach { add(Lane(Provider.WIKIMEDIA,it)) }
            if(filters.source!=Source.WIKIMEDIA && filters.license in listOf(LicenseFilter.ALL,LicenseFilter.PIXABAY))
                add(Lane(Provider.PIXABAY,q))
        }
        if(lanes.isEmpty()) { status="No provider matches these filters."; canLoad=false; persist(); return }
        load()
    }
    fun more() { if(canLoad && !busy) load() }
    private fun load() {
        if(busy) return
        busy=true;canLoad=false;notices=emptyList();rounds++;persist()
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
                        persist()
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
                persist()
            }
        }
    }
}
