package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CancellationException

class MediaIngestionTest{
    private fun <T> workspace(block:(File)->T):T{
        val folder=Files.createTempDirectory("vault-test").toFile()
        try{return block(folder)}finally{folder.deleteRecursively()}
    }
    private fun fixture(dir:File)=File(dir,"normalized.jpg").apply{writeBytes(byteArrayOf(-1,-40,-1,1,2,3,4))}
    @Test fun persistVerifyTamperAndRemove()=workspace{dir->
        val source=fixture(dir)
        val root=File(dir,"vault")
        val record=StoredMediaStore(root).insertNormalized(source,"Photo",10,20,"Creator")
        val reopened=StoredMediaStore(root)
        assertEquals(listOf(record),reopened.snapshot().items)
        assertEquals("LOCAL",record.identity.providerId)
        assertTrue(reopened.verify(record.id))
        val blob=File(File(root,record.id),"media.jpg")
        blob.writeBytes(byteArrayOf(-1,-40,-1,1,2,3,5))
        assertFalse(reopened.verify(record.id))
        assertTrue(reopened.remove(record.id))
        assertTrue(reopened.snapshot().items.isEmpty())
        assertTrue(source.exists())
    }
    @Test fun cancellationAndInvalidInputDoNotPublish()=workspace{dir->
        val root=File(dir,"vault");val store=StoredMediaStore(root);val source=fixture(dir)
        try{store.insertNormalized(source,"Photo",10,10,""){throw CancellationException()};fail("Cancellation swallowed")}
        catch(_:CancellationException){}
        assertTrue(store.snapshot().items.isEmpty())
        assertTrue(root.listFiles()!!.isEmpty())
        source.writeText("not a jpeg")
        try{store.insertNormalized(source,"Photo",10,10,"");fail("Invalid JPEG accepted")}
        catch(_:IllegalArgumentException){}
        assertTrue(store.snapshot().items.isEmpty())
    }
    @Test fun codecAndUnknownDirectoriesFailClosed()=workspace{dir->
        val root=File(dir,"vault");val store=StoredMediaStore(root)
        val record=store.insertNormalized(fixture(dir),"Photo",10,10,"")
        assertEquals(record,StoredMediaCodec.decode(StoredMediaCodec.encode(record)))
        assertFalse(StoredMediaCodec.valid(record.copy(id="../other")))
        assertFalse(StoredMediaCodec.valid(record.copy(mime="image/png")))
        val unrelated=File(root,UUID.randomUUID().toString()).apply{mkdir()}
        val privateFile=File(unrelated,"unrelated").apply{writeText("keep")}
        assertEquals(1,store.snapshot().unreadable)
        try{store.remove(unrelated.name);fail("Unknown record deleted")}catch(_:IllegalStateException){}
        assertTrue(privateFile.exists())
        assertFalse(store.verify(unrelated.name))
    }
    @Test fun routeIsExactAndUnapprovedProviderDisabled(){
        val route=MediaRoute("EXAMPLE",MediaKind.IMAGE,"media.example.org","/images/",setOf("image/jpeg"),100)
        assertTrue(MediaIngestionPolicy.allows(route,"https://media.example.org/images/a.jpg"))
        listOf("http://media.example.org/images/a.jpg","https://media.example.org.evil.com/images/a.jpg",
            "https://media.example.org:444/images/a.jpg","https://user@media.example.org/images/a.jpg",
            "https://media.example.org/images/../secret","https://media.example.org/images/%2e%2e/a",
            "https://media.example.org/images/a?token=secret","https://media.example.org/images/a#fragment",
            "https://media.example.org/other/a.jpg").forEach{assertFalse(it,MediaIngestionPolicy.allows(route,it))}
        assertTrue(MediaIngestionPolicy.accepts(route,"image/jpeg",100))
        assertFalse(MediaIngestionPolicy.accepts(route,"text/html",100))
        assertFalse(MediaIngestionPolicy.accepts(route,"image/jpeg",101))
        assertFalse(MediaIngestionPolicy.copiedWithinLimit(route,101))
        assertFalse(MediaIngestionPolicy.redirectAllowed())
        assertNull(MediaIngestionPolicy.route(AssetIdentity("OPENVERSE","id"),MediaKind.IMAGE,"https://media.example.org/images/a.jpg"))
    }
}
