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
    private var previous:SearchSnapshot?=null
    var hasPrevious by mutableStateOf(false); private set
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
    var windowFull by mutableStateOf(false); private set
    var providerSummary by mutableStateOf(""); private set
    var failedPage by mutableStateOf(false); private set

    init {
        scope.launch {
            val old=withContext(Dispatchers.IO){store.read()}
            previous=old?.takeIf{it.started}
            hasPrevious=previous!=null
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
    fun restorePrevious() {
        if(!ready||busy||started)return
        val old=previous?.takeIf{System.currentTimeMillis()-it.timestamp in 0 until SnapshotCodec.TTL} ?: run {
            hasPrevious=false;previous=null;status="Saved search expired. Start a new search.";return
        }
        query=old.query;filters=old.filters;activeFilters=old.active;results=old.results
        lanes=old.lanes.map{it.copy(cursor=it.cursor.toMap())};rounds=old.rounds;started=true;timestamp=old.timestamp
        status="${results.size} restored clips"+if(old.interrupted) " · interrupted search" else ""
        updatePaging()
    }
    private fun updatePaging() {
        val more=lanes.any{!it.finished}
        canLoad=PaginationPolicy.canLoad(started,more,results.size)
        windowFull=PaginationPolicy.windowFull(started,more,results.size)
        providerSummary=lanes.groupBy{it.provider}.entries.joinToString(" · ") { (provider,group) ->
            val lane=group.first()
            val progress=if(provider==Provider.PIXABAY && lane.accessible!=null) {
                val accessible=lane.accessible ?: 0
                val reported=lane.reported
                "API accessible: $accessible"+(if(reported!=null && reported>accessible) " of $reported found" else "")+
                    if(group.all{it.finished}) " (end)" else ""
            } else if(group.all{it.finished}) "end of pages" else "more pages available"
            provider.label+": "+progress
        }
    }
    private fun persist() {
        if(!ready||!started)return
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
        query=q; activeFilters=filters; results=emptyList(); notices=emptyList(); rounds=0; started=true; timestamp=System.currentTimeMillis(); failedPage=false;windowFull=false;providerSummary=""
        lanes=buildList {
            if(filters.source!=Source.PIXABAY && filters.license!=LicenseFilter.PIXABAY)
                SearchPolicy.variations(q).forEach { add(Lane(Provider.WIKIMEDIA,it)) }
            if(filters.source!=Source.WIKIMEDIA && filters.license in listOf(LicenseFilter.ALL,LicenseFilter.PIXABAY))
                add(Lane(Provider.PIXABAY,q))
        }
        if(lanes.isEmpty()) { status="No provider matches these filters."; updatePaging(); persist(); return }
        load()
    }
    fun more() { if(canLoad && !busy) load() }
    // Explicit next window: retain provider cursors and filters, release only old gallery rows.
    fun nextWindow() { if(windowFull && !busy) { results=emptyList(); updatePaging(); load() } }
    private fun load() {
        if(busy) return
        busy=true;canLoad=false;windowFull=false;failedPage=false;notices=emptyList();if(rounds<Int.MAX_VALUE) rounds++;persist()
        task=scope.launch {
            try {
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
                        // Commit each successful lane immediately so cancellation cannot discard completed pages.
                        results=SearchPolicy.appendUnique(results,page.items,activeFilters)
                        if(page.accessible!=null) lane.accessible=page.accessible
                        if(page.reported!=null) lane.reported=page.reported
                        if(page.next==null) lane.finished=true
                        else if(page.next==lane.cursor) {
                            failedPage=true
                            notices=notices+"${lane.provider.label}: repeated cursor; retry page or refine keyword."
                        } else lane.cursor=page.next
                        if(page.cached) notices=notices+"Pixabay · cached response (24-hour policy)"
                        persist()
                    } catch(e:CancellationException) { throw e }
                    catch(e:ProviderFailure) { failedPage=true;notices=notices+"${lane.provider.label}: ${e.safeMessage}" }
                    catch(_:Exception) { failedPage=true;notices=notices+"${lane.provider.label}: connection, cache or response error" }
                }
                status=if(results.isEmpty()) "No matching clips in this window yet." else "${results.size} matching clips in gallery"
            } catch(e:CancellationException) {
                status="Cancelled · ${results.size} clips retained"
                throw e
            } finally {
                busy=false;task=null
                updatePaging()
                persist()
            }
        }
    }
}
