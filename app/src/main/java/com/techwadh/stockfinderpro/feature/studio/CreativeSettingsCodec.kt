package com.techwadh.stockfinderpro.feature.studio

import org.json.JSONObject

/** Optional versioned extension to the existing project-v1 document. No file paths or URIs. */
internal object CreativeSettingsCodec {
    private inline fun <reified T:Enum<T>> enum(o:JSONObject,k:String,fallback:T):T =
        enumValues<T>().firstOrNull{it.name==o.optString(k)}?:fallback
    private fun track(t:TrackLevel)=JSONObject().put("percent",t.percent).put("in",t.fadeInMs).put("out",t.fadeOutMs)
    private fun track(o:JSONObject?,d:TrackLevel)=if(o==null)d else TrackLevel(
        o.optInt("percent",d.percent).coerceIn(0,100),o.optLong("in",d.fadeInMs).coerceIn(0L,5000L),o.optLong("out",d.fadeOutMs).coerceIn(0L,5000L))
    fun encode(c:CreativeSettings):JSONObject {
        val e=c.export;val m=c.mix;val v=c.visual;val t=c.captions;val s=t.style
        return JSONObject().put("version",1).put("ratio",c.ratio).put("edge",c.edge).put("fill",c.fill).put("mute",c.mute)
            .put("export",JSONObject().put("codec",e.codec.name).put("fps",e.fps).put("bitrate",e.bitrateMbps))
            .put("mix",JSONObject().put("source",track(m.source)).put("voice",track(m.voice)).put("music",track(m.music)).put("loop",m.loopMusic))
            .put("visual",JSONObject().put("transition",v.transition.name).put("fade",v.fadeMs).put("intro",v.intro).put("outro",v.outro)
                .put("zoom",v.zoom.name).put("strength",v.zoomPercent).put("brightness",v.brightness).put("contrast",v.contrast).put("saturation",v.saturation))
            .put("captions",JSONObject().put("enabled",t.enabled).put("title",t.title).put("seconds",t.titleSeconds)
                .put("style",JSONObject().put("position",s.position.name).put("font",s.font.name).put("color",s.color.name)
                    .put("size",s.sizePercent).put("bold",s.bold).put("background",s.background)))
    }
    fun decode(o:JSONObject?):CreativeSettings{
        val d=CreativeSettings()
        if(o==null||o.optInt("version",0)!=1)return d
        val e=o.optJSONObject("export")?:JSONObject()
        val m=o.optJSONObject("mix")?:JSONObject()
        val v=o.optJSONObject("visual")?:JSONObject()
        val t=o.optJSONObject("captions")?:JSONObject()
        val s=t.optJSONObject("style")?:JSONObject()
        return CreativeSettings(
            ratio=o.optString("ratio").takeIf{it in listOf("16:9","9:16","1:1")}?:d.ratio,
            edge=o.optInt("edge").takeIf{it in listOf(480,720,1080,2160)}?:d.edge,
            fill=o.optBoolean("fill",d.fill),mute=o.optBoolean("mute",d.mute),
            export=ExportSettings(enum(e,"codec",d.export.codec),e.optInt("fps").takeIf{it in listOf(0,24,25,30,50,60)}?:0,e.optInt("bitrate").coerceIn(0,60)),
            mix=MixLevels(track(m.optJSONObject("source"),d.mix.source),track(m.optJSONObject("voice"),d.mix.voice),track(m.optJSONObject("music"),d.mix.music),m.optBoolean("loop",false)),
            visual=VisualEffectSettings(enum(v,"transition",d.visual.transition),v.optLong("fade",500).coerceIn(100L,2000L),v.optBoolean("intro"),v.optBoolean("outro"),
                enum(v,"zoom",d.visual.zoom),v.optInt("strength",10).coerceIn(0,30),v.optInt("brightness").coerceIn(-50,50),v.optInt("contrast").coerceIn(-50,50),v.optInt("saturation").coerceIn(-100,100)),
            captions=CaptionSettings(t.optBoolean("enabled"),CaptionStyle(enum(s,"position",d.captions.style.position),enum(s,"font",d.captions.style.font),
                enum(s,"color",d.captions.style.color),s.optInt("size",5).coerceIn(3,8),s.optBoolean("bold",true),s.optBoolean("background",true)),
                t.optString("title").take(100),t.optInt("seconds",3).coerceIn(1,10))
        )
    }
}
