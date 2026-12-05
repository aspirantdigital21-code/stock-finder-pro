package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

internal object DashVodNetwork{
    fun playbackClient(plan:DashVodPlan,bytes:AtomicLong=AtomicLong(0),readLimit:Long=HlsVodPolicy.MAX_READ_BYTES,
        onSegmentRequest:(HttpUrl)->Unit={},onSegmentRead:(HttpUrl)->Unit={}):OkHttpClient{
        require(readLimit in 1..HlsVodPolicy.MAX_READ_BYTES)
        return OkHttpClient.Builder().dns(UrlPublicDns(plan.url.host)).proxy(Proxy.NO_PROXY)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(10,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS).callTimeout(90,TimeUnit.SECONDS)
            .addInterceptor{chain->
                val req=chain.request()
                if(req.method!="GET"||req.header("Range")?.let{it!="bytes=0-"}==true)throw IOException("DASH request blocked")
                if(req.url==plan.url){
                    // Reuse the exact validated snapshot, never reload a mutable remote playlist.
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .header("Content-Type","application/dash+xml")
                        .body(plan.manifest.toResponseBody("application/dash+xml".toMediaType())).build()
                }else{
                    if(req.url !in plan.resources.keys)throw IOException("DASH route blocked")
                    onSegmentRequest(req.url)
                    val response=chain.proceed(req.newBuilder().removeHeader("Authorization").removeHeader("Cookie")
                        .header("Accept-Encoding","identity").header("User-Agent","StockFinderPro/0.73.0 (Android)").build())
                    val body=response.body
                    val size=body?.contentLength()?:-1L
                    val mime=body?.contentType()?.let{it.type+"/"+it.subtype}
                    val encoding=response.header("Content-Encoding")
                    if(response.code!=200||body==null||mime !in setOf(plan.resources[req.url],"application/mp4")||size !in 1L..HlsVodPolicy.MAX_SEGMENT_BYTES||
                        encoding!=null&&!encoding.equals("identity",true)){
                        response.close();throw IOException("DASH segment response blocked")
                    }
                    response.newBuilder().body(object:ResponseBody(){
                        private var copied=0L
                        private val stream=object:ForwardingSource(body.source()){
                            override fun read(sink:Buffer,byteCount:Long):Long{
                                if(byteCount==0L)return 0L
                                val left=readLimit-bytes.get()
                                if(left<=0)throw IOException("DASH read budget")
                                val n=super.read(sink,minOf(byteCount,left))
                                if(n>0){
                                    copied+=n
                                    if(copied>size||bytes.addAndGet(n)>readLimit)throw IOException("DASH read budget")
                                    if(copied==size)onSegmentRead(req.url)
                                }else if(n<0&&copied!=size)throw IOException("DASH segment truncated")
                                return n
                            }
                        }.buffer()
                        override fun contentType()=body.contentType()
                        override fun contentLength()=size
                        override fun source():BufferedSource=stream
                    }).build()
                }
            }.build()
    }
}
