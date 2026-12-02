package com.techwadh.stockfinderpro.feature.library

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

internal object LocalThumbnail {
    // Bounded decoded thumbnail memory; never fetch network media in the local library.
    private val cache=object:LruCache<String,Bitmap>(8*1024*1024) {
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    private val permits=Semaphore(2)
    private val unavailable=LruCache<String,Long>(64)
    private fun recentlyFailed(key:String):Boolean = unavailable.get(key)?.let{SystemClock.elapsedRealtime()-it<30_000L}==true
    suspend fun load(file:File):Bitmap? = withContext(Dispatchers.IO) {
        if(Build.VERSION.SDK_INT<27 || !file.isFile) return@withContext null
        val key=file.absolutePath+"|"+file.length()+"|"+file.lastModified()
        cache.get(key)?.let {return@withContext it}
        if(recentlyFailed(key))return@withContext null
        permits.withPermit {
            cache.get(key)?.let{return@withPermit it}
            if(recentlyFailed(key))return@withPermit null
            val retriever=MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.getScaledFrameAtTime(-1L,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,320,180)
                    ?.also{cache.put(key,it);unavailable.remove(key)} ?: run {unavailable.put(key,SystemClock.elapsedRealtime());null}
            } catch(e:CancellationException){throw e}
            catch(_:Exception){unavailable.put(key,SystemClock.elapsedRealtime());null}
            finally {runCatching{retriever.release()}}
        }
    }
}
