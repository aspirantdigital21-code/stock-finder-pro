package com.techwadh.stockfinderpro.feature.explore

object RecentSearches {
    fun add(existing:List<String>,query:String):List<String> {
        val clean=query.trim().take(100)
        if(clean.isBlank()) return existing.take(5)
        return (listOf(clean)+existing.filterNot{it.equals(clean,true)}).take(5)
    }
}
