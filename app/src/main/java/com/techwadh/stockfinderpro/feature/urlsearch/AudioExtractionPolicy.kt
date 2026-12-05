package com.techwadh.stockfinderpro.feature.urlsearch

import com.techwadh.stockfinderpro.feature.library.LocalEditPolicy

internal enum class AudioExportFormat(val label:String,val extension:String,val mime:String,val trackMime:String){
    M4A("M4A · AAC","m4a","audio/mp4","audio/mp4a-latm"),
    MP3("MP3 · original track","mp3","audio/mpeg","audio/mpeg")
}
internal object AudioExtractionPolicy{
    const val MAX_BYTES=64L*1024*1024
    const val MAX_TIME=300_000L
    fun valid(format:AudioExportFormat,start:Long?,end:Long?,duration:Long,trackMime:String?):Boolean{
        if(trackMime.isNullOrBlank()||!trackMime.startsWith("audio/")||!LocalEditPolicy.valid(start,end,duration))return false
        return format==AudioExportFormat.M4A||trackMime==format.trackMime&&start==0L&&end==duration
    }
    fun outputValid(expected:Long,actual:Long,bytes:Long,trackMime:String,format:AudioExportFormat)=
        expected in 1000L..LocalEditPolicy.MAX_LENGTH_MS&&actual>0&&kotlin.math.abs(expected-actual)<=750L&&bytes in 1..MAX_BYTES&&trackMime==format.trackMime
}
