package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.studio.*
import com.techwadh.stockfinderpro.core.assets.*
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.nio.file.Files
import java.io.File

class MixedTimelineTest{
    private val id="12345678-1234-1234-1234-123456789abc"
    private val image=StudioImageRef(id,"a".repeat(64),"Still")
    private val video=StudioScene("video","ocean",3,StudioClip("WIKIMEDIA:1","Video","Wikimedia Commons","Creator",
        "https://commons.wikimedia.org/wiki/File:Video.webm","CC0","","",durationMs=10000))
    private val still=StudioScene("still","",5,image=image)
    @Test fun projectVersionsAndTiming(){
        val old=StudioProject(title="Video",scenes=listOf(video))
        assertEquals(1,JSONObject(StudioCodec.encode(old)).getInt("version"))
        assertEquals(old,StudioCodec.decode(StudioCodec.encode(old)))
        val mixed=old.copy(scenes=listOf(video,still))
        assertEquals(2,JSONObject(StudioCodec.encode(mixed)).getInt("version"))
        assertEquals(mixed,StudioCodec.decode(StudioCodec.encode(mixed)))
        assertEquals(StudioTimeline.Status.READY,StudioTimeline.status(still))
        assertEquals(8000L,StudioTimeline.entries(mixed).last().endMs)
        assertEquals(still,StudioTimeline.move(mixed,1,-1).scenes.first())
        assertTrue(StudioImagePolicy.references(listOf(mixed),id))
        assertFalse(StudioImagePolicy.references(listOf(old),id))
        assertFalse(StudioImagePolicy.valid(still.copy(seconds=31)))
        assertFalse(StudioImagePolicy.valid(still.copy(sourceStartMs=1)))
        assertFalse(StudioImagePolicy.valid(still.copy(clip=video.clip)))
    }
    @Test fun backupReferenceAndBlockers(){
        val project=StudioProject(title="Image",scenes=listOf(still))
        assertEquals(listOf(project),ProjectBackup.decode(ProjectBackup.encode(listOf(project))))
        assertNull(StudioImagePolicy.blocker(project,VisualEffectSettings(),true))
        assertNotNull(StudioImagePolicy.blocker(project,VisualEffectSettings(),false))
        assertNotNull(StudioImagePolicy.blocker(project,VisualEffectSettings(transition=SceneTransition.DISSOLVE),true))
        try{StudioImageRef("../bad","a".repeat(64),"Still");fail("Invalid identity")}catch(_:IllegalArgumentException){}
        val bad=JSONObject(StudioCodec.encode(project))
        bad.getJSONArray("scenes").getJSONObject(0).put("seconds",31)
        try{StudioCodec.decode(bad.toString());fail("Invalid timing accepted")}catch(_:IllegalArgumentException){}
    }
    @Test fun digestResolutionAndOwnershipGuard(){
        val dir=Files.createTempDirectory("mixed-vault").toFile()
        try{
            val source=File(dir,"normalized.jpg").apply{writeBytes(byteArrayOf(-1,-40,-1,1,2,3))}
            val store=StoredMediaStore(File(dir,"vault"))
            val media=store.insertNormalized(source,"Still",10,10,"")
            assertNotNull(store.verifiedImage(media.id,media.sha256))
            assertNull(store.verifiedImage(media.id,"0".repeat(64)))
            assertFalse(store.remove(media.id){true})
            assertTrue(store.verify(media.id))
            assertTrue(store.remove(media.id){false})
            assertNull(store.verifiedImage(media.id,media.sha256))
        }finally{dir.deleteRecursively()}
    }
}
