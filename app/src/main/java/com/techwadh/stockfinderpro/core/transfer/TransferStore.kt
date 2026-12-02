package com.techwadh.stockfinderpro.core.transfer

import android.content.Context
import android.util.AtomicFile
import androidx.work.*
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

data class TransferRecord(val id:String,val workId:UUID,val provider:Provider,val clipId:String,
    val title:String,val creator:String,val source:String,val license:String,val licenseUrl:String,
    val credit:String,val restrictions:String,val url:String,val mime:String,val width:Int,val height:Int,
    val bytes:Long,val sha1:String?,val created:Long) {
    val extension get()=requireNotNull(TransferPolicy.extension(mime))
    val filename get()="StockFinder_"+provider.name.lowercase()+"_"+id.take(12)+"."+extension
    fun json()=JSONObject().put("id",id).put("workId",workId.toString()).put("provider",provider.name)
        .put("clipId",clipId).put("title",title).put("creator",creator).put("source",source)
        .put("license",license).put("licenseUrl",licenseUrl).put("credit",credit).put("restrictions",restrictions)
        .put("url",url).put("mime",mime).put("width",width).put("height",height)
        .put("bytes",bytes).put("sha1",sha1.orEmpty()).put("created",created)
    companion object {
        fun parse(o:JSONObject)=TransferRecord(o.getString("id"),UUID.fromString(o.getString("workId")),
            Provider.valueOf(o.getString("provider")),o.getString("clipId"),o.getString("title"),o.getString("creator"),
            o.getString("source"),o.getString("license"),o.optString("licenseUrl"),o.optString("credit"),o.optString("restrictions"),
            o.getString("url"),o.getString("mime"),o.getInt("width"),o.getInt("height"),o.getLong("bytes"),
            o.optString("sha1").ifBlank { null },o.getLong("created"))
    }
}

class TransferStore(context:Context) {
    private val app=context.applicationContext
    private val root=File(app.filesDir,"transfers_v1")
    val manager=WorkManager.getInstance(app)
    fun dir(id:String):File {
        require(Regex("^[a-f0-9]{64}$").matches(id))
        return File(root,id)
    }
    fun record(id:String):TransferRecord?=runCatching {
        TransferRecord.parse(JSONObject(AtomicFile(File(dir(id),"job.json")).readFully().toString(Charsets.UTF_8)))
            .also { check(it.id==id) }
    }.getOrNull()
    fun records():List<TransferRecord> = root.listFiles()?.mapNotNull { record(it.name) }?.sortedByDescending { it.created }.orEmpty()
    fun video(r:TransferRecord)=File(dir(r.id),r.filename)
    fun credits(r:TransferRecord)=File(dir(r.id),"credits.txt")
    fun verified(r:TransferRecord):Boolean=runCatching {
        val media=video(r)
        val marker=File(dir(r.id),"verified.json")
        if(!media.isFile||!credits(r).isFile||!marker.isFile||marker.length() !in 1L..16384L) return@runCatching false
        val o=JSONObject(AtomicFile(marker).readFully().toString(Charsets.UTF_8))
        val hash=o.getString("sha1")
        TransferPolicy.verifiedSize(media.length(),o.getLong("bytes"),hash)&&TransferPolicy.validHash(r.sha1,hash)
    }.getOrDefault(false)
    fun write(file:File,bytes:ByteArray) {
        val atomic=AtomicFile(file)
        val stream=atomic.startWrite()
        try { stream.write(bytes); atomic.finishWrite(stream) }
        catch(e:Exception) { atomic.failWrite(stream); throw e }
    }
    fun add(clip:Footage,variant:Rendition):String = synchronized(LOCK) {
        require(TransferPolicy.options(clip).contains(variant))
        require(SearchPolicy.sourceUrl(clip.sourceUrl,clip.provider)!=null)
        val id=TransferPolicy.id(clip.provider,clip.id,variant.url)
        val old=record(id)
        if(old!=null) {
            if(verified(old)) return@synchronized "Already downloaded · open Transfers"
            val info=manager.getWorkInfoById(old.workId).get()
            if(info!=null && !info.state.isFinished) return@synchronized "Already queued · open Transfers"
            enqueue(old)
            return@synchronized "Download queued again"
        }
        check(records().size<40) { "Transfer history limit reached" }
        val record=TransferRecord(id,UUID.randomUUID(),clip.provider,clip.id,clip.title,clip.creator,clip.sourceUrl,
            clip.license,clip.licenseUrl.orEmpty(),clip.credit,clip.restrictions,variant.url,variant.mime,variant.width,
            variant.height,variant.bytes,variant.expectedSha1,System.currentTimeMillis())
        enqueue(record)
        "Download queued · open Transfers"
    }
    fun retry(r:TransferRecord):String = synchronized(LOCK) {
        if(verified(r)) return@synchronized "Already downloaded"
        val latest=record(r.id) ?: return@synchronized "Transfer not found"
        val info=manager.getWorkInfoById(latest.workId).get()
        if(info!=null && !info.state.isFinished) return@synchronized "Already active"
        enqueue(latest)
        "Download queued again"
    }
    private fun enqueue(record:TransferRecord) {
        val folder=dir(record.id)
        check(folder.isDirectory || folder.mkdirs())
        val work=OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf("transferId" to record.id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
            .addTag(TAG).build()
        val next=record.copy(workId=work.id)
        write(File(folder,"job.json"),next.json().toString().toByteArray(Charsets.UTF_8))
        manager.enqueueUniqueWork("sfp-transfer-"+record.id,ExistingWorkPolicy.REPLACE,work).result.get()
    }
    // Only inactive jobs may be removed. The same filesystem lock used by the worker
    // protects against WorkManager cancellation being reported before a worker exits.
    fun deleteInactive(id:String, incompleteOnly:Boolean=false):String = synchronized(LOCK) {
        val r=record(id) ?: return@synchronized "Transfer already removed"
        val state=manager.getWorkInfoById(r.workId).get()?.state
        if(state!=null&&!state.isFinished)return@synchronized "Pause the transfer first, then retry deletion."
        val folder=dir(id)
        val trash=File(app.filesDir,"transfer_trash")
        check(trash.isDirectory||trash.mkdirs())
        val target=File(trash,id+"-"+UUID.randomUUID())
        java.io.RandomAccessFile(File(folder,"transfer.lock"),"rw").use { file ->
            val lock=try{file.channel.tryLock()}catch(_:java.nio.channels.OverlappingFileLockException){null}
                ?: return@synchronized "Transfer is still closing. Try again."
            try {
                if(incompleteOnly&&verified(r))return@synchronized "Download completed; delete from Library if needed."
                check(folder.renameTo(target)){"Could not remove transfer"}
            } finally {lock.release()}
        }
        val favourites=app.getSharedPreferences("library_preferences_v1",Context.MODE_PRIVATE)
        favourites.edit().putStringSet("favourites",favourites.getStringSet("favourites",emptySet()).orEmpty()-id).apply()
        val history=app.getSharedPreferences("transfer_visibility_v1",Context.MODE_PRIVATE)
        history.edit().putStringSet("hidden",history.getStringSet("hidden",emptySet()).orEmpty()-id).apply()
        if(target.deleteRecursively()) "File and transfer record deleted" else "Removed from library; some private files could not be cleaned up"
    }
    fun cancel(r:TransferRecord) { manager.cancelWorkById(r.workId).result.get() }
    companion object { const val TAG="sfp-transfers-v1"; private val LOCK=Any() }
}
