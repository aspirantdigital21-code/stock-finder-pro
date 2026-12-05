package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.*
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class UrlPublicDns(private val host:String,private val delegate:Dns=Dns.SYSTEM):Dns{
    override fun lookup(hostname:String):List<InetAddress>{
        if(hostname!=host)throw UnknownHostException("Host blocked")
        return delegate.lookup(hostname).filter(UrlVideoPolicy::publicAddress).also{
            if(it.isEmpty())throw UnknownHostException("No public IPv4 address")
        }
    }
}
internal object UrlVideoNetwork{
    private const val AGENT="StockFinderPro/0.74.0 (Android; contact: Aspirantdigital21@gmail.com)"
    private fun base(host:String)=OkHttpClient.Builder().dns(UrlPublicDns(host)).proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(10,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS)
    private fun request(u:HttpUrl)=Request.Builder().url(u).header("User-Agent",AGENT).header("Accept-Encoding","identity")
    private fun mime(r:Response)=r.body?.contentType()?.let{it.type+"/"+it.subtype}
    private fun identity(r:Response)=r.header("Content-Encoding").let{it==null||it.equals("identity",true)}
    private suspend fun <T> read(request:Request,timeoutSeconds:Long,block:(Response,()->Boolean)->T):T=suspendCancellableCoroutine{cont->
        val client=base(request.url.host).callTimeout(timeoutSeconds,TimeUnit.SECONDS).build()
        val call=client.newCall(request)
        cont.invokeOnCancellation{call.cancel()}
        call.enqueue(object:Callback{
            override fun onFailure(call:Call,e:IOException){if(cont.isActive)cont.resumeWithException(UrlSearchFailure(UrlIssue.NETWORK))}
            override fun onResponse(call:Call,response:Response){
                try{
                    val result=response.use{r->block(r){cont.isActive}}
                    if(cont.isActive)cont.resume(result)
                }catch(e:Exception){if(cont.isActive)cont.resumeWithException(if(e is UrlSearchFailure)e else UrlSearchFailure(UrlIssue.NETWORK))}
            }
        })
    }
    private data class PageDiscovery(val manifest:HttpUrl?,val html:String?)
    private fun boundedText(r:Response,limit:Long,issue:UrlIssue,active:()->Boolean):String {
        val body=r.body?:throw UrlSearchFailure(issue)
        UrlSearchDiagnostics.require(body.contentLength()<=limit,issue)
        val buffer=Buffer()
        while(true){
            check(active())
            val n=body.source().read(buffer,minOf(8192L,limit+1-buffer.size))
            if(n<0)break
            UrlSearchDiagnostics.require(buffer.size<=limit,issue)
        }
        return buffer.readUtf8()
    }
    suspend fun resolveDash(raw:String):DashVodPlan{
        val url=UrlVideoPolicy.url(raw)?:throw UrlSearchFailure(UrlIssue.URL)
        if(!DashVodPolicy.isManifest(url))throw UrlSearchFailure(UrlIssue.DASH)
        val text=read(request(url).header("Accept","application/dash+xml").build(),20){r,active->
            UrlSearchDiagnostics.requireHttp(r.code)
            UrlSearchDiagnostics.require(r.code==200&&identity(r)&&mime(r)=="application/dash+xml",UrlIssue.DASH)
            boundedText(r,DashVodPolicy.MAX_MANIFEST,UrlIssue.DASH,active)
        }
        return withContext(Dispatchers.Default){
            try{DashVodPolicy.parse(url,text)}catch(e:CancellationException){throw e}catch(_:Exception){throw UrlSearchFailure(UrlIssue.DASH)}
        }
    }
    suspend fun resolveHls(raw:String):HlsVodPlan{
        val url=UrlVideoPolicy.url(raw)?:throw UrlSearchFailure(UrlIssue.URL)
        if(!HlsVodPolicy.isPlaylist(url))throw UrlSearchFailure(UrlIssue.HLS)
        val text=read(request(url).header("Accept","application/vnd.apple.mpegurl, application/x-mpegURL").build(),20){r,active->
            UrlSearchDiagnostics.requireHttp(r.code)
            UrlSearchDiagnostics.require(r.code==200&&identity(r)&&mime(r) in setOf("application/vnd.apple.mpegurl","application/x-mpegurl","audio/mpegurl","audio/x-mpegurl"),UrlIssue.HLS)
            boundedText(r,HlsVodPolicy.MAX_PLAYLIST,UrlIssue.HLS,active)
        }
        return withContext(Dispatchers.Default){
            try{HlsVodPolicy.parse(url,text)}catch(e:CancellationException){throw e}catch(_:Exception){throw UrlSearchFailure(UrlIssue.HLS)}
        }
    }
    suspend fun resolve(raw:String,runtimeManifest:String?=null):UrlResolution{
        val page=UrlVideoPolicy.url(raw)?:throw UrlSearchFailure(UrlIssue.URL)
        val direct=UrlVideoPolicy.mime(page)
        var publisher=false
        val discovery=if(direct!=null&&runtimeManifest==null)UrlDiscovery(listOf(page),null) else {
            val response=read(request(page).header("Accept","text/html").build(),20){r,active->
                UrlSearchDiagnostics.requireHttp(r.code)
                UrlSearchDiagnostics.require(r.code==200&&mime(r)=="text/html",UrlIssue.PAGE_TYPE)
                UrlSearchDiagnostics.require(identity(r),UrlIssue.ENCODING)
                val declaration=r.headers.values(PublisherMediaManifest.HEADER)
                if(runtimeManifest!=null||declaration.isNotEmpty()){
                    if(runtimeManifest!=null&&declaration.isNotEmpty()&&declaration!=listOf(runtimeManifest))throw UrlSearchFailure(UrlIssue.PUBLISHER_MANIFEST)
                    val endpoint=PublisherMediaManifest.endpoint(page,if(runtimeManifest!=null)listOf(runtimeManifest) else declaration)
                        ?:throw UrlSearchFailure(UrlIssue.PUBLISHER_MANIFEST)
                    PageDiscovery(endpoint,null)
                }else PageDiscovery(null,boundedText(r,UrlVideoPolicy.MAX_HTML,UrlIssue.PAGE_LIMIT,active))
            }
            val endpoint=response.manifest
            if(endpoint!=null){
                publisher=true
                val rawManifest=read(request(endpoint).header("Accept","application/json").build(),20){r,active->
                    UrlSearchDiagnostics.requireHttp(r.code)
                    UrlSearchDiagnostics.require(r.code==200&&mime(r)=="application/json"&&identity(r),UrlIssue.PUBLISHER_MANIFEST)
                    boundedText(r,PublisherMediaManifest.MAX_BYTES,UrlIssue.PUBLISHER_MANIFEST,active)
                }
                val candidates=withContext(Dispatchers.Default){
                    try{PublisherMediaManifest.parse(page,rawManifest)}
                    catch(e:CancellationException){throw e}
                    catch(_:Exception){throw UrlSearchFailure(UrlIssue.PUBLISHER_MANIFEST)}
                }
                UrlDiscovery(candidates,null)
            }else withContext(Dispatchers.Default){UrlVideoPolicy.inspect(page,requireNotNull(response.html))}
        }
        if(discovery.candidates.isEmpty())return UrlResolution(emptyList(),discovery.issue,publisher=publisher)
        val results=mutableListOf<UrlVideo>()
        var firstIssue:UrlIssue?=null
        var rejected=0
        for(u in discovery.candidates){
            currentCoroutineContext().ensureActive()
            try{
                val expected=requireNotNull(UrlVideoPolicy.mime(u))
                val probe=read(request(u).header("Accept",expected).header("Range","bytes=0-0").build(),20){r,_->
                    UrlSearchDiagnostics.requireHttp(r.code)
                    UrlSearchDiagnostics.require(identity(r),UrlIssue.ENCODING)
                    UrlSearchDiagnostics.require(mime(r)==expected,UrlIssue.MEDIA_TYPE)
                    val total=UrlVideoPolicy.totalFromProbe(r.code,r.body?.contentLength()?:-1,r.header("Content-Range"))
                        ?:throw UrlSearchFailure(UrlIssue.MEDIA_SIZE)
                    total to (r.code==206)
                }
                results+=UrlVideo(page,u,expected,probe.first,probe.second,publisher)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){rejected++;if(firstIssue==null)firstIssue=(e as? UrlSearchFailure)?.issue?:UrlIssue.NETWORK}
        }
        return UrlResolution(results,firstIssue,rejected,publisher)
    }
    /** Player requests only the selected exact URL; count every response read, including seeks. */
    fun playbackClient(video:UrlVideo,readBytes:AtomicLong=AtomicLong(0),remoteTrim:Boolean=false):OkHttpClient{
        val limit=if(remoteTrim)UrlRemoteRangePolicy.budget(video.bytes) else UrlVideoPolicy.MAX_PLAY_BYTES
        require(!remoteTrim||video.rangeCapable&&limit>0)
        return base(video.media.host).callTimeout(if(remoteTrim)90L else 0L,TimeUnit.SECONDS).addInterceptor{chain->
            val req=chain.request()
            if(req.url!=video.media||req.method!="GET")throw IOException("Media route blocked")
            val response=chain.proceed(req.newBuilder().removeHeader("Cookie").removeHeader("Authorization")
                .header("User-Agent",AGENT).header("Accept-Encoding","identity").build())
            val body=response.body
            val length=body?.contentLength()?:-1L
            val valid=identity(response)&&mime(response)==video.mime&&response.code in listOf(200,206)&&
                length in 1..video.bytes&&(response.code!=200||length==video.bytes)&&
                (response.code!=206||response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()==video.bytes)
            val rangeValid=!remoteTrim||UrlRemoteRangePolicy.responseValid(req.header("Range"),response.code,length,response.header("Content-Range"),video.bytes)
            if(!valid||!rangeValid||body==null){response.close();throw IOException("Media response blocked")}
            response.newBuilder().body(object:ResponseBody(){
                private val source=object:ForwardingSource(body.source()){
                    private var copied=0L
                    override fun read(sink:Buffer,byteCount:Long):Long{
                        val remaining=limit-readBytes.get()
                        if(byteCount==0L)return 0L
                        if(remaining<=0L)throw IOException("Media read budget reached")
                        val n=super.read(sink,minOf(byteCount,remaining))
                        if(n>0){copied+=n
                            if(copied>length||readBytes.addAndGet(n)>limit)throw IOException("Media read budget reached")
                        }
                        return n
                    }
                }.buffer()
                override fun contentType()=body.contentType()
                override fun contentLength()=length
                override fun source():BufferedSource=source
            }).build()
        }.build()
    }
    /** Explicit user-initiated complete local copy; no redirects or partial publication. */
    suspend fun download(video:UrlVideo,folder:File):PreparedUrlVideo{
        check(folder.isDirectory&&folder.usableSpace>=UrlVideoPolicy.RESERVE+video.bytes)
        val stage=File(folder,"incoming.part")
        val final=File(folder,"source."+video.extension)
        check(!stage.exists()&&!final.exists())
        var success=false
        try{
            val sha=read(request(video.media).header("Accept",video.mime).build(),180){r,active->
                require(r.code==200&&identity(r)&&mime(r)==video.mime)
                val body=requireNotNull(r.body)
                require(body.contentLength()==video.bytes)
                val hash=MessageDigest.getInstance("SHA-256");var copied=0L
                body.byteStream().use{input->FileOutputStream(stage).use{out->
                    val b=ByteArray(64*1024)
                    while(true){check(active());val n=input.read(b);if(n<0)break;if(n==0)continue
                        copied+=n;check(copied<=video.bytes&&folder.usableSpace>=UrlVideoPolicy.RESERVE+n)
                        out.write(b,0,n);hash.update(b,0,n)
                    }
                    check(copied==video.bytes);out.fd.sync()
                }}
                hash.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
            }
            val probe=withContext(Dispatchers.IO){com.techwadh.stockfinderpro.feature.studio.RenderInputs.probe(stage)}
            currentCoroutineContext().ensureActive()
            check(stage.renameTo(final))
            success=true
            return PreparedUrlVideo(final,video,sha,probe)
        }finally{if(!success){stage.delete();final.delete()}}
    }
}
