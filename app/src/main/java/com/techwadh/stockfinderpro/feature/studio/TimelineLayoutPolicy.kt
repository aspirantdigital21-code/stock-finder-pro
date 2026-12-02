package com.techwadh.stockfinderpro.feature.studio

import kotlin.math.roundToInt

internal object TimelineLayoutPolicy {
    const val TILE_DP=112
    const val GAP_DP=8
    data class Position(val item:Int,val offsetMs:Long)
    fun dropIndex(from:Int,deltaPx:Float,pitchPx:Float,count:Int):Int {
        require(count>0&&from in 0 until count&&pitchPx>0&&pitchPx.isFinite())
        if(!deltaPx.isFinite())return from
        return (from+(deltaPx/pitchPx).coerceIn(-count.toFloat(),count.toFloat()).roundToInt()).coerceIn(0,count-1)
    }
    fun locate(lengths:List<Long>,positionMs:Long):Position {
        require(lengths.isNotEmpty()&&lengths.all{it>0})
        var remaining=positionMs.coerceIn(0L,lengths.sum()-1)
        lengths.forEachIndexed{i,length->
            if(remaining<length)return Position(i,remaining)
            remaining-=length
        }
        error("Invalid timeline")
    }
    fun absolute(lengths:List<Long>,item:Int,offsetMs:Long):Long {
        require(lengths.isNotEmpty()&&lengths.all{it>0}&&item in lengths.indices)
        return lengths.take(item).sum()+offsetMs.coerceIn(0L,lengths[item])
    }
}
