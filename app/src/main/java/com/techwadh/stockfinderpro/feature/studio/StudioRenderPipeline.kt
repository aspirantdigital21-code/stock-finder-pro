package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import kotlinx.coroutines.*
import java.io.File

/** Immutable request: UI changes cannot alter an in-flight composition. */
internal data class StudioRenderRequest(val project:StudioProject,val settings:CreativeSettings,
    val voice:NarrationAsset?,val music:NarrationAsset?,val proxy:Boolean)
internal data class StudioRenderOutcome(val file:File,val probe:RenderInputs.Probe,
    val sources:List<RenderInputs.Segment>,val cueLengths:List<Long>,val stats:ExportStats?,val plannedMs:Long)

internal object StudioRenderPipeline {
    suspend fun run(context:Context,request:StudioRenderRequest,inputs:List<RenderInputs.Segment>,
        folder:File,progress:(Int?)->Unit):StudioRenderOutcome {
        val p=request.project;val c=request.settings;val proxy=request.proxy
        val output=File(folder,if(proxy)"review_preview.mp4" else "storyboard.mp4")
        val (w,h)=if(proxy)StudioProxyPolicy.size(c.ratio) else RenderGeometry.size(c.edge,c.ratio)
        check(inputs.size==p.scenes.size&&inputs.isNotEmpty()){"Some source ranges are missing; prepare again"}
        StudioImagePolicy.blocker(p,c.visual,c.mute)?.let{error(it)}
        CrossDissolvePolicy.blocker(c.visual,inputs.size,c.mute,if(proxy)StudioProxyPolicy.EDGE else c.edge)?.let{error(it)}
        val duration=inputs.sumOf{it.endMs-it.startMs}.coerceIn(0,600000)
        val dissolve=CrossDissolvePolicy.active(c.visual,inputs.size)
        val budget=(if(proxy)StudioProxyPolicy.minimumFree(duration) else ExportPolicy.minimumFree(duration,c.edge,c.export))*(if(dissolve)2 else 1)
        var success=false
        try{
            withContext(Dispatchers.IO){
                check(folder.isDirectory&&folder.usableSpace>=budget){"Insufficient storage for estimated output and safety reserve. Lower bitrate or resolution."}
                check(!output.exists()||output.delete()){"Could not replace previous output"}
            }
            val assembled=if(dissolve)CrossDissolveEngine.assemble(context,inputs,folder,w,h,c.fill,c.visual.fadeMs,progress) else null
            val pieces=assembled?.segments?:inputs
            val cueLengths=assembled?.cueLengths?:inputs.map{it.endMs-it.startMs}
            var actual:RenderInputs.Probe?=null
            var stats:ExportStats?=null
            renderMovie(context,pieces,output,w,h,c.fill,c.mute,
                videoBitrate=if(proxy)StudioProxyPolicy.BITRATE else null,
                narration=request.voice,mix=StudioAudioMix(c.mix,request.music),visual=c.visual,
                captions=CaptionRender(c.captions,p.scenes.map{it.text}),
                exportSettings=if(proxy)StudioProxyPolicy.profile else c.export,
                onExportStats={if(!proxy)stats=it},timelineLengths=cueLengths,onValidatedProbe={actual=it}
            ){value->progress(if(dissolve)value?.let{50+it/2}else value)}
            val info=checkNotNull(actual){"Output validation missing"}
            val plannedMs=CrossDissolvePolicy.expected(p.scenes.map{it.seconds*1000L},c.visual)
            check(RenderGeometry.durationValid(info.durationMs,plannedMs,p.scenes.size)){
                "Final timeline duration differs: "+info.durationMs+" ms vs "+plannedMs+" ms planned. Review source ranges."
            }
            currentCoroutineContext().ensureActive()
            success=true
            return StudioRenderOutcome(output,info,inputs,cueLengths,stats,plannedMs)
        }finally{
            withContext(NonCancellable+Dispatchers.IO){
                if(!success)output.delete()
                folder.listFiles()?.filter{it.name.startsWith("blend_")&&it.name.endsWith(".mp4")}?.forEach{it.delete()}
            }
        }
    }
}
