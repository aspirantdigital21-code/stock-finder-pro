package com.techwadh.stockfinderpro.feature.urlsearch

internal data class UrlPreparedRange(val startMs:Long,val endMs:Long,val readBytes:Long)
internal object UrlRemoteRangePolicy{
    const val MAX_READ=128L*1024*1024
    const val MAX_LENGTH_MS=300_000L
    fun budget(sourceBytes:Long)=minOf(MAX_READ,(sourceBytes-1).coerceAtLeast(0))
    fun valid(start:Long?,end:Long?,duration:Long)=start!=null&&end!=null&&duration in 1000L..86_400_000L&&
        start>=0&&end<=duration&&end>start&&end-start in 1000L..MAX_LENGTH_MS
    /** A nonzero seek must return the requested range; initial sequential reads stay bounded. */
    fun responseValid(request:String?,status:Int,length:Long,contentRange:String?,total:Long):Boolean{
        if(total<=0||length !in 1..total)return false
        val req=request?.let{Regex("bytes=([0-9]{1,12})-([0-9]{0,12})").matchEntire(it)?:return false}
        val start=req?.groupValues?.get(1)?.toLongOrNull()?:0L
        val end=req?.groupValues?.get(2)?.toLongOrNull()
        if(start>=total||end!=null&&end<start)return false
        if(status==200)return start==0L&&end==null&&length==total&&contentRange==null
        if(status!=206||req==null)return false
        val actual=Regex("bytes ([0-9]{1,12})-([0-9]{1,12})/([0-9]{1,12})").matchEntire(contentRange.orEmpty())?:return false
        val a=actual.groupValues[1].toLongOrNull()?:return false
        val b=actual.groupValues[2].toLongOrNull()?:return false
        val t=actual.groupValues[3].toLongOrNull()?:return false
        return t==total&&a==start&&b in a until total&&b-a+1==length&&(end==null||b<=end)
    }
}
