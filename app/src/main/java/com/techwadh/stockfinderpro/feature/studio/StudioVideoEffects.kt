package com.techwadh.stockfinderpro.feature.studio

import androidx.media3.common.Effect
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.GlMatrixTransformation
import androidx.media3.effect.RgbMatrix

/** Composition-level effects operate on the output timeline after individual clip sizing. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object StudioVideoEffects {
    fun build(settings:VisualEffectSettings,lengthsMs:List<Long>):List<Effect>{
        if(!settings.active)return emptyList()
        val schedule=VisualEffectPolicy.Schedule(lengthsMs,settings)
        return buildList {
            if(settings.zoom!=ZoomMotion.OFF&&settings.zoomPercent>0)add(object:GlMatrixTransformation{
                override fun getGlMatrixArray(presentationTimeUs:Long):FloatArray{
                    val z=schedule.frame(presentationTimeUs).zoom
                    return diagonal(z,z,1f)
                }
            })
            if(settings.brightness!=0)add(Brightness(settings.brightness/100f))
            if(settings.contrast!=0)add(Contrast(settings.contrast/100f))
            if(settings.saturation!=0)add(HslAdjustment.Builder().adjustSaturation(settings.saturation.toFloat()).build())
            // Fade last so color adjustments cannot brighten an intended black frame.
            if(settings.transition==SceneTransition.DIP_BLACK||settings.intro||settings.outro)add(object:RgbMatrix{
                override fun getMatrix(presentationTimeUs:Long,useHdr:Boolean):FloatArray{
                    val g=schedule.frame(presentationTimeUs).gain
                    return diagonal(g,g,g)
                }
            })
        }
    }
    private fun diagonal(r:Float,g:Float,b:Float)=floatArrayOf(
        r,0f,0f,0f,0f,g,0f,0f,0f,0f,b,0f,0f,0f,0f,1f)
}
