package com.techwadh.stockfinderpro.core.transfer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.WorkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext

data class CatalogSnapshot(val records:List<TransferRecord> = emptyList(),
    val complete:Set<String> = emptySet(),val bytes:Long=0L,val ready:Boolean=false)

/** One activity-scoped snapshot; progress updates do not rescan the filesystem. */
class MediaCatalog(context:Context) {
    val store=TransferStore(context.applicationContext)
    var snapshot by mutableStateOf(CatalogSnapshot()); private set
    var infos by mutableStateOf(emptyList<WorkInfo>()); private set
    private val invalidations=MutableStateFlow(0L)
    fun refresh() { invalidations.update { it+1 } }
    suspend fun observe() {
        val states=store.manager.getWorkInfosByTagFlow(TransferStore.TAG)
            .onEach { infos=it }
            .map { list -> list.associate { it.id to it.state } }
            .distinctUntilChanged()
        combine(states,invalidations) { _, _ -> Unit }.collectLatest {
            snapshot=withContext(Dispatchers.IO) {
                val records=store.records()
                val verified=records.filter { store.verified(it) }
                CatalogSnapshot(records,verified.map { it.id }.toSet(),verified.sumOf { store.video(it).length() },true)
            }
        }
    }
}
