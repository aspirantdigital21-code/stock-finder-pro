package com.techwadh.stockfinderpro.feature.studio

/** Internal review profile only; never modifies the final export profile. */
internal object StudioProxyPolicy {
    const val EDGE=480
    const val BITRATE=2_000_000
    val profile=ExportSettings()
    fun size(ratio:String)=RenderGeometry.size(EDGE,ratio)
    fun minimumFree(durationMs:Long)=ExportPolicy.minimumFree(durationMs,EDGE,ExportSettings(bitrateMbps=2))
    fun canGenerate(ready:Int,count:Int,approved:Boolean,missingAudio:Boolean,busy:Boolean,allSelected:Boolean)=
        count>0&&ready==count&&approved&&!missingAudio&&!busy&&allSelected
}
