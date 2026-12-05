package com.techwadh.stockfinderpro.feature.urlsearch

internal object HlsExportPolicy{
    const val MAX_DURATION_MS=600_000L
    const val MAX_OUTPUT_BYTES=256L*1024*1024
    const val MAX_TIME_MS=20L*60*1000
    fun eligible(durationMs:Long)=durationMs in 1000L..MAX_DURATION_MS
    fun validOutput(expected:Long,actual:Long,size:Long)=eligible(expected)&&actual>0&&
        kotlin.math.abs(actual-expected)<=750L&&size in 1L..MAX_OUTPUT_BYTES
}

/** A user-selected contiguous interval, never a playlist rewrite. */
internal data class HlsClipRange(val startMs:Long,val endMs:Long){val durationMs get()=endMs-startMs}
internal object HlsRangePolicy{
    const val MAX_READ_BYTES=128L*1024*1024
    const val MAX_DURATION_MS=300_000L
    fun eligible(duration:Long,distinctRoutes:Int)=duration>1000L&&duration<=HlsVodPolicy.MAX_DURATION_MS&&distinctRoutes>=2
    fun valid(start:Long?,end:Long?,duration:Long,distinctRoutes:Int)=eligible(duration,distinctRoutes)&&
        start!=null&&end!=null&&start>=0&&end<=duration&&end>start&&end-start in 1000L..MAX_DURATION_MS&&end-start<duration
    fun timelineMatches(declared:Long,reported:Long)=reported>0&&kotlin.math.abs(declared-reported)<=750L
    fun partialRouteCoverage(total:Int,requested:Int)=total>=2&&requested in 1 until total
}
