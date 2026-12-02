package com.techwadh.stockfinderpro.core.search

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

// Retain fresh API responses; only actual available disk space limits new requests.
class PixabayCacheFullException:Exception()

class PixabayCache(context:Context) {
    private val dir=File(context.applicationContext.filesDir,"pixabay_search_v1")
    suspend fun getOrFetch(identity:String,fetch:suspend ()->JSONObject):Pair<JSONObject,Boolean> = lock.withLock {
        val name=MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
        val file=File(dir,"$name.json")
        val cached=withContext(Dispatchers.IO) {
            check(dir.isDirectory || dir.mkdirs())
            val now=System.currentTimeMillis()
            // Throttle expiry sweeps; never evict a still-fresh response.
            if(now-lastSweep>=60_000L || now<lastSweep) {
                dir.listFiles()?.filter { it.name.endsWith(".json") && now-it.lastModified()>=TTL }?.forEach { it.delete() }
                lastSweep=now
            }
            if(file.isFile && now-file.lastModified() < TTL) {
                check(file.length() <= MAX_BYTES)
                JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8))
            } else {
                if(!PixabayCachePolicy.canStore(dir.usableSpace)) {
                    dir.listFiles()?.filter { it.name.endsWith(".json") && now-it.lastModified()>=TTL }?.forEach { it.delete() }
                    if(!PixabayCachePolicy.canStore(dir.usableSpace)) throw PixabayCacheFullException()
                }
                null
            }
        }
        if(cached!=null) return@withLock cached to true
        val result=fetch()
        // Once a successful response arrives, finish its bounded atomic write even if the UI cancels.
        withContext(Dispatchers.IO+NonCancellable) {
            val bytes=result.toString().toByteArray(Charsets.UTF_8)
            check(bytes.size<=MAX_BYTES)
            val atomic=AtomicFile(file)
            val out=atomic.startWrite()
            try { out.write(bytes); atomic.finishWrite(out) }
            catch(e:Exception) { atomic.failWrite(out); throw e }
        }
        result to false
    }
    suspend fun cleanExpired():Int = lock.withLock {
        withContext(Dispatchers.IO){
            val now=System.currentTimeMillis()
            val count=dir.listFiles()?.count{it.name.endsWith(".json")&&now-it.lastModified()>=TTL&&it.delete()}?:0
            lastSweep=now
            count
        }
    }
    companion object {
        const val TTL=24L*60*60*1000
        const val MAX_BYTES=1024L*1024
        private val lock=Mutex()
        private var lastSweep=0L
    }
}
