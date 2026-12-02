package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class ProjectBackupTest {
    @Test fun roundTripPreservesScriptAndTiming(){
        val p=StudioProject(title="Test",script="A scene",scenes=listOf(StudioScene("A scene","forest",4,sourceStartMs=1000)))
        assertEquals(listOf(p),ProjectBackup.decode(ProjectBackup.encode(listOf(p))))
    }
    @Test fun unsafeReferenceRejected(){
        val clip=StudioClip("PIXABAY:123","x","Pixabay","x","https://example.com/x","license","","")
        val p=StudioProject(title="x",scenes=listOf(StudioScene("x","x",3,clip)))
        assertThrows(IllegalArgumentException::class.java){ProjectBackup.decode(ProjectBackup.encode(listOf(p)))}
    }
    @Test fun invalidEnvelopeRejected(){
        assertThrows(Exception::class.java){ProjectBackup.decode("""{"format":"unknown","version":1,"projects":[]}""")}
    }
}
