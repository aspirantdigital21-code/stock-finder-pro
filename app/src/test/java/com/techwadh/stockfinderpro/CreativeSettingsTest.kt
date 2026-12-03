package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.studio.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CreativeSettingsTest {
    private val settings=CreativeSettings("9:16",2160,true,false,
        ExportSettings(ExportCodec.HEVC,30,35),
        MixLevels(TrackLevel(20,100,200),TrackLevel(85,0,500),TrackLevel(30,1000,2000),true),
        VisualEffectSettings(SceneTransition.DIP_BLACK,800,true,true,ZoomMotion.OUT,25,-10,15,-20),
        CaptionSettings(true,CaptionStyle(CaptionPosition.TOP,CaptionFont.SERIF,CaptionColor.YELLOW,7,false,false),"प्रकृति",5))
    @Test fun projectAndBackupRoundTrip(){
        val p=StudioProject(title="Test",scenes=listOf(StudioScene("Scene","forest",3,sourceStartMs=500)),creative=settings)
        assertEquals(p,StudioCodec.decode(StudioCodec.encode(p)))
        assertEquals(listOf(p),ProjectBackup.decode(ProjectBackup.encode(listOf(p))))
        assertEquals(settings,p.copy(title="Copy").creative)
        assertEquals(settings,p.copy(scenes=p.scenes.reversed()).creative)
    }
    @Test fun oldProjectAndUnknownVersionUseDefaults(){
        val raw=JSONObject(StudioCodec.encode(StudioProject(title="Old")))
        raw.remove("creative")
        assertEquals(CreativeSettings(),StudioCodec.decode(raw.toString()).creative)
        raw.put("creative",JSONObject().put("version",99).put("edge",2160))
        assertEquals(CreativeSettings(),StudioCodec.decode(raw.toString()).creative)
    }
    @Test fun invalidSettingsAreBounded(){
        val json=CreativeSettingsCodec.encode(settings).put("ratio","bad").put("edge",9999)
        json.getJSONObject("export").put("fps",1000).put("codec","BAD").put("bitrate",999)
        json.getJSONObject("mix").getJSONObject("voice").put("percent",-1).put("in",999999)
        json.getJSONObject("visual").put("fade",-1).put("brightness",999)
        json.getJSONObject("captions").put("title","x".repeat(120)).getJSONObject("style").put("size",99)
        val c=CreativeSettingsCodec.decode(json)
        assertEquals("16:9",c.ratio);assertEquals(720,c.edge)
        assertEquals(ExportCodec.AVC,c.export.codec);assertEquals(0,c.export.fps);assertEquals(60,c.export.bitrateMbps)
        assertEquals(0,c.mix.voice.percent);assertEquals(5000L,c.mix.voice.fadeInMs)
        assertEquals(100L,c.visual.fadeMs);assertEquals(50,c.visual.brightness)
        assertEquals(100,c.captions.title.length);assertEquals(8,c.captions.style.sizePercent)
    }
}
