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

internal data class PreparedHlsVideo(override val file:File,val plan:HlsVodPlan,
    override val sha256:String,override val probe:RenderInputs.Probe,override val localBytes:Long,
    val readBytes:Long,val range:HlsClipRange?=null,val requestedRoutes:Int=plan.segments.size):PreparedLocalMedia{
    override val sourceHost get()=plan.url.host
    override fun credits()="Source playlist: "+plan.url+"\nConverted MP4 SHA-256: "+sha256+
        "\nSource declared duration (ms): "+plan.durationMs+"\nSegment response body bytes read: "+readBytes+
        (if(range==null)"\nAll distinct listed segment URLs fully read during export; not a verified source digest."
        else "\nSelected source interval (ms): "+range.startMs+"–"+range.endMs+"\nDistinct segment URLs requested: "+requestedRoutes+"/"+plan.segments.size+"; original source not fully verified.")+
        "\nUser confirmed authorization; source rights not independently verified. Preserve required attribution."
}

/** Full VOD or explicitly selected contiguous range; no playlist rewrite or hidden resource discovery. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object HlsExportEngine{
    suspend fun prepare(context:Context,plan:HlsVodPlan,folder:File,range:HlsClipRange?=null,
        progress:(Int?,Long)->Unit):PreparedHlsVideo{
        if(range==null)require(HlsExportPolicy.eligible(plan.durationMs))
        else require(HlsRangePolicy.valid(range.startMs,range.endMs,plan.durationMs,plan.segments.size))
        val expected=range?.durationMs?:plan.durationMs
        val budget=if(range==null)HlsVodPolicy.MAX_READ_BYTES else HlsRangePolicy.MAX_READ_BYTES
        check(folder.isDirectory&&folder.usableSpace>=UrlVideoPolicy.RESERVE)
        val output=File(folder,"hls.mp4")
        check(!output.exists())
        val bytes=AtomicLong(0)
        val completeRoutes=ConcurrentHashMap.newKeySet<HttpUrl>()
        val requestedRoutes=ConcurrentHashMap.newKeySet<HttpUrl>()
        val client=HlsVodNetwork.playbackClient(plan,bytes,budget,onSegmentRequest={route->
            requestedRoutes.add(route)
            if(range!=null&&!HlsRangePolicy.partialRouteCoverage(plan.segments.size,requestedRoutes.size))
                throw java.io.IOException("Selected range requires all segment routes")
        }){completeRoutes.add(it)}
        var success=false
        try{
            withContext(Dispatchers.Main.immediate){
                val factory=DefaultMediaSourceFactory(OkHttpDataSource.Factory(client))
                val loader=ExoPlayerAssetLoader.Factory(context,DefaultDecoderFactory.Builder(context).build(),Clock.DEFAULT,factory)
                val media=MediaItem.Builder().setUri(plan.url.toString()).setMimeType(MimeTypes.APPLICATION_M3U8).apply{
                    if(range!=null)setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(range.startMs).setEndPositionMs(range.endMs).build())
                }.build()
                val done=CompletableDeferred<Unit>()
                val transformer=Transformer.Builder(context).setAssetLoaderFactory(loader)
                    .setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult){done.complete(Unit)}
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            done.completeExceptionally(IllegalStateException("HLS export failed · "+exportException.errorCode))
                        }
                    }).build()
                var completed=false
                try{
                    transformer.start(EditedMediaItem.Builder(media).build(),output.absolutePath)
                    val holder=ProgressHolder()
                    withTimeout(if(range==null)HlsExportPolicy.MAX_TIME_MS else 300_000L){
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
                if(range==null)check(completeRoutes.containsAll(plan.segments))
                else check(HlsRangePolicy.partialRouteCoverage(plan.segments.size,requestedRoutes.size)&&completeRoutes.isNotEmpty())
                check(bytes.get() in 1..budget)
                val info=RenderInputs.probe(output)
                val size=output.length()
                check(HlsExportPolicy.validOutput(expected,info.durationMs,size))
                val hash=requireNotNull(hashLocalMedia(output,size){operation.ensureActive()})
                PreparedHlsVideo(output,plan,hash,info,size,bytes.get(),range,requestedRoutes.size)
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
