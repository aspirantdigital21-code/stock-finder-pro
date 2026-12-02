package com.techwadh.stockfinderpro.core.search

object PaginationPolicy {
    const val PIXABAY_PAGE_SIZE=20
    fun nextPixabayPage(page:Int,accessible:Int,rawHits:Int):Int? =
        if(page>0 && rawHits>0 && page.toLong()*PIXABAY_PAGE_SIZE<accessible.toLong()) page+1 else null
    fun canLoad(started:Boolean,hasMore:Boolean,visible:Int):Boolean =
        started && hasMore && visible<SearchPolicy.MAX_RESULTS
    fun windowFull(started:Boolean,hasMore:Boolean,visible:Int):Boolean =
        started && hasMore && visible>=SearchPolicy.MAX_RESULTS
}
