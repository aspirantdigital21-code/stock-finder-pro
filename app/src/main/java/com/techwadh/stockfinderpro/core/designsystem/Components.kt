package com.techwadh.stockfinderpro.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.feature.workspace.Destination

@Composable
fun DestinationGlyph(destination: Destination, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        val stroke = 1.8f * u
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, p(x1,y1), p(x2,y2), stroke, StrokeCap.Round)
        fun rect(x: Float,y: Float,w: Float,h: Float) =
            drawRoundRect(color, p(x,y), Size(w*u,h*u), CornerRadius(2*u), style=Stroke(stroke))
        when (destination) {
            Destination.EXPLORE -> {
                drawCircle(color, 9*u, p(12f,12f), style=Stroke(stroke))
                val path = Path().apply { moveTo(16*u,8*u); lineTo(13*u,13*u); lineTo(8*u,16*u); lineTo(11*u,11*u); close() }
                drawPath(path,color,style=Stroke(stroke))
            }
            Destination.SEARCH -> {
                drawCircle(color,6.5f*u,p(10f,10f),style=Stroke(stroke));line(15f,15f,21f,21f)
            }
            Destination.STUDIO -> {
                rect(3f,8f,18f,13f); line(3f,12f,21f,12f)
                line(3f,8f,19f,3f); line(8f,7f,11f,10f); line(15f,5f,18f,8f)
                line(10f,15f,15f,17f); line(15f,17f,10f,19f); line(10f,19f,10f,15f)
            }
            Destination.LIBRARY -> {
                rect(3f,5f,18f,15f); line(3f,9f,21f,9f); line(7f,15f,17f,15f)
            }
            Destination.TRANSFERS -> {
                line(12f,3f,12f,15f); line(7f,10f,12f,15f); line(17f,10f,12f,15f)
                line(4f,16f,4f,21f); line(4f,21f,20f,21f); line(20f,21f,20f,16f)
            }
            Destination.SETTINGS -> {
                drawCircle(color, 4*u, p(12f,12f), style=Stroke(stroke))
                drawCircle(color, 8*u, p(12f,12f), style=Stroke(stroke))
                for (i in 0 until 8) {
                    val angle = i * Math.PI / 4
                    val x = kotlin.math.cos(angle).toFloat()
                    val y = kotlin.math.sin(angle).toFloat()
                    line(12+8*x,12+8*y,12+10*x,12+10*y)
                }
            }
        }
    }
}

@Composable
fun WorkspaceCard(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(PremiumTokens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant.copy(alpha=0.55f))) {
        Column(Modifier.padding(if(compact) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(if(compact) 4.dp else 8.dp), content = content)
    }
}

@Composable
fun EmptyWorkspace(destination: Destination, title: String, description: String) {
    WorkspaceCard {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            DestinationGlyph(destination, MaterialTheme.colorScheme.primary, Modifier.size(40.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun PlannedRow(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
