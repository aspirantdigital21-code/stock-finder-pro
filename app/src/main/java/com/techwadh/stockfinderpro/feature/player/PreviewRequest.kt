package com.techwadh.stockfinderpro.feature.player
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.Rendition
import java.io.File
data class PreviewRequest(val clip:Footage,val localFile:File?=null,val onDownload:((Rendition)->Unit)?=null,val trim:TrimRequest?=null)

/** Source time is milliseconds; existing storyboard lengths remain integer seconds. */
data class TrimRequest(val startMs:Long,val seconds:Int,val apply:(Long,Int,Long)->Unit)

object TrimPolicy {
    fun endSeconds(start:Long,out:Long,duration:Long):Int? {
        if(start<0||out<=start||out>duration||duration-start<1000)return null
        val requested=((out-start+500)/1000).coerceAtMost((duration-start)/1000)
        return requested.takeIf{it in 1..300}?.toInt()
    }
    fun valid(start:Long,seconds:Int,duration:Long)=duration>0&&start in 0..86_400_000L&&seconds in 1..300&&start+seconds*1000L<=duration
}
