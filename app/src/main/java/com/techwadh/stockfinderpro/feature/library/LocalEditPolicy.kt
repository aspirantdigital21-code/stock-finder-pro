package com.techwadh.stockfinderpro.feature.library

internal object LocalEditPolicy {
    const val MAX_LENGTH_MS = 600_000L
    fun parseSeconds(value: String): Long? {
        val clean = value.trim()
        if (!Regex("[0-9]{1,8}(\\.[0-9]{1,3})?").matches(clean)) return null
        return runCatching { java.math.BigDecimal(clean).movePointRight(3).longValueExact() }.getOrNull()
    }
    fun seconds(ms: Long): String = java.math.BigDecimal.valueOf(ms, 3).stripTrailingZeros().toPlainString()
    fun valid(start: Long?, end: Long?, duration: Long): Boolean =
        start != null && end != null && start >= 0 && end <= duration &&
            end > start && end - start in 1000L..MAX_LENGTH_MS
}
