package com.techwadh.stockfinderpro.feature.studio

internal enum class ExportCodec(val label:String,val mime:String){
    AVC("H.264 / AVC","video/avc"), HEVC("H.265 / HEVC","video/hevc")
}
internal data class ExportSettings(val codec:ExportCodec=ExportCodec.AVC,val fps:Int=0,val bitrateMbps:Int=0){
    init{require(fps in listOf(0,24,25,30,50,60)&&bitrateMbps in 0..60)}
    val bitrate get()=bitrateMbps.takeIf{it>0}?.times(1_000_000)
}
internal enum class ExportPreset(val label:String,val edge:Int,val settings:ExportSettings){
    COMPATIBLE("Compatible",720,ExportSettings()),
    SOCIAL("Social",1080,ExportSettings(fps=30,bitrateMbps=8)),
    CINEMA("Cinema",1080,ExportSettings(fps=24,bitrateMbps=12)),
    UHD("4K detail",2160,ExportSettings(fps=30,bitrateMbps=35))
}
internal object ExportPolicy {
    const val RESERVE=64L*1024*1024
    fun estimatedBitrate(edge:Int,settings:ExportSettings):Int{
        settings.bitrate?.let{return it}
        val base=when(edge){480->3;720->6;1080->12;2160->40;else->error("Unsupported resolution")}
        return base*1_000_000*(if(settings.fps>=50)2 else 1)
    }
    fun estimatedBytes(durationMs:Long,edge:Int,settings:ExportSettings):Long{
        require(durationMs in 0..600000L)
        // Allow 320 kbps audio and 20% overhead; not a guaranteed size or hard quota.
        return ((estimatedBitrate(edge,settings).toLong()+320_000L)*durationMs/8000L)*12/10
    }
    fun minimumFree(durationMs:Long,edge:Int,settings:ExportSettings)=RESERVE+estimatedBytes(durationMs,edge,settings)
    fun averageFps(frameCount:Int,durationMs:Long):Double? =
        if(frameCount>0&&durationMs>0)frameCount*1000.0/durationMs else null
    fun strict(edge:Int,settings:ExportSettings)=edge==2160||settings!=ExportSettings()
}
internal data class ExportStats(val codec:String,val frames:Int,val averageFps:Double?,val videoBitrate:Int?,val encoder:String?)
