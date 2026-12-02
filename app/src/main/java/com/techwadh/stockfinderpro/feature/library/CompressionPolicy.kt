package com.techwadh.stockfinderpro.feature.library

/** Targets, not promises of final file size. Auto keeps the legacy encoder behavior. */
internal object CompressionPolicy {
    enum class Mode(val label:String) { AUTO("Auto"), SMALL("Small"), BALANCED("Balanced"), HIGH("High"), CUSTOM("Custom") }
    fun bitrate(mode:Mode,edge:Int,customKbps:String):Int? {
        if(edge !in listOf(480,720,1080)) return null
        val rates=when(edge){480->listOf(800,1500,2500);720->listOf(1500,2500,5000);else->listOf(3000,5000,9000)}
        return when(mode){
            Mode.AUTO->null
            Mode.SMALL->rates[0]*1000
            Mode.BALANCED->rates[1]*1000
            Mode.HIGH->rates[2]*1000
            Mode.CUSTOM->customKbps.trim().takeIf{it.matches(Regex("[0-9]{3,5}"))}?.toIntOrNull()?.takeIf{it in 250..20000}?.times(1000)
        }
    }
    fun estimateBytes(videoBps:Int,durationMs:Long,audio:Boolean):Long {
        require(videoBps in 250_000..20_000_000 && durationMs in 0L..600_000L)
        val payload=(videoBps.toLong()+if(audio)128_000L else 0L)*durationMs/8000L
        return if(durationMs==0L)0L else payload+payload/50+64*1024L
    }
    fun requiredFreeBytes(estimate:Long?):Long = maxOf(64L*1024*1024,(estimate?:0L)*2+16L*1024*1024)
    fun averageBitrate(bytes:Long,durationMs:Long):Long =
        if(bytes<=0||durationMs<=0)0L else (bytes.toDouble()*8000.0/durationMs).toLong()
}
