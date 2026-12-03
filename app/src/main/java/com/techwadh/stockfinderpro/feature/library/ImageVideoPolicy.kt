package com.techwadh.stockfinderpro.feature.library

import com.techwadh.stockfinderpro.feature.studio.*

internal object ImageVideoPolicy {
    const val MAX_IMAGES=8
    const val MAX_INPUT_BYTES=24L*1024*1024
    const val MAX_INPUT_PIXELS=48_000_000L
    const val MAX_EDGE=2048
    const val MAX_SECONDS=30
    val allowedMime=setOf("image/jpeg","image/png","image/webp")
    fun validInput(width:Int,height:Int,mime:String?)=
        mime in allowedMime&&width in 1..16000&&height in 1..16000&&width.toLong()*height<=MAX_INPUT_PIXELS
    fun sampleSize(width:Int,height:Int):Int {
        require(width>0&&height>0)
        var s=1
        while((maxOf(width,height).toLong()+s-1)/s>MAX_EDGE)s*=2
        return s
    }
    fun durationMs(seconds:List<Int>):Long{
        require(seconds.size in 1..MAX_IMAGES&&seconds.all{it in 1..MAX_SECONDS})
        return seconds.sum()*1000L
    }
    fun profile(fps:Int,edge:Int):ExportSettings{
        require(fps in listOf(24,30)&&edge in listOf(480,720,1080))
        return ExportSettings(fps=fps,bitrateMbps=when(edge){480->2;720->4;else->8})
    }
    fun outputValid(probe:RenderInputs.Probe,width:Int,height:Int,duration:Long)=
        probe.width==width&&probe.height==height&&!probe.audio&&kotlin.math.abs(probe.durationMs-duration)<=250L
}
