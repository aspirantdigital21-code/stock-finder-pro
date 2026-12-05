package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.*
import org.junit.Assert.*
import org.junit.Test

class AudioExtractionPolicyTest{
    @Test fun m4aRangeAndMp3Copy(){
        val p=AudioExtractionPolicy
        assertTrue(p.valid(AudioExportFormat.M4A,1000,3000,10000,"audio/opus"))
        assertFalse(p.valid(AudioExportFormat.M4A,0,10000,10000,null))
        assertFalse(p.valid(AudioExportFormat.M4A,0,999,10000,"audio/mp4a-latm"))
        assertTrue(p.valid(AudioExportFormat.MP3,0,10000,10000,"audio/mpeg"))
        assertFalse(p.valid(AudioExportFormat.MP3,1000,10000,10000,"audio/mpeg"))
        assertFalse(p.valid(AudioExportFormat.MP3,0,10000,10000,"audio/mp4a-latm"))
        assertFalse(p.valid(AudioExportFormat.MP3,0,600001,600001,"audio/mpeg"))
    }
    @Test fun actualAudioFormatAndOutputBounds(){
        val p=AudioExtractionPolicy
        assertTrue(p.outputValid(10000,10750,1000,"audio/mp4a-latm",AudioExportFormat.M4A))
        assertFalse(p.outputValid(10000,10751,1000,"audio/mp4a-latm",AudioExportFormat.M4A))
        assertFalse(p.outputValid(10000,10000,1000,"audio/mp4a-latm",AudioExportFormat.MP3))
        assertFalse(p.outputValid(10000,10000,p.MAX_BYTES+1,"audio/mpeg",AudioExportFormat.MP3))
        assertTrue(p.outputValid(10000,10000,1000,"audio/mpeg",AudioExportFormat.MP3))
    }
}
