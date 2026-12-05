package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import kotlinx.coroutines.*
import okhttp3.HttpUrl
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

internal data class PreparedDashVideo(override val file:File,val plan:DashVodPlan,
    override val sha256:String,override val probe:RenderInputs.Probe,override val localBytes:Long,
    val readBytes:Long):PreparedLocalMedia{
    override val sourceHost get()=plan.url.host
    override fun credits()="Source manifest: "+plan.url+"\nConverted MP4 SHA-256: "+sha256+
        "\nSource declared duration (ms): "+plan.durationMs+"\nResponse body bytes read: "+readBytes+
        "\nAll listed resource routes fully read; original source digest not verified. User confirmed authorization."
}

/** Complete authorized static MPD export only. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object DashExportEngine{
    suspend fun prepare(context:Context,plan:DashVodPlan,folder:File,
        progress:(Int?,Long)->Unit):PreparedDashVideo{
        require(HlsExportPolicy.eligible(plan.durationMs))
        val expected=plan.durationMs
        val budget=HlsVodPolicy.MAX_READ_BYTES
        check(folder.isDirectory&&folder.usableSpace>=UrlVideoPolicy.RESERVE)
        val output=File(folder,"dash.mp4")
        check(!output.exists())
        val bytes=AtomicLong(0)
        val completeRoutes=ConcurrentHashMap.newKeySet<HttpUrl>()
        val client=DashVodNetwork.playbackClient(plan,bytes,budget,onSegmentRead={completeRoutes.add(it)})
        var success=false
        try{
            withContext(Dispatchers.Main.immediate){
                val factory=DefaultMediaSourceFactory(OkHttpDataSource.Factory(client))
                val loader=ExoPlayerAssetLoader.Factory(context,DefaultDecoderFactory.Builder(context).build(),Clock.DEFAULT,factory)
                val media=MediaItem.Builder().setUri(plan.url.toString()).setMimeType(MimeTypes.APPLICATION_MPD).build()
                val done=CompletableDeferred<Unit>()
                val transformer=Transformer.Builder(context).setAssetLoaderFactory(loader)
                    .setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult){done.complete(Unit)}
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            done.completeExceptionally(IllegalStateException("DASH export failed · "+exportException.errorCode))
                        }
                    }).build()
                var completed=false
                try{
                    transformer.start(EditedMediaItem.Builder(media).build(),output.absolutePath)
                    val holder=ProgressHolder()
                    withTimeout(HlsExportPolicy.MAX_TIME_MS){
                        while(!done.isCompleted){
                            check(folder.usableSpace>=UrlVideoPolicy.RESERVE&&output.length()<=HlsExportPolicy.MAX_OUTPUT_BYTES)
                            progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null,bytes.get())
                            delay(250)
                        }
                        done.await()
                    }
                    completed=true
                }finally{if(!completed)runCatching{transformer.cancel()}}
            }
            val result=withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(completeRoutes.containsAll(plan.resources.keys))
                check(bytes.get() in 1..budget)
                val info=RenderInputs.probe(output)
                val size=output.length()
                check(HlsExportPolicy.validOutput(expected,info.durationMs,size)&&info.audio==plan.audio)
                val hash=requireNotNull(hashLocalMedia(output,size){operation.ensureActive()})
                PreparedDashVideo(output,plan,hash,info,size,bytes.get())
            }
            currentCoroutineContext().ensureActive()
            success=true
            return result
        }finally{
            withContext(NonCancellable+Dispatchers.IO){
                runCatching{client.dispatcher.cancelAll()}
                runCatching{client.connectionPool.evictAll()}
                if(!success)output.delete()
            }
        }
    }
}
