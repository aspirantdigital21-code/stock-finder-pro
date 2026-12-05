package com.techwadh.stockfinderpro.feature.urlsearch

import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import java.io.File
import java.security.MessageDigest

/** Common verified local editor input; original URL and converted HLS provenance stay distinct. */
internal interface PreparedLocalMedia{
    val file:File
    val sha256:String
    val probe:RenderInputs.Probe
    val localBytes:Long
    val sourceHost:String
    fun credits():String
    fun verified(checkActive:()->Unit={}):Boolean{
        if(!file.isFile||file.length()!=localBytes)return false
        return hashLocalMedia(file,localBytes,checkActive)==sha256
    }
}
internal fun hashLocalMedia(file:File,expected:Long,checkActive:()->Unit={}):String?{
    if(expected<=0)return null
    val digest=MessageDigest.getInstance("SHA-256")
    var bytes=0L
    file.inputStream().use{input->
        val b=ByteArray(64*1024)
        while(true){checkActive();val n=input.read(b);if(n<0)break;if(n==0)continue
            bytes+=n;if(bytes>expected)return null;digest.update(b,0,n)
        }
    }
    return if(bytes==expected)digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)} else null
}
