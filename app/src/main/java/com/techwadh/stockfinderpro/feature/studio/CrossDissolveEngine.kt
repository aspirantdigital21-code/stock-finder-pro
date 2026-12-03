package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Size
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.VideoCompositorSettings
import androidx.media3.transformer.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

/** Pairwise precompositing avoids unsupported gaps in Media3 1.5.1 video sequences. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object CrossDissolveEngine {
    data class Assembly(val segments:List<RenderInputs.Segment>,val cueLengths:List<Long>)
    suspend fun assemble(context:Context,inputs:List<RenderInputs.Segment>,folder:File,
        width:Int,height:Int,fill:Boolean,requested:Long,progress:(Int?)->Unit):Assembly {
        val plan=CrossDissolvePolicy.plan(inputs.map{it.endMs-it.startMs},requested)
        val pieces=mutableListOf<RenderInputs.Segment>()
        val actual=mutableListOf<Long>()
        for(i in inputs.indices){
            currentCoroutineContext().ensureActive()
            val s=inputs[i]
            val before=plan.overlaps.getOrNull(i-1)?:0L
            val after=plan.overlaps.getOrNull(i)?:0L
            pieces+=s.copy(startMs=s.startMs+before,endMs=s.endMs-after)
            if(after>0){
                val incoming=inputs[i+1]
                val file=File(folder,"blend_"+UUID.randomUUID()+".mp4")
                val probe=blend(context,s.copy(startMs=s.endMs-after),incoming.copy(endMs=incoming.startMs+after),
                    file,width,height,fill,after){p->
                    progress(p?.let{(i*100+it)/(plan.overlaps.size*2)})
                }
                val usable=minOf(after,probe.durationMs)
                check(usable>0&&kotlin.math.abs(probe.durationMs-after)<=150L){"Cross-dissolve segment duration differs"}
                actual+=usable
                pieces+=RenderInputs.Segment(file,s.record,0L,usable,probe,true)
            }
        }
        return Assembly(pieces,plan.cueLengths(actual))
    }

    private suspend fun blend(context:Context,outgoing:RenderInputs.Segment,incoming:RenderInputs.Segment,
        output:File,width:Int,height:Int,fill:Boolean,duration:Long,progress:(Int?)->Unit):RenderInputs.Probe =
        withContext(Dispatchers.Main.immediate){
            fun item(s:RenderInputs.Segment):EditedMediaItem {
                val media=MediaItem.Builder().setUri(Uri.fromFile(s.file))
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(s.startMs).setEndPositionMs(s.endMs).build()).build()
                return EditedMediaItem.Builder(media).setRemoveAudio(true)
                    .setEffects(Effects(emptyList(),editEffects(width,height,fill,0,false))).build()
            }
            // Input zero is the primary/top stream. Input one remains opaque underneath it.
            val settings=object:VideoCompositorSettings{
                override fun getOutputSize(inputSizes:List<Size>)=Size(width,height)
                override fun getOverlaySettings(inputId:Int,presentationTimeUs:Long):OverlaySettings =
                    OverlaySettings.Builder().setAlphaScale(if(inputId==0)CrossDissolvePolicy.outgoingAlpha(presentationTimeUs,duration) else 1f).build()
            }
            val composition=Composition.Builder(listOf(
                EditedMediaItemSequence.Builder(listOf(item(outgoing))).build(),
                EditedMediaItemSequence.Builder(listOf(item(incoming))).build()
            )).setVideoCompositorSettings(settings).build()
            val complete=CompletableDeferred<Unit>()
            val transformer=Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(object:Transformer.Listener{
                    override fun onCompleted(composition:Composition,exportResult:ExportResult){complete.complete(Unit)}
                    override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                        complete.completeExceptionally(IllegalStateException("Cross-dissolve compositor failed ("+exportException.errorCode+")"))
                    }
                }).build()
            var ok=false
            try{
                transformer.start(composition,output.absolutePath)
                val holder=ProgressHolder()
                withTimeout(120_000L){
                    while(!complete.isCompleted){
                        progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null)
                        delay(250)
                    }
                    complete.await()
                }
                val info=withContext(Dispatchers.IO){RenderInputs.probe(output)}
                check(info.width==width&&info.height==height&&!info.audio&&kotlin.math.abs(info.durationMs-duration)<=150L){"Invalid cross-dissolve intermediate"}
                ok=true
                info
            }finally{if(!ok){runCatching{transformer.cancel()};output.delete()}}
        }
}
