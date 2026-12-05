package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.junit.Assert.*
import org.junit.Test

class LocalConversionPolicyTest{
    private fun ebml(type:String):ByteArray{
        val bytes=type.toByteArray(Charsets.US_ASCII)
        return byteArrayOf(0x1a,0x45,0xdf.toByte(),0xa3.toByte(),(0x80+3+bytes.size).toByte(),0x42,0x82.toByte(),(0x80+bytes.size).toByte())+bytes
    }
    @Test fun actualContainerHeaders(){
        val p=LocalConversionPolicy
        assertEquals(ConversionContainer.WEBM,p.container(ebml("webm")))
        assertEquals(ConversionContainer.MKV,p.container(ebml("matroska")))
        val ts=ByteArray(188*5).apply{for(i in 0..4)this[i*188]=0x47}
        assertEquals(ConversionContainer.TS,p.container(ts))
        ts[188]=0
        assertNull(p.container(ts))
        assertNull(p.container(ebml("other")))
        assertNull(p.container(ebml("webm").copyOf(7)))
        assertNull(p.container("video.webm".toByteArray()))
    }
    @Test fun limitsAndActualTrackValidation(){
        val p=LocalConversionPolicy
        assertTrue(p.eligible(p.MAX_INPUT,600000,4096,2160))
        assertFalse(p.eligible(p.MAX_INPUT+1,600000,4096,2160))
        assertFalse(p.eligible(100,600001,1280,720))
        assertTrue(p.sourceTracks(listOf("video/x-vnd.on2.vp9"),listOf("audio/opus")))
        assertTrue(p.sourceTracks(listOf("video/avc"),emptyList()))
        assertFalse(p.sourceTracks(listOf("video/avc","video/hevc"),emptyList()))
        assertFalse(p.sourceTracks(listOf("video/avc"),listOf("audio/opus","audio/mpeg")))
        assertTrue(p.outputTracks(listOf("video/avc"),listOf("audio/mp4a-latm"),true))
        assertFalse(p.outputTracks(listOf("video/avc"),listOf("audio/opus"),true))
        assertFalse(p.outputTracks(listOf("video/avc"),emptyList(),true))
        assertTrue(p.outputValid(10000,10750,1))
        assertFalse(p.outputValid(10000,10751,1))
        assertFalse(p.outputValid(10000,10000,p.MAX_OUTPUT+1))
    }
}
