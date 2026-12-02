package com.techwadh.stockfinderpro.core.media

object PlayerLayoutPolicy {
    fun autoFullscreen(landscape:Boolean,width:Float,height:Float):Boolean =
        landscape || (width>0f && height>0f && (width>height || height<420f))

    fun expanded(requested:Boolean,landscape:Boolean,width:Float,height:Float):Boolean =
        requested || autoFullscreen(landscape,width,height)
}
