package com.techwadh.stockfinderpro.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared design tokens; preserve system font scaling and native font fallback. */
internal object PremiumTokens {
    val cardRadius=18.dp
    val pageGutter=16.dp
    val sectionGap=12.dp
    val shapes=Shapes(extraSmall=RoundedCornerShape(6.dp),small=RoundedCornerShape(10.dp),
        medium=RoundedCornerShape(14.dp),large=RoundedCornerShape(20.dp),extraLarge=RoundedCornerShape(28.dp))
    private val base=Typography()
    val typography=Typography(
        displayLarge=base.displayLarge,displayMedium=base.displayMedium,displaySmall=base.displaySmall,
        headlineLarge=base.headlineLarge.copy(fontWeight=FontWeight.SemiBold),
        headlineMedium=base.headlineMedium.copy(fontWeight=FontWeight.SemiBold),
        headlineSmall=base.headlineSmall.copy(fontWeight=FontWeight.SemiBold,letterSpacing=(-0.4).sp),
        titleLarge=base.titleLarge.copy(fontWeight=FontWeight.SemiBold,letterSpacing=(-0.2).sp),
        titleMedium=base.titleMedium.copy(fontWeight=FontWeight.SemiBold),
        titleSmall=base.titleSmall.copy(fontWeight=FontWeight.Medium),
        bodyLarge=base.bodyLarge,bodyMedium=base.bodyMedium,bodySmall=base.bodySmall,
        labelLarge=base.labelLarge.copy(fontWeight=FontWeight.SemiBold),
        labelMedium=base.labelMedium.copy(fontWeight=FontWeight.Medium),labelSmall=base.labelSmall)
}
internal object PremiumLayoutPolicy {
    fun useRail(widthDp:Int,heightDp:Int)=widthDp>=720&&heightDp>=400
    fun compactHeight(heightDp:Int)=heightDp<520
    fun fraction(ready:Int,count:Int)=if(count<=0)0f else (ready.toFloat()/count).coerceIn(0f,1f)
    fun selectedScroll(current:Int,viewport:Int,itemStart:Int,itemEnd:Int,maxScroll:Int):Int{
        if(viewport<=0)return current.coerceIn(0,maxScroll.coerceAtLeast(0))
        val target=when{
            itemStart<current->itemStart
            itemEnd>current+viewport->itemEnd-viewport
            else->current
        }
        return target.coerceIn(0,maxScroll.coerceAtLeast(0))
    }
}
