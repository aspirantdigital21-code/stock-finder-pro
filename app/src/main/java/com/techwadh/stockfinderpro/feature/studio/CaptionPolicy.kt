package com.techwadh.stockfinderpro.feature.studio

import java.text.BreakIterator
import java.util.Locale

enum class CaptionPosition(val label:String){ BOTTOM("Bottom"), CENTER("Center"), TOP("Top") }
enum class CaptionFont(val label:String){ SANS("Sans"), SERIF("Serif"), MONO("Mono") }
enum class CaptionColor(val label:String){ WHITE("White"), YELLOW("Yellow"), BLACK("Black") }
data class CaptionStyle(val position:CaptionPosition=CaptionPosition.BOTTOM,
    val font:CaptionFont=CaptionFont.SANS,val color:CaptionColor=CaptionColor.WHITE,
    val sizePercent:Int=5,val bold:Boolean=true,val background:Boolean=true){
    init{require(sizePercent in 3..8)}
}
data class CaptionSettings(val enabled:Boolean=false,val style:CaptionStyle=CaptionStyle(),
    val title:String="",val titleSeconds:Int=3){
    init{require(title.length<=100&&titleSeconds in 1..10)}
    val active get()=enabled||title.isNotBlank()
}
internal data class CaptionCue(val startMs:Long,val endMs:Long,val text:String)
internal data class CaptionRender(val settings:CaptionSettings,val texts:List<String>)

internal object CaptionPolicy {
    // Prefer whitespace breaks, preserve Unicode character boundaries for long tokens.
    fun chunks(raw:String,limit:Int=72):List<String>{
        require(limit in 16..100)
        val normalized=raw.trim().replace(Regex("\\s+")," ")
        if(normalized.isEmpty())return emptyList()
        val boundaries=BreakIterator.getCharacterInstance(Locale.ROOT).apply{setText(normalized)}
        val out=mutableListOf<String>()
        var start=0
        while(start<normalized.length){
            var end=start
            var count=0
            while(count<limit){
                val next=boundaries.following(end)
                if(next==BreakIterator.DONE)break
                end=next;count++
            }
            if(end==start)end=normalized.length
            if(end<normalized.length){
                val space=normalized.lastIndexOf(' ',end-1)
                if(space>start&&space-start>=limit/2)end=space
            }
            val part=normalized.substring(start,end).trim()
            if(part.isNotEmpty())out+=part
            start=end
            while(start<normalized.length&&normalized[start]==' ')start++
        }
        return out
    }
    fun cues(texts:List<String>,lengths:List<Long>):List<CaptionCue>{
        require(texts.size==lengths.size&&lengths.all{it in 1..600000L})
        var offset=0L
        return buildList{
            texts.forEachIndexed{i,text->
                val duration=lengths[i]
                val parts=chunks(text)
                require(parts.size.toLong()<=duration){"Too much caption text for scene"}
                parts.forEachIndexed{j,part->
                    val begin=offset+duration*j/parts.size
                    val end=offset+duration*(j+1)/parts.size
                    add(CaptionCue(begin,end,part))
                }
                offset+=duration
            }
        }
    }
    /** Cues are ordered, non-overlapping output of cues(); gaps remain blank. */
    fun textAt(cues:List<CaptionCue>,timeUs:Long):String {
        if(timeUs<0)return ""
        var lo=0;var hi=cues.lastIndex
        while(lo<=hi){
            val mid=lo+(hi-lo)/2
            val cue=cues[mid]
            when{
                timeUs<cue.startMs*1000L->hi=mid-1
                timeUs>=cue.endMs*1000L->lo=mid+1
                else->return cue.text
            }
        }
        return ""
    }
    private fun stamp(ms:Long)=String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,(ms/60000)%60,(ms/1000)%60,ms%1000)
    fun srt(cues:List<CaptionCue>):String=buildString{
        cues.forEachIndexed{i,c->appendLine(i+1);appendLine(stamp(c.startMs)+" --> "+stamp(c.endMs));appendLine(c.text);appendLine()}
    }
}
