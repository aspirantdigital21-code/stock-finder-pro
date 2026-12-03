package com.techwadh.stockfinderpro.core.media

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.FileVisitResult
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*

/** Only abandoned, named editor workspaces in private cache. Never follows symbolic links. */
internal object StaleSessionCleanup {
    const val MIN_AGE_MS=24L*60*60*1000
    private val name=Regex("^(render|voice|music|local_edit|local_merge|image_video)_[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
    private val started=AtomicBoolean(false)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    fun eligible(directoryName:String,modifiedMs:Long,nowMs:Long):Boolean =
        name.matches(directoryName)&&modifiedMs>0&&nowMs>=MIN_AGE_MS&&modifiedMs<=nowMs-MIN_AGE_MS

    fun start(cache:File){
        if(!started.compareAndSet(false,true))return
        val now=System.currentTimeMillis()
        scope.launch{runCatching{clean(cache,now)}}
    }
    fun clean(cache:File,nowMs:Long):Int{
        val root=cache.toPath()
        if(!Files.isDirectory(root,java.nio.file.LinkOption.NOFOLLOW_LINKS))return 0
        var removed=0
        Files.newDirectoryStream(root).use{dirs->
            for(dir in dirs){
                if(!name.matches(dir.fileName.toString()))continue
                val ok=runCatching{
                    if(!Files.isDirectory(dir,java.nio.file.LinkOption.NOFOLLOW_LINKS))return@runCatching false
                    val modified=Files.getLastModifiedTime(dir,java.nio.file.LinkOption.NOFOLLOW_LINKS).toMillis()
                    if(!eligible(dir.fileName.toString(),modified,nowMs))return@runCatching false
                    // Preserve a workspace if any descendant was written recently, or cannot be inspected.
                    var recent=false
                    Files.walkFileTree(dir,object:SimpleFileVisitor<Path>(){
                        override fun preVisitDirectory(path:Path,attrs:BasicFileAttributes):FileVisitResult {
                            if(!eligible(dir.fileName.toString(),attrs.lastModifiedTime().toMillis(),nowMs)){recent=true;return FileVisitResult.TERMINATE}
                            return FileVisitResult.CONTINUE
                        }
                        override fun visitFile(path:Path,attrs:BasicFileAttributes):FileVisitResult {
                            if(!eligible(dir.fileName.toString(),attrs.lastModifiedTime().toMillis(),nowMs)){recent=true;return FileVisitResult.TERMINATE}
                            return FileVisitResult.CONTINUE
                        }
                    })
                    if(recent)return@runCatching false
                    Files.walkFileTree(dir,object:SimpleFileVisitor<Path>(){
                        override fun visitFile(path:Path,attrs:BasicFileAttributes):FileVisitResult {
                            Files.deleteIfExists(path);return FileVisitResult.CONTINUE
                        }
                        override fun postVisitDirectory(path:Path,exc:java.io.IOException?):FileVisitResult{
                            if(exc!=null)throw exc
                            Files.deleteIfExists(path);return FileVisitResult.CONTINUE
                        }
                    })
                    true
                }.getOrDefault(false)
                if(ok)removed++
            }
        }
        return removed
    }
}
