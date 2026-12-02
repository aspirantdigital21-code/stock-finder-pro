package com.techwadh.stockfinderpro.feature.studio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer

/** Per-item PCM16 gain and linear fades; no sample count or timestamp changes. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class TrackGainProcessor(private val level:TrackLevel,private val headroom:Float,
    private val durationMs:Long):BaseAudioProcessor(){
    private var frames=0L
    override fun onConfigure(inputAudioFormat:AudioProcessor.AudioFormat):AudioProcessor.AudioFormat {
        if(inputAudioFormat.encoding!=C.ENCODING_PCM_16BIT||inputAudioFormat.channelCount<=0||inputAudioFormat.sampleRate<=0)
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }
    override fun onFlush(){frames=0L}
    override fun queueInput(inputBuffer:ByteBuffer){
        val channels=inputAudioFormat.channelCount
        val bytes=inputBuffer.remaining()
        check(bytes%(channels*2)==0){"Unaligned PCM frame"}
        val out=replaceOutputBuffer(bytes)
        val base=level.percent/100f*headroom
        while(inputBuffer.hasRemaining()){
            val position=frames*1000.0/inputAudioFormat.sampleRate
            val gain=base*AudioMixPolicy.envelope(position,durationMs,level.fadeInMs,level.fadeOutMs)
            repeat(channels){out.putShort(AudioMixPolicy.sample(inputBuffer.short,gain))}
            frames++
        }
        out.flip()
    }
}
