package com.techwadh.stockfinderpro.feature.library

internal object AdvancedEditPolicy {
    fun dimensions(width:String,height:String):Pair<Int,Int>? {
        val w=width.toIntOrNull() ?: return null
        val h=height.toIntOrNull() ?: return null
        return (w to h).takeIf { w in 240..1920 && h in 240..1920 &&
            w%2==0 && h%2==0 && w.toLong()*h<=1920L*1080 }
    }
}
