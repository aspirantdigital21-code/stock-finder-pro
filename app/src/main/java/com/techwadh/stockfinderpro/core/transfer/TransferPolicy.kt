package com.techwadh.stockfinderpro.core.transfer

import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import java.security.MessageDigest
import java.util.Locale

object TransferPolicy {
    const val MAX_BYTES=512L*1024*1024
    const val RESERVE=32L*1024*1024
    fun hex(bytes:ByteArray)=bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
    fun id(provider:Provider, clipId:String,url:String)=hex(MessageDigest.getInstance("SHA-256")
        .digest((provider.name+"|"+clipId+"|"+url).toByteArray(Charsets.UTF_8)))
    fun extension(mime:String)=when(mime.substringBefore(';').lowercase(Locale.ROOT)) {
        "video/mp4" -> "mp4"
        "video/webm" -> "webm"
        "video/ogg","application/ogg" -> "ogv"
        else -> null
    }
    fun options(clip:Footage)=clip.renditions.filter {
        SearchPolicy.mediaUrl(it.url,clip.provider)!=null &&
            extension(it.mime)!=null && it.bytes<=MAX_BYTES
    }.distinctBy { it.url }.sortedBy { it.width.toLong()*it.height }
    fun preferred(clip:Footage,preferredUrl:String?=null):Rendition? {
        val all=options(clip)
        val compatible=all.filter{com.techwadh.stockfinderpro.core.media.PreviewPolicy.compatibleMime(it.mime)}
        return compatible.firstOrNull{it.url==preferredUrl}
            ?: com.techwadh.stockfinderpro.core.media.PreviewPolicy.initial(compatible)
            ?: com.techwadh.stockfinderpro.core.media.PreviewPolicy.initial(all)
    }
    fun canExportOriginal(provider:Provider)=provider!=Provider.PEXELS
    fun requiresExactMetadataSize(provider:Provider)=provider==Provider.WIKIMEDIA
    fun sizeAccepted(provider:Provider,reported:Long,received:Long):Boolean =
        received in 1..MAX_BYTES && (!requiresExactMetadataSize(provider)||reported<=0||reported==received)
    fun strongEtag(value:String?)=value?.takeIf { it.length in 2..512 && it.startsWith('"') && it.endsWith('"') &&
        it.none { c -> c.isISOControl() } }
    data class Range(val start:Long,val end:Long,val total:Long)
    fun parseRange(value:String?):Range? {
        val m=Regex("^bytes ([0-9]+)-([0-9]+)/([0-9]+)$").matchEntire(value.orEmpty()) ?: return null
        val start=m.groupValues[1].toLongOrNull() ?: return null
        val end=m.groupValues[2].toLongOrNull() ?: return null
        val total=m.groupValues[3].toLongOrNull() ?: return null
        return Range(start,end,total).takeIf { start<=end && end<total && total<=MAX_BYTES }
    }
    fun signature(bytes:ByteArray,ext:String):Boolean = when(ext) {
        "mp4" -> bytes.size>=12 && String(bytes,4,4,Charsets.US_ASCII)=="ftyp"
        "webm" -> bytes.size>=4 && bytes.take(4).map { it.toInt() and 255 }==listOf(26,69,223,163)
        "ogv" -> bytes.size>=4 && String(bytes,0,4,Charsets.US_ASCII)=="OggS"
        else -> false
    }
    /** Fast integrity recheck: marker size and recorded digest syntax, not a full rehash. */
    fun verifiedSize(actual:Long,recorded:Long,sha1:String):Boolean =
        actual in 1..MAX_BYTES && actual==recorded && Regex("^[a-fA-F0-9]{40}$").matches(sha1)
    fun validHash(expected:String?,actual:String):Boolean = expected.isNullOrBlank() ||
        (Regex("^[a-fA-F0-9]{40}$").matches(expected) && expected.equals(actual,ignoreCase=true))
}
