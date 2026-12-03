package com.techwadh.stockfinderpro.feature.studio

/** Adjacent moving clips overlap. Keep a positive body in every scene. */
internal object CrossDissolvePolicy {
    const val MAX_EDGE=1080
    data class Plan(val lengths:List<Long>,val overlaps:List<Long>,val bodies:List<Long>){
        val totalMs get()=bodies.sum()+overlaps.sum()
        fun cueLengths(actualOverlaps:List<Long> = overlaps):List<Long>{
            require(actualOverlaps.size==overlaps.size&&actualOverlaps.indices.all{actualOverlaps[it] in 1..overlaps[it]})
            return bodies.mapIndexed{i,body->
                val before=actualOverlaps.getOrNull(i-1)?:0L
                val after=actualOverlaps.getOrNull(i)?:0L
                body+(before-before/2)+after/2
            }
        }
    }
    fun plan(lengths:List<Long>,requested:Long):Plan {
        require(lengths.isNotEmpty()&&lengths.all{it>0}&&requested in 100L..2000L)
        val overlaps=lengths.zipWithNext{a,b->minOf(requested,a/3,b/3)}
        require(overlaps.all{it>=100}){"Scenes too short for cross-dissolve"}
        val bodies=lengths.mapIndexed{i,d->d-(overlaps.getOrNull(i-1)?:0L)-(overlaps.getOrNull(i)?:0L)}
        return Plan(lengths,overlaps,bodies)
    }
    fun active(visual:VisualEffectSettings,count:Int)=visual.transition==SceneTransition.DISSOLVE&&count>1
    fun blocker(visual:VisualEffectSettings,count:Int,mute:Boolean,edge:Int):String? =
        if(!active(visual,count))null else when{
            !mute->"Cross-dissolve requires muted original footage audio. Voiceover and music are supported."
            edge>MAX_EDGE->"Cross-dissolve currently supports up to 1080p. Choose a lower resolution or Cut."
            else->null
        }
    fun outgoingAlpha(timeUs:Long,durationMs:Long):Float{
        require(durationMs>0)
        return (1.0-timeUs.toDouble()/(durationMs*1000.0)).coerceIn(0.0,1.0).toFloat()
    }
    fun expected(lengths:List<Long>,visual:VisualEffectSettings):Long =
        if(active(visual,lengths.size))plan(lengths,visual.fadeMs).totalMs else lengths.sum()
}
