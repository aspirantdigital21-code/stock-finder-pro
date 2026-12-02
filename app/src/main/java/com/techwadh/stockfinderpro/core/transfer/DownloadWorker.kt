package com.techwadh.stockfinderpro.core.transfer

import android.content.Context
import android.os.SystemClock
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.techwadh.stockfinderpro.core.media.MediaClient
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.Provider
import okhttp3.Call
import okhttp3.Request
import org.json.JSONObject
import java.io.*
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class DownloadWorker(context:Context,params:WorkerParameters):Worker(context,params) {
    @Volatile private var active:Call?=null
    private val store=TransferStore(context)
    private class Invalid(message:String):IOException(message)
    override fun onStopped() { active?.cancel(); super.onStopped() }
    private fun failure(message:String)=Result.failure(workDataOf("message" to message))
    private fun temporary(message:String)=if(runAttemptCount<2) Result.retry() else failure(message)

    override fun doWork():Result {
        val key=inputData.getString("transferId") ?: return failure("Missing transfer")
        val r=store.record(key) ?: return failure("Missing transfer metadata")
        if(SearchPolicy.mediaUrl(r.url,r.provider)==null ||
            TransferPolicy.extension(r.mime)==null || r.bytes>TransferPolicy.MAX_BYTES) return failure("Unsupported media")
        val folder=store.dir(r.id)
        return try {
            RandomAccessFile(File(folder,"transfer.lock"),"rw").use { lockFile ->
                val lock=try { lockFile.channel.tryLock() } catch(_:java.nio.channels.OverlappingFileLockException) { null }
                if(lock==null) return temporary("Another transfer attempt is closing")
                try {
                    if(isStopped) return failure("Cancelled")
                    if(store.verified(r)) return Result.success()
                    download(r,folder)
                } finally { lock.release() }
            }
        } catch(e:Invalid) {
            File(folder,"video.part").delete()
            File(folder,"etag.txt").delete()
            failure(e.message ?: "Integrity verification failed")
        } catch(_:IOException) { temporary("Network or storage error · retry available") }
        catch(_:Exception) { failure("Transfer failed · check storage and retry") }
        finally { active=null }
    }

    private fun download(r:TransferRecord,folder:File):Result {
        val exact=TransferPolicy.requiresExactMetadataSize(r.provider)
        val part=File(folder,"video.part")
        val etagFile=File(folder,"etag.txt")
        // Recover a complete staging file after a previous interrupted commit.
        val final=store.video(r)
        if(final.exists()) {
            if(!part.exists() && final.renameTo(part)) Unit else if(!final.delete()) throw IOException("Cannot recover")
        }
        val marker=File(folder,"verified.json")
        marker.delete()
        var offset=part.takeIf { it.isFile }?.length() ?: 0L
        var etag=if(offset>0 && etagFile.isFile && etagFile.length()<=512) TransferPolicy.strongEtag(etagFile.readText()) else null
        if(offset>TransferPolicy.MAX_BYTES || etag==null || (exact && r.bytes>0 && offset>=r.bytes)) {
            if(part.exists() && !part.delete()) throw IOException("Cannot reset partial")
            etagFile.delete();offset=0;etag=null
        }
        if(folder.usableSpace<TransferPolicy.RESERVE+(if(r.bytes>0) (r.bytes-offset).coerceAtLeast(0) else 0))
            return failure("Not enough free storage")
        val request=Request.Builder().url(r.url).header("Accept-Encoding","identity").apply {
            if(offset>0 && etag!=null) { header("Range","bytes=$offset-");header("If-Range",etag!!) }
        }.build()
        val call=MediaClient.create().newBuilder().callTimeout(8,TimeUnit.MINUTES).build().newCall(request)
        active=call
        if(isStopped) { call.cancel();return failure("Cancelled") }
        var total=0L
        call.execute().use { response ->
            if(response.code==416 && offset>0) {
                part.delete();etagFile.delete();return temporary("Partial file expired")
            }
            if(response.code !in listOf(200,206)) return failure("HTTP ${response.code} · retry later")
            if(response.header("Content-Encoding")?.let { !it.equals("identity",true) }==true)
                throw Invalid("Unexpected content encoding")
            val body=response.body ?: throw IOException("Empty body")
            val incoming=TransferPolicy.strongEtag(response.header("ETag"))
            if(response.code==206) {
                val range=TransferPolicy.parseRange(response.header("Content-Range"))
                    ?: throw Invalid("Invalid range response")
                if(offset<=0 || range.start!=offset || range.end!=range.total-1 ||
                    etag==null || etag!=incoming ||
                    (body.contentLength()>=0 && body.contentLength()!=range.end-range.start+1))
                    throw Invalid("Unsafe range response")
                total=range.total
            } else {
                offset=0
                total=body.contentLength().coerceAtLeast(0)
                // A full response invalidates any existing partial.
                if(part.exists() && !part.delete()) throw IOException("Cannot replace partial")
                etagFile.delete()
            }
            if(total>TransferPolicy.MAX_BYTES) throw Invalid("Server file exceeds download limit")
            if(exact && total>0 && r.bytes>0 && total!=r.bytes) throw Invalid("Source byte count mismatch")
            if(total==0L && exact) total=r.bytes.coerceAtLeast(0)
            if(incoming!=null) store.write(etagFile,incoming.toByteArray(Charsets.UTF_8))
            else etagFile.delete()
            val contentType=response.header("Content-Type").orEmpty().lowercase()
            if(contentType.startsWith("text/") || contentType.contains("json") || contentType.contains("html"))
                throw Invalid("Server did not return video")
            var done=offset
            var last=SystemClock.elapsedRealtime()
            var lastBytes=done
            var checkedBytes=done
            if(folder.usableSpace<TransferIoPolicy.requiredSpace(TransferPolicy.RESERVE)) throw IOException("Storage exhausted")
            FileOutputStream(part,offset>0).use { file ->
                body.byteStream().use { input ->
                    val buffer=ByteArray(64*1024)
                    while(true) {
                        if(isStopped) throw IOException("Cancelled")
                        val n=input.read(buffer)
                        if(n<0) break
                        if(n==0) continue
                        done+=n
                        if(done>TransferPolicy.MAX_BYTES || (total>0 && done>total)) throw Invalid("Download exceeded expected size")
                        if(TransferIoPolicy.shouldCheck(done,checkedBytes)) {
                            if(folder.usableSpace<TransferIoPolicy.requiredSpace(TransferPolicy.RESERVE)) throw IOException("Storage exhausted")
                            checkedBytes=done
                        }
                        file.write(buffer,0,n)
                        val now=SystemClock.elapsedRealtime()
                        if(now-last>=1000) {
                            val speed=(done-lastBytes)*1000/(now-last).coerceAtLeast(1)
                            setProgressAsync(workDataOf("done" to done,"total" to total,"speed" to speed))
                            last=now;lastBytes=done
                        }
                    }
                }
                file.fd.sync()
            }
            if(total>0 && done!=total) throw IOException("Incomplete transfer")
            if(!TransferPolicy.sizeAccepted(r.provider,r.bytes,done)) throw Invalid("Source byte count mismatch or file limit")
            if(r.provider in listOf(Provider.PIXABAY,Provider.PEXELS) && total<=0) throw Invalid("Missing authoritative server file length")
        }
        if(isStopped) throw IOException("Cancelled")
        val head=ByteArray(12)
        val count=FileInputStream(part).use { it.read(head) }
        if(count<4 || !TransferPolicy.signature(head.copyOf(count),r.extension)) throw Invalid("Video signature mismatch")
        if(r.provider in listOf(Provider.PIXABAY,Provider.PEXELS) && !validVideoTrack(part,r)) throw Invalid("Downloaded MP4 video track or dimensions invalid")
        val digest=MessageDigest.getInstance("SHA-1")
        FileInputStream(part).use { input ->
            val buffer=ByteArray(64*1024)
            while(true) {
                if(isStopped) throw IOException("Cancelled")
                val n=input.read(buffer)
                if(n<0) break
                digest.update(buffer,0,n)
            }
        }
        val sha=TransferPolicy.hex(digest.digest())
        if(!TransferPolicy.validHash(r.sha1,sha)) throw Invalid("SHA-1 mismatch")
        val size=part.length()
        val integrity=if(r.provider in listOf(Provider.PIXABAY,Provider.PEXELS)) "HTTP length and MP4 video track checked; local SHA-1 (no provider hash)" else if(r.sha1.isNullOrBlank()) "Container signature and byte count (when known); locally computed SHA-1" else "Provider SHA-1 matched"
        val credits=buildString {
            appendLine(r.title);appendLine("Creator: "+r.creator);appendLine("Provider: "+r.provider.label)
            appendLine("Source: "+r.source);appendLine("License: "+r.license);appendLine("License URL: "+r.licenseUrl)
            appendLine("Credit: "+r.credit);appendLine("Restrictions: "+r.restrictions)
            appendLine("Rendition: ${r.width}×${r.height}");appendLine("SHA-1: $sha")
            appendLine("Integrity: $integrity");appendLine("API estimated bytes: ${r.bytes}; saved bytes: $size");appendLine("Review the source license and rights before reuse.")
        }
        store.write(store.credits(r),credits.toByteArray(Charsets.UTF_8))
        store.write(File(folder,"license.json"),JSONObject().put("title",r.title).put("creator",r.creator)
            .put("provider",r.provider.name).put("source",r.source).put("license",r.license)
            .put("licenseUrl",r.licenseUrl).put("credit",r.credit).put("restrictions",r.restrictions)
            .put("sha1",sha).put("integrity",integrity).put("reportedBytes",r.bytes).put("bytes",size).toString().toByteArray(Charsets.UTF_8))
        if(isStopped) throw IOException("Cancelled")
        if(!part.renameTo(final)) throw IOException("Cannot publish verified file")
        store.write(marker,JSONObject().put("sha1",sha).put("bytes",size).put("integrity",integrity)
            .toString().toByteArray(Charsets.UTF_8))
        etagFile.delete()
        return Result.success(workDataOf("message" to integrity,"done" to size))
    }
    private fun validVideoTrack(file:File,r:TransferRecord):Boolean {
        val extractor=MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            (0 until extractor.trackCount).any { i ->
                val f=extractor.getTrackFormat(i)
                if(f.getString(MediaFormat.KEY_MIME)?.startsWith("video/")!=true) false
                else {
                    val width=f.getInteger(MediaFormat.KEY_WIDTH)
                    val height=f.getInteger(MediaFormat.KEY_HEIGHT)
                    (r.width<=0||r.height<=0) || (width==r.width&&height==r.height) || (width==r.height&&height==r.width)
                }
            }
        } catch(_:Exception){false} finally {extractor.release()}
    }
}
