package com.techwadh.stockfinderpro.core.transfer

/** Limit expensive free-space stat calls while retaining a conservative write reserve. */
internal object TransferIoPolicy {
    const val CHECK_INTERVAL=1024L*1024
    fun shouldCheck(done:Long,lastChecked:Long)=done>=lastChecked&&done-lastChecked>=CHECK_INTERVAL
    fun requiredSpace(reserve:Long)=reserve+CHECK_INTERVAL
}
