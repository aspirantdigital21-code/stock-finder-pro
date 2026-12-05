package com.techwadh.stockfinderpro.feature.library

/** Integer-percent presets keep UI, storage estimates and output duration in agreement. */
internal object SpeedExportPolicy{
    val presets=listOf(25,50,75,100,125,150,200,300,400)
    const val NORMAL=100
    fun durationMs(sourceMs:Long,percent:Int):Long?{
        if(sourceMs !in 1000L..LocalEditPolicy.MAX_LENGTH_MS||percent !in presets)return null
        return (sourceMs*100L+percent/2)/percent
    }
    fun valid(sourceMs:Long,percent:Int)=durationMs(sourceMs,percent)?.let{it in 1000L..LocalEditPolicy.MAX_LENGTH_MS}==true
    fun label(percent:Int)=java.math.BigDecimal.valueOf(percent.toLong(),2).stripTrailingZeros().toPlainString()+"×"
}
