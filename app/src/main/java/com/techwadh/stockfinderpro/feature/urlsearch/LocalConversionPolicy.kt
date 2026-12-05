package com.techwadh.stockfinderpro.feature.urlsearch

internal enum class ConversionContainer(val extension:String,val label:String){
    WEBM("webm","WebM"), MKV("mkv","Matroska"), TS("ts","MPEG-TS")
}
internal object LocalConversionPolicy{
    const val MAX_INPUT=256L*1024*1024
    const val MAX_OUTPUT=256L*1024*1024
    const val MAX_DURATION_MS=600_000L
    const val MAX_EDGE=4096
    const val HEADER_BYTES=4096
    const val MAX_TIME_MS=20L*60*1000
    private fun b(data:ByteArray,i:Int)=data[i].toInt() and 255
    private fun vint(data:ByteArray,offset:Int,stripMarker:Boolean,maxWidth:Int):Pair<Long,Int>?{
        if(offset !in data.indices)return null
        val first=b(data,offset)
        var mask=128;var length=1
        while(mask>0&&first and mask==0){mask=mask shr 1;length++}
        if(mask==0||length>maxWidth||offset+length>data.size)return null
        var value=(if(stripMarker)first and (mask-1) else first).toLong()
        for(i in 1 until length)value=(value shl 8) or b(data,offset+i).toLong()
        if(stripMarker&&value==((1L shl (7*length))-1))return null
        return value to length
    }
    fun container(header:ByteArray):ConversionContainer?{
        if(header.size>=4&&b(header,0)==0x1a&&b(header,1)==0x45&&b(header,2)==0xdf&&b(header,3)==0xa3){
            val (size,width)=vint(header,4,true,4)?:return null
            if(size !in 1..HEADER_BYTES.toLong())return null
            var pos=4+width
            val end=pos+size.toInt()
            if(end>header.size)return null
            var type:ConversionContainer?=null
            while(pos<end){
                val (id,idWidth)=vint(header,pos,false,4)?:return null
                pos+=idWidth
                val (length,lenWidth)=vint(header,pos,true,4)?:return null
                pos+=lenWidth
                if(length>end-pos||length<0)return null
                if(id==0x4282L){
                    if(type!=null)return null
                    type=when(String(header,pos,length.toInt(),Charsets.US_ASCII)){
                        "webm"->ConversionContainer.WEBM
                        "matroska"->ConversionContainer.MKV
                        else->return null
                    }
                }
                pos+=length.toInt()
            }
            return type
        }
        if(header.size>=188*5&&(0..4).all{b(header,it*188)==0x47})return ConversionContainer.TS
        return null
    }
    fun eligible(bytes:Long,duration:Long,width:Int,height:Int)=bytes in 1..MAX_INPUT&&duration in 1000..MAX_DURATION_MS&&width in 2..MAX_EDGE&&height in 2..MAX_EDGE
    fun sourceTracks(video:List<String>,audio:List<String>)=video.size==1&&video.single() in setOf("video/avc","video/hevc","video/x-vnd.on2.vp8","video/x-vnd.on2.vp9","video/av01")&&audio.size<=1&&audio.all{it in setOf("audio/mp4a-latm","audio/opus","audio/vorbis","audio/mpeg")}
    fun outputTracks(video:List<String>,audio:List<String>,expectAudio:Boolean)=video==listOf("video/avc")&&audio==if(expectAudio)listOf("audio/mp4a-latm") else emptyList<String>()
    fun outputValid(expected:Long,actual:Long,bytes:Long)=expected in 1000..MAX_DURATION_MS&&actual>0&&kotlin.math.abs(expected-actual)<=750L&&bytes in 1..MAX_OUTPUT
}
