package com.techwadh.stockfinderpro.feature.studio

/** Portable project metadata. Audio files, temporary ranges and license consent are deliberately excluded. */
data class CreativeSettings(
    val ratio:String="16:9",val edge:Int=720,val fill:Boolean=false,val mute:Boolean=true,
    val export:ExportSettings=ExportSettings(),val mix:MixLevels=MixLevels(),
    val visual:VisualEffectSettings=VisualEffectSettings(),val captions:CaptionSettings=CaptionSettings()
){
    init{require(ratio in listOf("16:9","9:16","1:1")&&edge in listOf(480,720,1080,2160))}
}
