package com.techwadh.stockfinderpro.core.search

/** No artificial entry or aggregate-size ceiling. Expiry and available disk space bound storage. */
internal object PixabayCachePolicy {
    const val RESPONSE_RESERVE=1024L*1024
    const val FREE_RESERVE=16L*1024*1024
    fun canStore(free:Long):Boolean = free>=FREE_RESERVE+RESPONSE_RESERVE
}
