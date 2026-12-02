package com.techwadh.stockfinderpro.feature.library

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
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
    suspend fun load(file:File):Bitmap? = withContext(Dispatchers.IO) {
        if(Build.VERSION.SDK_INT<27 || !file.isFile) return@withContext null
        val key=file.absolutePath+"|"+file.length()+"|"+file.lastModified()
        cache.get(key)?.let {return@withContext it}
        permits.withPermit {
            cache.get(key)?.let{return@withPermit it}
            val retriever=MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.getScaledFrameAtTime(-1L,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,320,180)
                    ?.also{cache.put(key,it)}
            } catch(_:Exception){null}
            finally {runCatching{retriever.release()}}
        }
    }
}
