package com.techwadh.stockfinderpro.feature.urlsearch

import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import java.io.File
import java.security.MessageDigest

/** Session-owned copy, independent of the provider transfer library. */
internal data class PreparedUrlVideo(val file:File,val video:UrlVideo,val sha256:String,val probe:RenderInputs.Probe,
    val localBytes:Long=video.bytes,val range:UrlPreparedRange?=null){
    val localMime get()=if(range==null)video.mime else "video/mp4"
    val localExtension get()=if(range==null)video.extension else "mp4"
    fun verified(checkActive:()->Unit={}):Boolean{
        if(!file.isFile||file.length()!=localBytes)return false
        val digest=MessageDigest.getInstance("SHA-256")
        var bytes=0L
        file.inputStream().use{input->
            val b=ByteArray(64*1024)
            while(true){checkActive();val n=input.read(b);if(n<0)break;if(n==0)continue
                bytes+=n;if(bytes>localBytes)return false;digest.update(b,0,n)
            }
        }
        return bytes==localBytes&&digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==sha256
    }
    fun credits()="Source page: "+video.page+"\nOriginal media: "+video.media+
        (if(range==null)"\nSource SHA-256: "+sha256 else "\nSelected range (ms): "+range.startMs+"–"+range.endMs+
            "\nPrepared clip SHA-256: "+sha256+"\nRemote export body bytes read: "+range.readBytes+"; complete source not verified.")+
        "\nUser confirmed authorization; source rights not independently verified. Preserve all required attribution."
}
