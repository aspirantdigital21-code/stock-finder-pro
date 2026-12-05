package com.techwadh.stockfinderpro.feature.studio

import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Effects
import com.techwadh.stockfinderpro.feature.library.SpeedExportPolicy

/** Media3 1.5.1 constant-rate export. Linked audio/video effects are only used with retained audio. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object LocalSpeedEffects{
    fun build(percent:Int,retainAudio:Boolean,geometry:List<Effect>,audio:List<AudioProcessor>):Effects{
        require(percent in SpeedExportPolicy.presets)
        if(percent==SpeedExportPolicy.NORMAL)return Effects(audio,geometry)
        val rate=percent/100f
        if(!retainAudio)return Effects(emptyList(),listOf(SpeedChangeEffect(rate))+geometry)
        require(audio.isEmpty())
        val provider=object:SpeedProvider{
            override fun getSpeed(timeUs:Long)=rate
            override fun getNextSpeedChangeTimeUs(timeUs:Long)=C.TIME_UNSET
        }
        val linked=Effects.createExperimentalSpeedChangingEffect(provider)
        return Effects(listOf(linked.first),listOf(linked.second)+geometry)
    }
}
