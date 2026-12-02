package com.techwadh.stockfinderpro.core.search

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

// Successful identical requests remain cached for 24 hours; refuse new requests
// when the bounded cache is full instead of evicting still-fresh responses.
class PixabayCacheFullException:Exception()

class PixabayCache(context:Context) {
    private val dir=File(context.applicationContext.filesDir,"pixabay_search_v1")
    suspend fun getOrFetch(identity:String,fetch:suspend ()->JSONObject):Pair<JSONObject,Boolean> = lock.withLock {
        val name=MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
        val file=File(dir,"$name.json")
        val cached=withContext(Dispatchers.IO) {
            check(dir.isDirectory || dir.mkdirs())
            val now=System.currentTimeMillis()
            dir.listFiles()?.filter { it.name.endsWith(".json") && now-it.lastModified() >= TTL }?.forEach { it.delete() }
            if(file.isFile && now-file.lastModified() < TTL) {
                check(file.length() <= MAX_BYTES)
                JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8))
            } else {
                if((dir.listFiles()?.count { it.name.endsWith(".json") } ?: 0) >= MAX_ENTRIES) throw PixabayCacheFullException()
                null
            }
        }
        if(cached!=null) return@withLock cached to true
        val result=fetch()
        withContext(Dispatchers.IO) {
            val bytes=result.toString().toByteArray(Charsets.UTF_8)
            check(bytes.size<=MAX_BYTES)
            val atomic=AtomicFile(file)
            val out=atomic.startWrite()
            try { out.write(bytes); atomic.finishWrite(out) }
            catch(e:Exception) { atomic.failWrite(out); throw e }
        }
        result to false
    }
    companion object {
        const val TTL=24L*60*60*1000
        const val MAX_ENTRIES=128
        const val MAX_BYTES=1024L*1024
        private val lock=Mutex()
    }
}
