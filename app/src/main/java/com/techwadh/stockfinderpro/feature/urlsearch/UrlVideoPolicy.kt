package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.InetAddress
import java.util.Locale

internal data class UrlVideo(val page:HttpUrl,val media:HttpUrl,val mime:String,val bytes:Long,val rangeCapable:Boolean=false,val publisher:Boolean=false){
    val extension get()=if(mime=="video/webm")"webm" else "mp4"
}
/** User-authorized, static progressive sources only. No platform extraction or ad filtering. */
internal object UrlVideoPolicy{
    const val MAX_HTML=512L*1024
    const val MAX_VIDEO=256L*1024*1024
    const val MAX_PLAY_BYTES=512L*1024*1024
    const val RESERVE=64L*1024*1024
    const val MAX_RESULTS=6
    private val platformHosts=setOf("youtube.com","youtu.be","googlevideo.com","vimeo.com","vimeocdn.com","instagram.com","facebook.com","fbcdn.net","tiktok.com","tiktokcdn.com","twitch.tv","dailymotion.com","netflix.com","primevideo.com","hotstar.com","disneyplus.com","x.com","twitter.com","twimg.com","reddit.com","redd.it")
    fun url(raw:String):HttpUrl?{
        if(raw.length !in 1..2048||!raw.startsWith("https://")||
            raw.any{it.code !in 33..126||it=='\\'||it=='%'})return null
        val u=raw.toHttpUrlOrNull()?:return null
        val host=u.host
        if(!u.isHttps||u.port!=443||u.username.isNotEmpty()||u.password.isNotEmpty()||
            u.query!=null||u.fragment!=null||!host.matches(Regex("[a-z0-9-]+(\\.[a-z0-9-]+)+"))||
            host.substringAfterLast('.').none{it in 'a'..'z'}||
            host.endsWith(".local")||host.endsWith(".localhost")||host.endsWith(".internal")||
            platformHosts.any{host==it||host.endsWith("."+it)})return null
        return u
    }
    fun mime(u:HttpUrl):String?=when(u.encodedPath.substringAfterLast('.').lowercase(Locale.ROOT)){
        "mp4"->"video/mp4"
        "webm"->"video/webm"
        else->null
    }
    fun sameOrigin(a:HttpUrl,b:HttpUrl)=a.scheme==b.scheme&&a.host==b.host&&a.port==b.port
    fun publicAddress(a:InetAddress):Boolean{
        val b=a.address
        if(b.size!=4||a.isAnyLocalAddress||a.isLoopbackAddress||a.isLinkLocalAddress||a.isSiteLocalAddress||a.isMulticastAddress)return false
        val x=b[0].toInt() and 255;val y=b[1].toInt() and 255
        return x in 1..223&&x!=127&&!(x==100&&y in 64..127)&&!(x==192&&y in setOf(0,2,88))&&
            !(x==198&&y in setOf(18,19,51))&&!(x==203&&y==0)
    }
    fun totalFromProbe(code:Int,length:Long,range:String?):Long?{
        val total=when(code){
            200->length
            206->if(length==1L)Regex("bytes 0-0/([0-9]{1,12})").matchEntire(range.orEmpty())?.groupValues?.get(1)?.toLongOrNull() else null
            else->null
        }
        return total?.takeIf{it in 1..MAX_VIDEO}
    }
    private val forbidden=setOf("script","iframe","embed","object","base","template","noscript","svg","math","textarea","xmp","plaintext","form","noembed","noframes")
    private val inertHeadText=setOf("title","style")
    private fun nameChar(c:Char)=c in 'a'..'z'||c in 'A'..'Z'||c in '0'..'9'||c in "_:-."
    private data class Tag(val name:String,val closing:Boolean,val selfClosing:Boolean,val attrs:Map<String,String?>)
    /** Bounded, strict subset parser; no regex over arbitrary HTML or script interpretation. */
    private fun parseTag(raw:String):Tag?{
        var i=0
        val closing=raw.startsWith("/")
        if(closing)i++
        val begin=i
        while(i<raw.length&&nameChar(raw[i]))i++
        if(begin==i)return null
        val name=raw.substring(begin,i).lowercase(Locale.ROOT)
        val attrs=linkedMapOf<String,String?>()
        var self=false
        fun spaces(){while(i<raw.length&&raw[i].isWhitespace())i++}
        while(i<raw.length){
            if(!raw[i].isWhitespace()&&raw[i]!='/')return null
            spaces()
            if(i==raw.length)break
            if(raw[i]=='/'&&i==raw.lastIndex){self=true;break}
            if(closing)return null
            val a=i
            while(i<raw.length&&nameChar(raw[i]))i++
            if(a==i||attrs.size>=64)return null
            val key=raw.substring(a,i).lowercase(Locale.ROOT)
            if(key in attrs||key.startsWith("on")||key=="srcdoc")return null
            val afterName=i
            spaces()
            var value:String?=null
            if(i<raw.length&&raw[i]=='='){
                i++;spaces()
                if(i>=raw.length)return null
                val quote=raw[i]
                if(quote=='"'||quote=='\''){
                    i++
                    val end=raw.indexOf(quote,i)
                    if(end<0)return null
                    value=raw.substring(i,end);i=end+1
                }else{
                    if(key=="src")return null
                    val start=i
                    while(i<raw.length&&!raw[i].isWhitespace()){
                        if(raw[i] in "\"'=`<>")return null
                        i++
                    }
                    if(i==start)return null
                    value=raw.substring(start,i)
                }
            }else i=afterName
            attrs[key]=value
        }
        return Tag(name,closing,self,attrs)
    }
    fun discover(page:HttpUrl,html:String):List<HttpUrl> = inspect(page,html).candidates
    fun inspect(page:HttpUrl,html:String):UrlDiscovery{
        if(html.toByteArray(Charsets.UTF_8).size>MAX_HTML)return UrlDiscovery(emptyList(),UrlIssue.PAGE_LIMIT)
        fun invalid()=UrlDiscovery(emptyList(),UrlIssue.MARKUP)
        fun restricted()=UrlDiscovery(emptyList(),UrlIssue.PLAYER)
        var cursor=0
        var count=0
        var inside=false
        var rejectedSource=false
        val results=linkedSetOf<HttpUrl>()
        while(cursor<html.length){
            val start=html.indexOf('<',cursor)
            if(start<0)break
            if(html.startsWith("<!--",start)){
                val end=html.indexOf("-->",start+4)
                if(end<0)return invalid()
                cursor=end+3;continue
            }
            if(html.regionMatches(start,"<!doctype html>",0,15,true)){cursor=start+15;continue}
            if(++count>4096)return invalid()
            var i=start+1
            var quote:Char?=null
            while(i<html.length&&i-start<=8192){
                val c=html[i]
                if(quote!=null){if(c==quote)quote=null}
                else if(c=='"'||c=='\'')quote=c
                else if(c=='>')break
                else if(c=='<')return invalid()
                i++
            }
            if(i>=html.length||i-start>8192||quote!=null)return invalid()
            val t=parseTag(html.substring(start+1,i))?:return invalid()
            cursor=i+1
            if(t.name in forbidden||t.name=="meta"&&t.attrs.containsKey("http-equiv"))return restricted()
            // CSS and title text are inert: never parse, execute or fetch their contents.
            if(t.name in inertHeadText){
                if(t.closing||t.selfClosing||inside)return invalid()
                val endTag=Regex("</"+t.name+"[ \\t\\r\\n\\f]*>",RegexOption.IGNORE_CASE).find(html,cursor)?:return invalid()
                cursor=endTag.range.last+1
                continue
            }
            if(t.name=="video"){
                if(t.closing){if(!inside)return invalid();inside=false;continue}
                if(inside||t.selfClosing)return invalid()
                inside=true
            }else if(t.name!="source"||!inside||t.closing)continue
            val value=t.attrs["src"]?:continue
            if(value.isBlank()||value.startsWith("//")||value.any{it=='&'||it=='%'||it=='\\'||it.code !in 33..126}){rejectedSource=true;continue}
            val candidate=page.resolve(value)?.let{url(it.toString())}
            if(candidate==null||!sameOrigin(page,candidate)||mime(candidate)==null){rejectedSource=true;continue}
            if(results.size<MAX_RESULTS)results+=candidate
        }
        return if(inside)invalid() else UrlDiscovery(results.toList(),if(results.isNotEmpty())null else if(rejectedSource)UrlIssue.MEDIA_ROUTE else UrlIssue.NO_VIDEO)
    }
}
