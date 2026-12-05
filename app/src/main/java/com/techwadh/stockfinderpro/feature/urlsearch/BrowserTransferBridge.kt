package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import android.util.AtomicFile
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal data class BrowserTransferItem(
    val id:String, val title:String, val sourceKey:String, val sourceLabel:String,
    val clipLabel:String, val state:DownloadTaskState, val status:String,
    val file:File?=null, val bytes:Long=0, val sha256:String=""
) {
    val extension:String get() = if(file?.extension=="webm") "webm" else "mp4"
    val mime:String get() = if(extension=="webm") "video/webm" else "video/mp4"
    fun editorInput():PreparedLocalMedia {
        val local = requireNotNull(file)
        check(local.isFile && local.length()==bytes && hashLocalMedia(local,bytes)==sha256) { "Media integrity check failed" }
        val item = this
        return object : PreparedLocalMedia {
            override val file = local
            override val localBytes = item.bytes
            override val sha256 = item.sha256
            override val probe = RenderInputs.probe(local)
            override val sourceHost = item.sourceLabel
            override fun credits() = "Browser source: ${item.sourceLabel}\nClip range (ms): ${item.clipLabel}\nSHA-256: ${item.sha256}"
        }
    }
}

internal object BrowserTransferBridge {
    private val state = MutableStateFlow<List<BrowserTransferItem>>(emptyList())
    val transfers = state.asStateFlow()
    private val cancelled = ConcurrentHashMap.newKeySet<String>()
    private val retry = ConcurrentHashMap.newKeySet<String>()
    private val live = ConcurrentHashMap.newKeySet<String>()
    private var loaded = false

    private fun root(context:Context) = File(context.filesDir,"browser_downloads")
    private fun entry(task:SniffedDownloadTask):BrowserTransferItem = BrowserTransferItem(
        task.id, task.title, BrowserTransferPolicy.sourceKey(task.media.sourceIdentity),
        task.media.displayName + " · " + task.media.displayHost, task.clipLabel, task.state, task.statusText
    )
    private fun upsert(item:BrowserTransferItem) {
        state.update { current ->
            val index = current.indexOfFirst { it.id==item.id }
            if(index<0) listOf(item)+current else current.toMutableList().apply { set(index,item) }
        }
    }
    fun publish(task:SniffedDownloadTask) {
        live.add(task.id)
        upsert(entry(task))
    }
    fun isCancelled(id:String)=id in cancelled
    fun clearCancel(id:String){cancelled.remove(id)}
    fun cancel(id:String){if(id in live) cancelled.add(id)}
    fun requestRetry(id:String):Boolean {
        if(id !in live) return false
        cancelled.remove(id)
        retry.add(id)
        return true
    }
    fun takeRetry(id:String)=retry.remove(id)
    fun closeSession(ids:List<String>) {
        ids.forEach { live.remove(it);retry.remove(it);cancelled.remove(it) }
        state.update { all -> all.filter { it.id !in ids || it.state==DownloadTaskState.COMPLETED } }
    }
    private fun metadata(item:BrowserTransferItem):JSONObject = JSONObject()
        .put("id",item.id).put("title",item.title).put("sourceKey",item.sourceKey).put("sourceLabel",item.sourceLabel)
        .put("clipLabel",item.clipLabel).put("file",requireNotNull(item.file).name).put("bytes",item.bytes).put("sha256",item.sha256)
    private fun write(item:BrowserTransferItem) {
        val atomic = AtomicFile(File(requireNotNull(item.file).parentFile,"entry.json"))
        val stream = atomic.startWrite()
        try { stream.write(metadata(item).toString().toByteArray(Charsets.UTF_8)); atomic.finishWrite(stream) }
        catch(error:Exception){atomic.failWrite(stream);throw error}
    }
    @Synchronized
    fun load(context:Context) {
        if(loaded)return
        val entries = root(context).listFiles().orEmpty().filter { it.isDirectory && it.name.matches(Regex("[0-9a-f]{64}")) }
            .flatMap { group -> group.listFiles().orEmpty().filter { it.isDirectory }.mapNotNull { folder ->
                runCatching {
                    val json = AtomicFile(File(folder,"entry.json")).openRead().bufferedReader().use { JSONObject(it.readText()) }
                    val id=json.getString("id")
                    val sourceKey=json.getString("sourceKey")
                    val name=json.getString("file")
                    check(id==folder.name && sourceKey==group.name && name in setOf("video.mp4","video.webm"))
                    val file=File(folder,name)
                    val bytes=json.getLong("bytes")
                    val hash=json.getString("sha256")
                    check(bytes>0 && file.isFile && file.length()==bytes && hash.matches(Regex("[0-9a-f]{64}")))
                    BrowserTransferItem(id,json.getString("title"),sourceKey,json.getString("sourceLabel"),
                        json.optString("clipLabel"),DownloadTaskState.COMPLETED,"Saved",file,bytes,hash)
                }.getOrNull()
            } }
        state.update { current -> current + entries.filter { entry -> current.none { it.id==entry.id } } }
        loaded=true
    }
    // Called only on the IO dispatcher. The original downloader's byte count and hash are retained and checked.
    @Synchronized
    fun recordCompleted(context:Context,task:SniffedDownloadTask,ready:PreparedSniffedMedia):PreparedSniffedMedia {
        val item=entry(task)
        val folder=File(File(root(context),item.sourceKey),task.id)
        check(folder.mkdirs() || folder.isDirectory) { "Cannot create private media folder" }
        val ext=if(ready.file.extension.equals("webm",true)) "webm" else "mp4"
        val target=File(folder,"video.$ext")
        val temp=File(folder,"video.partial")
        try {
            check(!isCancelled(task.id)) { "Download cancelled" }
            ready.file.inputStream().use { input -> temp.outputStream().use { output -> input.copyTo(output);output.fd.sync() } }
            check(!isCancelled(task.id) && temp.length()==ready.localBytes && hashLocalMedia(temp,ready.localBytes)==ready.sha256) { "Copy verification failed or cancelled" }
            check(temp.renameTo(target)) { "Could not finalize private media" }
            val completed=item.copy(state=DownloadTaskState.COMPLETED,status="Saved · integrity checked",file=target,bytes=ready.localBytes,sha256=ready.sha256)
            write(completed)
            upsert(completed)
            return ready.copy(file=target)
        } catch(error:Exception) { folder.deleteRecursively();throw error }
    }
    @Synchronized
    fun rename(id:String,title:String) {
        val item=state.value.firstOrNull { it.id==id && it.file!=null } ?: return
        val renamed=item.copy(title=BrowserTransferPolicy.safeTitle(title))
        write(renamed);upsert(renamed)
    }
    @Synchronized
    fun delete(id:String) {
        val item=state.value.firstOrNull { it.id==id && it.file!=null } ?: return
        val folder=requireNotNull(item.file).parentFile ?: error("No folder")
        check(folder.deleteRecursively()) { "Could not delete clip" }
        state.update { it.filterNot { entry -> entry.id==id } }
    }
    fun discardFailed(id:String) {
        state.update { it.filterNot { entry -> entry.id==id && entry.state==DownloadTaskState.FAILED } }
    }
}
