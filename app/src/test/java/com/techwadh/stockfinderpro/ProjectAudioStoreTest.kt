package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID

class ProjectAudioStoreTest{
    @get:Rule val temp=TemporaryFolder()
    private fun id()=UUID.randomUUID().toString()
    private fun asset(name:String):NarrationAsset {
        val file=temp.newFile().apply{writeText(name)}
        return NarrationAsset(file,name,3000,false)
    }
    @Test fun persistsAndSharedReferencesAreIndependent(){
        val root=temp.newFolder()
        val a=id();val b=id();val voice=ProjectAudioTrack.VOICE
        val store=ProjectAudioStore(root)
        val first=store.attach(a,voice,asset("first"))
        assertEquals(first,ProjectAudioStore(root).load(a,voice))
        store.duplicate(a,b)
        assertEquals(first,store.load(b,voice))
        val second=store.attach(a,voice,asset("second"))
        assertEquals(first,store.load(b,voice))
        assertTrue(first.file.exists())
        store.deleteProject(a)
        assertFalse(second.file.exists())
        assertTrue(first.file.exists())
        store.remove(b,voice)
        assertFalse(first.file.exists())
        assertNull(store.load(b,voice))
    }
    @Test fun failedReplacementKeepsExisting(){
        val store=ProjectAudioStore(temp.newFolder());val a=id();val track=ProjectAudioTrack.MUSIC
        val first=store.attach(a,track,asset("first"))
        assertThrows(IllegalStateException::class.java){store.attach(a,track,asset("other")){error("cancel")}}
        assertEquals(first,store.load(a,track))
        assertTrue(first.file.exists())
    }
    @Test fun missingAndInvalidReferencesFailSafely(){
        val store=ProjectAudioStore(temp.newFolder());val a=id();val track=ProjectAudioTrack.VOICE
        val first=store.attach(a,track,asset("first"))
        assertTrue(first.file.delete())
        assertThrows(IllegalStateException::class.java){store.load(a,track)}
        store.remove(a,track)
        assertNull(store.load(a,track))
        assertThrows(IllegalArgumentException::class.java){store.load("../outside",track)}
    }
}
