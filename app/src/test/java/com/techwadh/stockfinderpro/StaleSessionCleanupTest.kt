package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.media.StaleSessionCleanup as C
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File

class StaleSessionCleanupTest {
    @get:Rule val temp=TemporaryFolder()
    private val id="12345678-1234-1234-1234-123456789abc"
    private val now=1700000000000L
    @Test fun strictNamesAndAge(){
        assertTrue(C.eligible("render_"+id,now-C.MIN_AGE_MS,now))
        assertFalse(C.eligible("render_"+id,now-C.MIN_AGE_MS+1,now))
        assertFalse(C.eligible("voice_"+id,now+1,now))
        assertFalse(C.eligible("music_"+id,0,now))
        assertFalse(C.eligible("render_backup",now-C.MIN_AGE_MS,now))
        assertFalse(C.eligible("pixabay_search_v1",now-C.MIN_AGE_MS,now))
    }
    @Test fun removesOnlyFullyStaleSessions(){
        val root=temp.newFolder("cache")
        val old=File(root,"render_"+id).apply{mkdir()}
        val fresh=File(root,"voice_"+id).apply{mkdir()}
        val mixed=File(root,"music_"+id).apply{mkdir()}
        val unknown=File(root,"downloads").apply{mkdir()}
        val t=now-C.MIN_AGE_MS-10000
        val a=File(old,"part.mp4").apply{writeText("old");assertTrue(setLastModified(t))}
        val b=File(mixed,"new.m4a").apply{writeText("new");assertTrue(setLastModified(now))}
        assertTrue(old.setLastModified(t))
        assertTrue(mixed.setLastModified(t))
        assertTrue(fresh.setLastModified(now))
        assertTrue(unknown.setLastModified(t))
        assertEquals(1,C.clean(root,now))
        assertFalse(old.exists());assertFalse(a.exists())
        assertTrue(fresh.exists());assertTrue(b.exists());assertTrue(unknown.exists())
    }
}
