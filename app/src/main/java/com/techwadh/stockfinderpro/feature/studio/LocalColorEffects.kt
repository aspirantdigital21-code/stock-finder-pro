package com.techwadh.stockfinderpro.feature.studio

import androidx.media3.common.Effect
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import com.techwadh.stockfinderpro.feature.library.LocalFilterSettings

/** Shared preview/export color pipeline; geometry is applied first. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object LocalColorEffects{
    fun build(settings:LocalFilterSettings):List<Effect> = buildList{
        if(settings.brightness!=0)add(Brightness(settings.brightness/100f))
        if(settings.contrast!=0)add(Contrast(settings.contrast/100f))
        if(settings.saturation!=0)add(HslAdjustment.Builder().adjustSaturation(settings.saturation.toFloat()).build())
    }
}
