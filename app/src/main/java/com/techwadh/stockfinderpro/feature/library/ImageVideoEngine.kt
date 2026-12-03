package com.techwadh.stockfinderpro.feature.library

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.feature.studio.*
import kotlinx.coroutines.*
import java.io.File

internal data class ImageVideoRequest(val images:List<ImportedStill>,val ratio:String,val edge:Int,val fps:Int,
    val fill:Boolean,val zoom:ZoomMotion,val strength:Int,val fade:Boolean)
internal data class ImageVideoResult(val file:File,val probe:RenderInputs.Probe,val fps:Double?)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object ImageVideoEngine {
    suspend fun render(context:Context,request:ImageVideoRequest,output:File,progress:(Int?)->Unit):ImageVideoResult =
        withContext(Dispatchers.Main.immediate){
            val lengths=request.images.map{it.seconds*1000L}
            val duration=ImageVideoPolicy.durationMs(request.images.map{it.seconds})
            val profile=ImageVideoPolicy.profile(request.fps,request.edge)
            val (w,h)=RenderGeometry.size(request.edge,request.ratio)
            withContext(Dispatchers.IO){
                check(request.images.all{it.file.isFile&&it.file.length()>0}){"An imported image is missing; import it again"}
                check(output.parentFile!!.usableSpace>=ExportPolicy.minimumFree(duration,request.edge,profile)){"Not enough storage for estimated output"}
                check(!output.exists()||output.delete()){"Could not replace output"}
                val c=EncoderCapabilities.check(w,h,profile)
                check(c.supported){c.error?:"Unsupported encoder profile"}
            }
            val visual=VisualEffectSettings(transition=if(request.fade)SceneTransition.DIP_BLACK else SceneTransition.CUT,
                intro=request.fade,outro=request.fade,zoom=request.zoom,zoomPercent=request.strength)
            val items=request.images.map{still->
                val media=MediaItem.Builder().setUri(Uri.fromFile(still.file)).setMimeType("image/jpeg")
                    .setImageDurationMs(still.seconds*1000L).build()
                EditedMediaItem.Builder(media).setDurationUs(still.seconds*1_000_000L).setFrameRate(request.fps)
                    .setEffects(Effects(emptyList(),editEffects(w,h,request.fill,0,false))).build()
            }
            val composition=Composition.Builder(listOf(EditedMediaItemSequence.Builder(items).build()))
                .setEffects(Effects(emptyList(),StudioVideoEffects.build(visual,lengths))).build()
            val done=CompletableDeferred<ExportResult>()
            val encoder=DefaultEncoderFactory.Builder(context).setEnableFallback(false)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(requireNotNull(profile.bitrate)).build()).build()
            val transformer=Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).setEncoderFactory(encoder)
                .addListener(object:Transformer.Listener{
                    override fun onCompleted(composition:Composition,exportResult:ExportResult){done.complete(exportResult)}
                    override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                        done.completeExceptionally(IllegalStateException("Image video encoder failed ("+exportException.errorCode+")"))
                    }
                }).build()
            var ok=false
            try{
                transformer.start(composition,output.absolutePath)
                val holder=ProgressHolder()
                val stats=withTimeout(20*60*1000L){
                    while(!done.isCompleted){
                        progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null)
                        delay(250)
                    }
                    done.await()
                }
                val actual=withContext(Dispatchers.IO){
                    val p=RenderInputs.probe(output)
                    check(ImageVideoPolicy.outputValid(p,w,h,duration)){"Output duration, dimensions or audio differ from request"}
                    check(EncoderCapabilities.videoMime(output)==profile.codec.mime){"Output codec mismatch"}
                    p
                }
                val fps=ExportPolicy.averageFps(stats.videoFrameCount,actual.durationMs)
                check(fps!=null&&kotlin.math.abs(fps-request.fps)<=2.0){"Output frame rate differs from requested profile"}
                currentCoroutineContext().ensureActive();ok=true
                ImageVideoResult(output,actual,fps)
            }finally{
                if(!ok){runCatching{transformer.cancel()};withContext(NonCancellable+Dispatchers.IO){output.delete()}}
            }
        }
}
