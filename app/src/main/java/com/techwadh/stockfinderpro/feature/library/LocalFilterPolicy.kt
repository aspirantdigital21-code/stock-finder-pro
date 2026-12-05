package com.techwadh.stockfinderpro.feature.library

/** Constant color adjustments; independent of source timestamps and speed. */
internal data class LocalFilterSettings(val brightness:Int=0,val contrast:Int=0,val saturation:Int=0){
    init{require(brightness in -50..50&&contrast in -50..50&&saturation in -100..100)}
    val active get()=brightness!=0||contrast!=0||saturation!=0
    fun report()="brightness="+brightness+"; contrast="+contrast+"; saturation="+saturation
}
internal enum class LocalFilterPreset(val label:String,val settings:LocalFilterSettings){
    ORIGINAL("Original",LocalFilterSettings()),
    MONO("Mono",LocalFilterSettings(saturation=-100)),
    VIVID("Vivid",LocalFilterSettings(contrast=12,saturation=35)),
    SOFT("Soft",LocalFilterSettings(brightness=8,contrast=-15,saturation=-15)),
    CINEMA("Cinema",LocalFilterSettings(brightness=-5,contrast=20,saturation=-25)),
    BRIGHT("Bright",LocalFilterSettings(brightness=15,contrast=5,saturation=10))
}
