package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.HttpUrl
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.time.Duration
import javax.xml.parsers.DocumentBuilderFactory

internal data class DashVodPlan(val url:HttpUrl,val manifest:String,val resources:Map<HttpUrl,String>,val durationMs:Long,val audio:Boolean)
internal object DashVodPolicy{
    const val MAX_MANIFEST=128L*1024
    const val MAX_RESOURCES=600
    const val MAX_DURATION_MS=7_200_000L
    private const val NS="urn:mpeg:dash:schema:mpd:2011"
    fun isManifest(url:HttpUrl)=url.encodedPath.endsWith(".mpd",ignoreCase=true)
    private fun children(e:Element):List<Element>{
        val out=mutableListOf<Element>()
        for(i in 0 until e.childNodes.length){
            val n=e.childNodes.item(i)
            when(n.nodeType){
                Node.ELEMENT_NODE->{val child=n as Element;require(child.namespaceURI==NS&&child.prefix==null);out+=child}
                Node.TEXT_NODE->require(n.nodeValue.isNullOrBlank())
                else->error("Unsupported XML node")
            }
        }
        return out
    }
    private fun attrs(e:Element,vararg names:String){
        require(e.namespaceURI==NS&&e.prefix==null)
        for(i in 0 until e.attributes.length){
            val a=e.attributes.item(i)
            require(a.nodeName in names&&a.namespaceURI==null||e.localName=="MPD"&&a.nodeName=="xmlns"&&a.nodeValue==NS)
        }
    }
    private fun Element.one(name:String)=children(this).single().also{require(it.localName==name)}
    private fun Element.number(name:String,min:Long,max:Long)=getAttribute(name).takeIf{it.matches(Regex("[0-9]{1,10}"))}?.toLongOrNull()?.takeIf{it in min..max}?:error("Invalid number")
    private fun duration(s:String):Long{
        require(s.matches(Regex("PT[0-9]{1,5}(\\.[0-9]{1,3})?S")))
        return Duration.parse(s).toMillis().also{require(it in 1000..MAX_DURATION_MS)}
    }
    fun parse(url:HttpUrl,raw:String):DashVodPlan{
        require(isManifest(url)&&UrlVideoPolicy.url(url.toString())==url)
        require(raw.toByteArray(Charsets.UTF_8).size in 1L..MAX_MANIFEST)
        // No entity references, declarations other than an optional XML prolog, comments, DTD, PI or CDATA.
        val xml=raw.removePrefix("<?xml version=\"1.0\" encoding=\"UTF-8\"?>").removePrefix("<?xml version=\"1.0\"?>")
        require("<!" !in xml&&"<?" !in xml&&"&" !in xml&&xml.all{it=='\r'||it=='\n'||it=='\t'||it.code in 32..126})
        val factory=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true;isExpandEntityReferences=false}
        val doc=factory.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        val mpd=doc.documentElement
        require(mpd.localName=="MPD")
        attrs(mpd,"type","mediaPresentationDuration","minBufferTime","profiles")
        require(mpd.getAttribute("type")=="static")
        require(mpd.getAttribute("profiles")=="urn:mpeg:dash:profile:isoff-main:2011")
        val total=duration(mpd.getAttribute("mediaPresentationDuration"))
        val period=mpd.one("Period");attrs(period,"id","start","duration")
        require(period.getAttribute("start") in listOf("","PT0S"))
        require(!period.hasAttribute("duration")||duration(period.getAttribute("duration"))==total)
        val sets=children(period);require(sets.size in 1..2)
        val seen=mutableSetOf<String>()
        val routes=linkedMapOf<HttpUrl,String>()
        fun add(path:String,mime:String){
            require(path.length in 1..2048&&!path.startsWith("//")&&path.none{it in "%\\?#&"||it.code !in 33..126})
            val u=url.resolve(path)?.let{UrlVideoPolicy.url(it.toString())}?:error("Invalid route")
            require(UrlVideoPolicy.sameOrigin(url,u)&&u!=url&&(u.encodedPath.endsWith(".mp4",true)||u.encodedPath.endsWith(".m4s",true)))
            require(routes.put(u,mime)==null&&routes.size<=MAX_RESOURCES)
        }
        for(set in sets){
            require(set.localName=="AdaptationSet");attrs(set,"id","mimeType","contentType","segmentAlignment")
            val mime=set.getAttribute("mimeType");require(mime in listOf("video/mp4","audio/mp4")&&seen.add(mime))
            require(!set.hasAttribute("contentType")||set.getAttribute("contentType")==mime.substringBefore('/'))
            val rep=set.one("Representation");attrs(rep,"id","bandwidth","codecs","width","height","audioSamplingRate","mimeType")
            require(rep.getAttribute("id").matches(Regex("[A-Za-z0-9_-]{1,64}")))
            rep.number("bandwidth",1,100_000_000)
            require(!rep.hasAttribute("mimeType")||rep.getAttribute("mimeType")==mime)
            val codec=rep.getAttribute("codecs")
            if(mime=="video/mp4"){require(codec.matches(Regex("avc1\\.[0-9A-Fa-f]{6}")));rep.number("width",1,4096);rep.number("height",1,4096)}
            else require(codec=="mp4a.40.2")
            val list=rep.one("SegmentList");attrs(list,"timescale","duration","startNumber")
            require(!list.hasAttribute("startNumber")||list.getAttribute("startNumber")=="1")
            val scale=list.number("timescale",1,1_000_000)
            val ticks=list.number("duration",1,60_000_000)
            require(ticks<=scale*60)
            val parts=children(list);require(parts.size>=2)
            val init=parts.first();require(init.localName=="Initialization");attrs(init,"sourceURL");require(children(init).isEmpty())
            add(init.getAttribute("sourceURL"),mime)
            val segments=parts.drop(1)
            // Fixed-duration SegmentList with a final possibly shortened segment.
            require((segments.size-1L)*ticks*1000 < total*scale&&segments.size.toLong()*ticks*1000>=total*scale)
            for(seg in segments){
                require(seg.localName=="SegmentURL");attrs(seg,"media");require(children(seg).isEmpty())
                add(seg.getAttribute("media"),mime)
            }
        }
        require("video/mp4" in seen)
        return DashVodPlan(url,raw,routes.toMap(),total,"audio/mp4" in seen)
    }
}
