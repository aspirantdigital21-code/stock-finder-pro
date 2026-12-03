package com.techwadh.stockfinderpro.feature.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.common.Effect
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextureOverlay
import kotlin.math.roundToInt

/** Bounded raster overlays; re-rasterize only when the cue changes. Native text shaping. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object StudioCaptionEffects {
    fun build(captions:CaptionRender?,lengths:List<Long>,width:Int,height:Int):List<Effect>{
        if(captions==null||!captions.settings.active)return emptyList()
        val settings=captions.settings
        val cues=if(settings.enabled)CaptionPolicy.cues(captions.texts,lengths) else emptyList()
        val overlays=buildList<TextureOverlay>{
            if(cues.isNotEmpty())add(CueBitmap(width,height,settings.style){t->CaptionPolicy.textAt(cues,t)})
            if(settings.title.isNotBlank()){
                val position=if(settings.enabled&&settings.style.position==CaptionPosition.TOP)CaptionPosition.BOTTOM else CaptionPosition.TOP
                val titleStyle=settings.style.copy(position=position,bold=true)
                val end=minOf(settings.titleSeconds*1000L,lengths.sum())*1000L
                add(CueBitmap(width,height,titleStyle){t->if(t in 0 until end)settings.title else ""})
            }
        }
        return if(overlays.isEmpty())emptyList() else listOf(OverlayEffect(overlays))
    }
    private class CueBitmap(private val width:Int,private val height:Int,private val captionStyle:CaptionStyle,
        private val textAt:(Long)->String):BitmapOverlay(){
        private var last:String?=null
        private var bitmap:Bitmap?=null
        private val placement=OverlaySettings.Builder().apply{
            when(captionStyle.position){
                CaptionPosition.TOP->{setBackgroundFrameAnchor(0f,.88f);setOverlayFrameAnchor(0f,1f)}
                CaptionPosition.BOTTOM->{setBackgroundFrameAnchor(0f,-.88f);setOverlayFrameAnchor(0f,-1f)}
                CaptionPosition.CENTER->{setBackgroundFrameAnchor(0f,0f);setOverlayFrameAnchor(0f,0f)}
            }
        }.build()
        override fun getOverlaySettings(presentationTimeUs:Long)=placement
        override fun getBitmap(presentationTimeUs:Long):Bitmap{
            val text=textAt(presentationTimeUs)
            if(text==last&&bitmap!=null)return bitmap!!
            // Fixed bounded width, measured height; transparent pixel when inactive.
            val next=if(text.isEmpty())Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888) else draw(text)
            last=text;bitmap=next
            return next
        }
        private fun draw(text:String):Bitmap {
            val w=(width*.88f).roundToInt().coerceAtLeast(32)
            val pad=(height*.012f).roundToInt().coerceAtLeast(4)
            val maxH=(height*.28f).roundToInt().coerceAtLeast(32)
            val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
                color=when(captionStyle.color){CaptionColor.WHITE->Color.WHITE;CaptionColor.YELLOW->Color.rgb(255,225,80);CaptionColor.BLACK->Color.BLACK}
                val family=when(captionStyle.font){CaptionFont.SANS->"sans-serif";CaptionFont.SERIF->"serif";CaptionFont.MONO->"monospace"}
                typeface=Typeface.create(family,if(captionStyle.bold)Typeface.BOLD else Typeface.NORMAL)
                textSize=(height*captionStyle.sizePercent/100f).coerceAtLeast(10f)
                if(!captionStyle.background)setShadowLayer(2f,0f,1f,if(captionStyle.color==CaptionColor.BLACK)Color.WHITE else Color.BLACK)
            }
            fun layout()=StaticLayout.Builder.obtain(text,0,text.length,paint,(w-2*pad).coerceAtLeast(8))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).build()
            var layout=layout()
            while(layout.height+2*pad>maxH&&paint.textSize>6f){paint.textSize=(paint.textSize*.85f).coerceAtLeast(6f);layout=layout()}
            check(layout.height+2*pad<=maxH){"Caption too long for output canvas"}
            val h=layout.height+2*pad
            val image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(image)
            if(captionStyle.background){
                val bg=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=if(captionStyle.color==CaptionColor.BLACK)0xDFFFFFFF.toInt() else 0xCC000000.toInt()}
                canvas.drawRoundRect(RectF(0f,0f,w.toFloat(),h.toFloat()),pad.toFloat(),pad.toFloat(),bg)
            }
            canvas.translate(pad.toFloat(),pad.toFloat());layout.draw(canvas)
            return image
        }
        override fun release(){try{super.release()}finally{bitmap=null;last=null}}
    }
}
