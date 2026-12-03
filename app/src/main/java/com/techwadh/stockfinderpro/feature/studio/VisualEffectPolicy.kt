package com.techwadh.stockfinderpro.feature.studio

enum class SceneTransition(val label:String){ CUT("Cut"), DIP_BLACK("Fade through black"), DISSOLVE("Cross-dissolve") }
enum class ZoomMotion(val label:String){ OFF("Off"), IN("Zoom in"), OUT("Zoom out") }
data class VisualEffectSettings(
    val transition:SceneTransition=SceneTransition.CUT,val fadeMs:Long=500,
    val intro:Boolean=false,val outro:Boolean=false,val zoom:ZoomMotion=ZoomMotion.OFF,
    val zoomPercent:Int=10,val brightness:Int=0,val contrast:Int=0,val saturation:Int=0
){
    init {
        require(fadeMs in 100L..2000L&&zoomPercent in 0..30)
        require(brightness in -50..50&&contrast in -50..50&&saturation in -100..100)
    }
    val active get()=transition!=SceneTransition.CUT||intro||outro||zoom!=ZoomMotion.OFF||brightness!=0||contrast!=0||saturation!=0
}
internal object VisualEffectPolicy {
    data class Frame(val index:Int,val offsetUs:Long,val lengthUs:Long,val gain:Float,val zoom:Float)
    /** Global video timeline, using actual prepared segment lengths; no overlap or retiming. */
    class Schedule(lengthsMs:List<Long>,private val settings:VisualEffectSettings){
        private val lengths=lengthsMs.map{require(it in 1L..600000L);it*1000L}
        private val ends=lengths.runningFold(0L){sum,length->sum+length}.drop(1)
        init{require(lengths.isNotEmpty()&&ends.last()<=600_000_000L)}
        val totalUs=ends.last()
        fun frame(timeUs:Long):Frame{
            val time=timeUs.coerceIn(0L,totalUs)
            val i=ends.indexOfFirst{time<it}.takeIf{it>=0}?:lengths.lastIndex
            val start=if(i==0)0L else ends[i-1]
            val length=lengths[i]
            val local=(time-start).coerceIn(0L,length)
            val fade=minOf(settings.fadeMs*1000L,length/2).coerceAtLeast(1L)
            val fadeIn=if(i==0)settings.intro else settings.transition==SceneTransition.DIP_BLACK
            val fadeOut=if(i==lengths.lastIndex)settings.outro else settings.transition==SceneTransition.DIP_BLACK
            val a=if(fadeIn)(local.toDouble()/fade).coerceIn(0.0,1.0) else 1.0
            val b=if(fadeOut)((length-local).toDouble()/fade).coerceIn(0.0,1.0) else 1.0
            val fraction=local.toDouble()/length
            val motion=when(settings.zoom){ZoomMotion.OFF->0.0;ZoomMotion.IN->fraction;ZoomMotion.OUT->1-fraction}
            return Frame(i,local,length,minOf(a,b).toFloat(),(1+motion*settings.zoomPercent/100.0).toFloat())
        }
    }
}
