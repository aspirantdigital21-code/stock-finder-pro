package com.techwadh.stockfinderpro.core.search

/** Never evict fresh responses just to admit a new request. Reserve room for one maximum response. */
internal object PixabayCachePolicy {
    const val MAX_ENTRIES=2048
    const val MAX_TOTAL_BYTES=256L*1024*1024
    const val RESPONSE_RESERVE=1024L*1024
    const val FREE_RESERVE=32L*1024*1024
    fun canStore(entries:Int,bytes:Long,free:Long):Boolean =
        entries in 0 until MAX_ENTRIES && bytes in 0..(MAX_TOTAL_BYTES-RESPONSE_RESERVE) &&
            free>=FREE_RESERVE+RESPONSE_RESERVE
}
