package com.techwadh.stockfinderpro.feature.studio

internal object NarrationPolicy {
    const val MAX_BYTES=128L*1024*1024
    const val FREE_RESERVE=64L*1024*1024
    const val MAX_MS=600_000L
    fun validDuration(ms:Long)=ms in 250L..MAX_MS
    fun endMs(audioMs:Long,videoMs:Long):Long {
        require(validDuration(audioMs)&&videoMs in 1..MAX_MS)
        return minOf(audioMs,videoMs)
    }
    fun difference(audioMs:Long,videoMs:Long)=audioMs-videoMs
    fun validCopy(bytes:Long,free:Long)=bytes in 1..MAX_BYTES&&free>=FREE_RESERVE
}
