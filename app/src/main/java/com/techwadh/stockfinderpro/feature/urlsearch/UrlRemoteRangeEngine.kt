package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import com.techwadh.stockfinderpro.feature.studio.SegmentPolicy
import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/** Authorized exact progressive route only; no full-file download fallback. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object UrlRemoteRangeEngine{
    suspend fun prepare(context:Context,video:UrlVideo,start:Long,end:Long,duration:Long,folder:File,
        progress:(Int?,Long)->Unit):PreparedUrlVideo{
        require(video.rangeCapable&&UrlRemoteRangePolicy.valid(start,end,duration))
        check(folder.isDirectory&&folder.usableSpace>=UrlVideoPolicy.RESERVE)
        val output=File(folder,"range.mp4")
        check(!output.exists())
        val bytes=AtomicLong(0L)
        val client=UrlVideoNetwork.playbackClient(video,bytes,true)
        var success=false
        try{
            withContext(Dispatchers.Main.immediate){
                val source=DefaultMediaSourceFactory(OkHttpDataSource.Factory(client))
                val loader=ExoPlayerAssetLoader.Factory(context,DefaultDecoderFactory.Builder(context).build(),Clock.DEFAULT,source)
                val media=MediaItem.Builder().setUri(video.media.toString()).setMimeType(video.mime)
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(start).setEndPositionMs(end).build()).build()
                val edited=EditedMediaItem.Builder(media).build()
                val done=CompletableDeferred<Unit>()
                val transformer=Transformer.Builder(context).setAssetLoaderFactory(loader)
                    .setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult){done.complete(Unit)}
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            done.completeExceptionally(IllegalStateException("Remote range export failed"))
                        }
                    }).build()
                var complete=false
                try{
                    transformer.start(edited,output.absolutePath)
                    val holder=ProgressHolder()
                    withTimeout(5*60*1000L){
                        while(!done.isCompleted){
                            progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null,bytes.get())
                            check(folder.usableSpace>=UrlVideoPolicy.RESERVE)
                            delay(250)
                        }
                        done.await()
                    }
                    complete=true
                }finally{if(!complete)runCatching{transformer.cancel()}}
            }
            val result=withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                val probe=RenderInputs.probe(output)
                check(SegmentPolicy.validDuration(probe.durationMs,end-start))
                check(bytes.get() in 1..UrlRemoteRangePolicy.budget(video.bytes))
                val size=output.length()
                check(size in 1..UrlVideoPolicy.MAX_VIDEO)
                val digest=MessageDigest.getInstance("SHA-256")
                output.inputStream().use{input->
                    val buffer=ByteArray(64*1024)
                    while(true){operation.ensureActive();val n=input.read(buffer);if(n<0)break;digest.update(buffer,0,n)}
                }
                val sha=digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
                PreparedUrlVideo(output,video,sha,probe,size,UrlPreparedRange(start,end,bytes.get()))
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
