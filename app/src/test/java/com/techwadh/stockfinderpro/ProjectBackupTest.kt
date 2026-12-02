package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import org.junit.Assert.*
import org.junit.Test

class ProjectBackupTest {
    @Test fun roundTripPreservesScriptAndTiming(){
        val p=StudioProject(title="Test",script="A scene",scenes=listOf(StudioScene("A scene","forest",4,sourceStartMs=1000)))
        assertEquals(listOf(p),ProjectBackup.decode(ProjectBackup.encode(listOf(p))))
    }
    @Test fun selectedMediaAndTimelineSurviveBackup(){
        val a=StudioClip("WIKIMEDIA:7","Forest","Wikimedia Commons","Creator","https://commons.wikimedia.org/wiki/File:Test.webm","CC BY 4.0","credit","review","https://thumb.wikimedia.org/a.jpg",12000)
        val b=StudioClip("PIXABAY:123","Waves","Pixabay","Creator","https://pixabay.com/videos/waves-123/","Pixabay Content License","credit","review",null,18000)
        val p=StudioProject(title="Two clips",script="Forest. Waves.",scenes=listOf(StudioScene("Forest","forest",4,a,1000),StudioScene("Waves","waves",5,b,2000)))
        val restored=ProjectBackup.decode(ProjectBackup.encode(listOf(p))).single()
        assertEquals(p,restored)
        assertEquals(StudioTimeline.json(p),StudioTimeline.json(restored))
        assertEquals(StudioTimeline.srt(p),StudioTimeline.srt(restored))
        assertTrue(restored.scenes.all{StudioTimeline.status(it)==StudioTimeline.Status.READY})
    }
    @Test fun backupCapacityIsBounded(){
        val p=StudioProject(title="Project")
        assertEquals(50,ProjectBackup.decode(ProjectBackup.encode(List(50){p})).size)
        assertThrows(IllegalArgumentException::class.java){ProjectBackup.encode(List(51){p})}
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
