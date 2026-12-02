package com.techwadh.stockfinderpro.feature.explore

import android.content.Context
import androidx.compose.runtime.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import org.json.JSONArray

class SearchSession(context:Context,private val scope:CoroutineScope) {
    private val credentials=CredentialStore(context)
    private val providers=FootageProviders(SecureHttp(),PixabayCache(context))
    private var lanes=emptyList<Lane>()
    private var task:Job?=null
    private var activeFilters=Filters()
    private val historyPrefs=context.applicationContext.getSharedPreferences("recent_searches_v1",Context.MODE_PRIVATE)
    var history by mutableStateOf(emptyList<String>()); private set
    var ready by mutableStateOf(false); private set
    var query by mutableStateOf(""); private set
    var filters by mutableStateOf(Filters()); private set
    var results by mutableStateOf(emptyList<Footage>()); private set
    var busy by mutableStateOf(false); private set
    var started by mutableStateOf(false); private set
    var status by mutableStateOf("Search footage for creative projects."); private set
    var notices by mutableStateOf(emptyList<String>()); private set
    var canLoad by mutableStateOf(false); private set
    var windowFull by mutableStateOf(false); private set
    var providerSummary by mutableStateOf(""); private set
    var failedPage by mutableStateOf(false); private set

    init {
        scope.launch {
            history=withContext(Dispatchers.IO) {
                runCatching {
                    val a=JSONArray(historyPrefs.getString("keywords","[]"))
                    (0 until minOf(a.length(),5)).map{a.getString(it).take(100)}.filter{it.isNotBlank()}
                }.getOrDefault(emptyList())
            }
            ready=true
        }
    }
    fun clearHistory() {
        history=emptyList()
        historyPrefs.edit().remove("keywords").apply()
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
    fun changeQuery(value:String) { if(ready&&!busy) query=value.take(100) }
    fun changeFilters(value:Filters) { if(ready&&!busy) filters=value }
    fun cancel() { task?.cancel() }
    fun start() {
        if(!ready||busy) return
        val q=SearchPolicy.clean(query)
        if(q.isBlank()) { status="Enter a search keyword."; return }
        history=RecentSearches.add(history,q)
        historyPrefs.edit().putString("keywords",JSONArray(history).toString()).apply()
        query=q; activeFilters=filters; results=emptyList(); notices=emptyList(); started=true; failedPage=false;windowFull=false;providerSummary=""
        lanes=buildList {
            if(filters.source in listOf(Source.ALL,Source.WIKIMEDIA) && filters.license in listOf(LicenseFilter.ALL,LicenseFilter.OPEN,LicenseFilter.REVIEW))
                SearchPolicy.variations(q).forEach { add(Lane(Provider.WIKIMEDIA,it)) }
            if(filters.source in listOf(Source.ALL,Source.PIXABAY) && filters.license in listOf(LicenseFilter.ALL,LicenseFilter.PIXABAY))
                add(Lane(Provider.PIXABAY,q))
            if(filters.source in listOf(Source.ALL,Source.PEXELS)&&filters.license in listOf(LicenseFilter.ALL,LicenseFilter.PEXELS))add(Lane(Provider.PEXELS,q))
        }
        if(lanes.isEmpty()) { status="No provider matches these filters."; updatePaging(); return }
        load()
    }
    fun more() { if(canLoad && !busy) load() }
    // Explicit next window: retain provider cursors and filters, release only old gallery rows.
    fun nextWindow() { if(windowFull && !busy) { results=emptyList(); updatePaging(); load() } }
    private fun load() {
        if(busy) return
        busy=true;canLoad=false;windowFull=false;failedPage=false;notices=emptyList()
        task=scope.launch {
            try {
                for(lane in lanes.filter { !it.finished }) {
                    ensureActive()
                    status="Searching ${lane.provider.label}…"
                    try {
                        val page=withContext(Dispatchers.IO) { when(lane.provider) {
                            Provider.WIKIMEDIA -> providers.wikimedia(lane.query,lane.cursor)
                            Provider.PIXABAY -> {
                                val key=withContext(Dispatchers.IO) { credentials.read(Provider.PIXABAY.name) }
                                    ?: throw ProviderFailure("Add an API key in Settings")
                                providers.pixabay(lane.query,key,lane.cursor["page"]?.toIntOrNull() ?: 1,activeFilters)
                            }
                            Provider.PEXELS -> {
                                val key=credentials.read(Provider.PEXELS.name)?:throw ProviderFailure("Add an API key in Settings")
                                providers.pexels(lane.query,key,lane.cursor["page"]?.toIntOrNull()?:1,activeFilters)
                            }
                        }
                        }
                        // Commit each successful lane immediately so cancellation cannot discard completed pages.
                        val previous=results
                        val filters=activeFilters
                        results=withContext(Dispatchers.Default){SearchPolicy.appendUnique(previous,page.items,filters)}
                        if(page.accessible!=null) lane.accessible=page.accessible
                        if(page.reported!=null) lane.reported=page.reported
                        if(page.next==null) lane.finished=true
                        else if(page.next==lane.cursor) {
                            lane.finished=true
                            notices=notices+"${lane.provider.label}: repeated cursor; this lane stopped. Refine keyword for more results."
                        } else lane.cursor=page.next
                        if(page.cached) notices=notices+lane.provider.label+" · cached response (24 hours)"

                    } catch(e:CancellationException) { throw e }
                    catch(e:ProviderFailure) { failedPage=true;notices=notices+"${lane.provider.label}: ${e.safeMessage}" }
                    catch(_:Exception) { failedPage=true;notices=notices+"${lane.provider.label}: connection, cache or response error" }
                }
                status=if(results.isEmpty()&&failedPage) "Search incomplete · retry or choose another provider." else if(results.isEmpty()) "No matching clips in this window yet." else "${results.size} matching clips in gallery"
            } catch(e:CancellationException) {
                status="Cancelled · ${results.size} clips retained"
                throw e
            } finally {
                busy=false;task=null
                updatePaging()

            }
        }
    }
}
