package com.techwadh.stockfinderpro.feature.studio

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File

/** Device-advertised capabilities are a preflight, not proof that GPU/encoder export will succeed. */
internal object EncoderCapabilities {
    data class Check(val names:List<String>,val error:String?=null){
        val supported get()=names.isNotEmpty()
    }
    fun check(width:Int,height:Int,settings:ExportSettings):Check{
        return try{
            val names=MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter{it.isEncoder}.mapNotNull{info->
                runCatching{
                    val mime=info.supportedTypes.firstOrNull{it.equals(settings.codec.mime,true)}?:return@runCatching null
                    val caps=info.getCapabilitiesForType(mime)
                    val video=caps.videoCapabilities?:return@runCatching null
                    if(MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface !in caps.colorFormats)return@runCatching null
                    if(!video.isSizeSupported(width,height))return@runCatching null
                    if(settings.fps>0&&!video.areSizeAndRateSupported(width,height,settings.fps.toDouble()))return@runCatching null
                    if(settings.bitrate?.let{!video.bitrateRange.contains(it)}==true)return@runCatching null
                    info.name
                }.getOrNull()
            }.distinct()
            Check(names,if(names.isEmpty())"No surface encoder advertises this codec, size, FPS cap and bitrate combination." else null)
        }catch(_:Exception){Check(emptyList(),"Could not inspect device encoders. Try compatible settings.")}
    }
    fun videoMime(file:File):String{
        val extractor=MediaExtractor()
        try{
            extractor.setDataSource(file.absolutePath)
            for(i in 0 until extractor.trackCount){
                val mime=extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)
                if(mime?.startsWith("video/")==true)return mime
            }
            error("Output video track missing")
        }finally{extractor.release()}
    }
}
