package com.techwadh.stockfinderpro.core.assets

import com.techwadh.stockfinderpro.providers.CommonsImageCandidate
import kotlinx.coroutines.*
import okhttp3.*
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.Proxy
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Single bounded original retrieval; fixed origin, no redirect, no cookie/credential. */
internal object CommonsOriginalClient{
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).proxy(Proxy.NO_PROXY)
        .dns(Dns{host->
            require(host=="upload.wikimedia.org")
            Dns.SYSTEM.lookup(host).filter(::publicAddress).also{require(it.isNotEmpty())}
        }).connectTimeout(12,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS).callTimeout(60,TimeUnit.SECONDS).build()
    private fun publicAddress(a:InetAddress):Boolean{
        val b=a.address
        // Initial route is deliberately IPv4-only, deny non-global ranges (including carrier NAT).
        if(b.size!=4||a.isAnyLocalAddress||a.isLoopbackAddress||a.isLinkLocalAddress||a.isSiteLocalAddress||a.isMulticastAddress)return false
        val x=b[0].toInt() and 255;val y=b[1].toInt() and 255
        return x in 1..223&&x!=127&&!(x==100&&y in 64..127)&&!(x==192&&y in setOf(0,2))&&
            !(x==198&&y in setOf(18,19,51))&&!(x==203&&y==0)
    }
    suspend fun fetch(candidate:CommonsImageCandidate,destination:File)=suspendCancellableCoroutine<Unit>{cont->
        require(CommonsImagePolicy.valid(candidate.origin))
        val route=MediaIngestionPolicy.route(AssetIdentity("WIKIMEDIA",candidate.origin.fileName),MediaKind.IMAGE,candidate.origin.originalUrl)
            ?:error("Route blocked")
        require(MediaIngestionPolicy.accepts(route,candidate.mime,candidate.bytes))
        require(!destination.exists()&&(destination.parentFile?.usableSpace?:0L)>=StoredMediaCodec.RESERVE+candidate.bytes*2)
        val request=Request.Builder().url(candidate.origin.originalUrl).header("Accept",candidate.mime)
            .header("Accept-Encoding","identity").header("User-Agent","StockFinderPro/0.60.0 (Android; contact: Aspirantdigital21@gmail.com)").build()
        val call=client.newCall(request)
        cont.invokeOnCancellation{call.cancel()}
        call.enqueue(object:Callback{
            override fun onFailure(call:Call,e:java.io.IOException){if(cont.isActive)cont.resumeWithException(java.io.IOException("Original request failed"))}
            override fun onResponse(call:Call,response:Response){
                var complete=false
                try{
                    response.use{r->
                        require(r.code==200&&r.header("Content-Encoding").let{it==null||it=="identity"})
                        val body=requireNotNull(r.body)
                        require(body.contentType()?.toString()?.substringBefore(';')==candidate.mime)
                        val length=body.contentLength()
                        require(length==-1L||length==candidate.bytes)
                        val digest=MessageDigest.getInstance("SHA-1");var copied=0L
                        body.byteStream().use{input->FileOutputStream(destination).use{out->
                            val buffer=ByteArray(64*1024)
                            while(true){
                                check(cont.isActive)
                                val n=input.read(buffer);if(n<0)break;if(n==0)continue
                                copied+=n
                                check(copied<=candidate.bytes&&MediaIngestionPolicy.copiedWithinLimit(route,copied))
                                check((destination.parentFile?.usableSpace?:0L)>=StoredMediaCodec.RESERVE+n)
                                out.write(buffer,0,n);digest.update(buffer,0,n)
                            }
                            out.fd.sync()
                        }}
                        require(copied==candidate.bytes&&digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==candidate.origin.originalSha1)
                    }
                    complete=cont.isActive
                    if(complete)cont.resume(Unit)
                }catch(_:Exception){if(cont.isActive)cont.resumeWithException(java.io.IOException("Original retrieval or integrity check failed"))}
                finally{if(!complete)destination.delete()}
            }
        })
    }
}
