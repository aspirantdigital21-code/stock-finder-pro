package com.techwadh.stockfinderpro.feature.urlsearch

internal object HlsExportPolicy{
    const val MAX_DURATION_MS=600_000L
    const val MAX_OUTPUT_BYTES=256L*1024*1024
    const val MAX_TIME_MS=20L*60*1000
    fun eligible(durationMs:Long)=durationMs in 1000L..MAX_DURATION_MS
    fun validOutput(expected:Long,actual:Long,size:Long)=eligible(expected)&&actual>0&&
        kotlin.math.abs(actual-expected)<=750L&&size in 1L..MAX_OUTPUT_BYTES
}
