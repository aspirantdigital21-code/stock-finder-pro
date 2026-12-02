package com.techwadh.stockfinderpro.feature.studio

internal data class TrackLevel(val percent:Int=100,val fadeInMs:Long=0,val fadeOutMs:Long=0){
    init{require(percent in 0..100&&fadeInMs in 0..5000&&fadeOutMs in 0..5000)}
}
internal data class MixLevels(val source:TrackLevel=TrackLevel(),val voice:TrackLevel=TrackLevel(),
    val music:TrackLevel=TrackLevel(25,500,500),val loopMusic:Boolean=false)
internal data class StudioAudioMix(val levels:MixLevels,val music:NarrationAsset?=null)
internal object AudioMixPolicy {
    /** Conservative headroom: the combined maximum gains never exceed unity. */
    fun headroom(vararg activePercent:Int):Float {
        require(activePercent.all{it in 0..100})
        return 100f/maxOf(100,activePercent.sum())
    }
    fun envelope(positionMs:Double,durationMs:Long,fadeInMs:Long,fadeOutMs:Long):Float {
        require(durationMs>0)
        val a=if(fadeInMs==0L)1.0 else (positionMs/fadeInMs).coerceIn(0.0,1.0)
        val b=if(fadeOutMs==0L)1.0 else ((durationMs-positionMs)/fadeOutMs).coerceIn(0.0,1.0)
        return minOf(a,b).toFloat()
    }
    fun sample(value:Short,gain:Float):Short=(value*gain).toInt().coerceIn(-32768,32767).toShort()
}
