package com.techwadh.stockfinderpro.feature.studio

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToLong

/** Local timeline planning. No network calls or transcoding. */
object StudioTimeline {
    const val MAX_START_MS = 86_400_000L
    enum class Status(val label:String) {
        MISSING("No selected clip"), UNKNOWN("Source duration not known"),
        SHORT("Source too short for this range"), READY("Fits source duration")
    }
    data class Entry(val index:Int,val startMs:Long,val endMs:Long,val scene:StudioScene)
    fun entries(p:StudioProject):List<Entry> {
        var offset=0L
        return p.scenes.mapIndexed { i,s ->
            val begin=offset
            offset+=s.seconds.coerceIn(1,300)*1000L
            Entry(i,begin,offset,s)
        }
    }
    fun status(s:StudioScene):Status {
        if(s.image!=null)return if(StudioImagePolicy.valid(s))Status.READY else Status.SHORT
        val c=s.clip ?: return Status.MISSING
        val duration=c.durationMs ?: return Status.UNKNOWN
        return if(s.sourceStartMs<0 || s.sourceStartMs+s.seconds*1000L>duration) Status.SHORT else Status.READY
    }
    fun durationMs(seconds:Double):Long? =
        seconds.takeIf { it.isFinite() && it>0 && it<=MAX_START_MS/1000.0 }?.let{(it*1000).roundToLong().takeIf{ms->ms>0}}
    fun parseStart(input:String):Long? =
        input.trim().toDoubleOrNull()?.takeIf{it.isFinite() && it>=0 && it<=MAX_START_MS/1000.0}?.let{(it*1000).roundToLong()}
    fun seconds(ms:Long):String = String.format(Locale.ROOT,"%.3f",ms/1000.0).trimEnd('0').trimEnd('.')
    fun move(p:StudioProject,index:Int,delta:Int):StudioProject {
        if(delta !in listOf(-1,1))return p
        return reorder(p,index,index+delta)
    }
    fun reorder(p:StudioProject,index:Int,target:Int):StudioProject {
        if(index !in p.scenes.indices||target !in p.scenes.indices||index==target)return p
        val next=p.scenes.toMutableList()
        next.add(target,next.removeAt(index))
        return p.copy(scenes=next)
    }
    private fun stamp(ms:Long):String =
        String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,(ms/60000)%60,(ms/1000)%60,ms%1000)
    fun srt(p:StudioProject):String=buildString {
        entries(p).filter{it.scene.text.isNotBlank()}.forEachIndexed{i,e->
            appendLine(i+1);appendLine(stamp(e.startMs)+" --> "+stamp(e.endMs))
            appendLine(e.scene.text.trim().replace(Regex("[\\r\\n]+")," "));appendLine()
        }
    }
    fun json(p:StudioProject):String=JSONObject().put("format","stockfinder-timeline").put("version",if(StudioImagePolicy.hasImages(p))2 else 1)
        .put("title",p.title).put("timeUnit","milliseconds").put("rendered",false)
        .put("totalMs",entries(p).lastOrNull()?.endMs ?: 0L)
        .put("scenes",JSONArray(entries(p).map{e->
            val s=e.scene
            JSONObject().put("scene",e.index+1).put("timelineInMs",e.startMs).put("timelineOutMs",e.endMs)
                .put("narration",s.text).put("keyword",s.keyword).put("timingStatus",status(s).name)
                .apply{s.image?.let{put("image",StudioImagePolicy.encode(it))}}
                .put("footage",s.clip?.let{c->JSONObject().put("key",c.key).put("title",c.title)
                    .put("provider",c.provider).put("creator",c.creator).put("source",c.source)
                    .put("license",c.license).put("credit",c.credit).put("restrictions",c.restrictions)
                    .put("durationMs",c.durationMs ?: JSONObject.NULL).put("sourceInMs",s.sourceStartMs)
                    .put("sourceOutMs",s.sourceStartMs+e.endMs-e.startMs)} ?: JSONObject.NULL)
        })).toString(2)
}
