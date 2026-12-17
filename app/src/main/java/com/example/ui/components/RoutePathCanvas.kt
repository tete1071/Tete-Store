package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackPointEntity
import com.example.ui.theme.LocalCockpitAccents
import kotlin.math.max

@Composable
fun RoutePathCanvas(
    points: List<TrackPointEntity>,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Rota izi, yol kaydı başlatıldığında burada çizilir."
) {
    val accents = LocalCockpitAccents.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle cockpit radar grid
            val step = 32.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            var x = step
            while (x < size.width) {
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f,
                    pathEffect = dash
                )
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f,
                    pathEffect = dash
                )
                y += step
            }

            if (points.isEmpty()) return@Canvas

            val pad = 24.dp.toPx()
            val drawW = max(1f, size.width - pad * 2f)
            val drawH = max(1f, size.height - pad * 2f)

            val minLat = points.minOf { it.latitude }
            val maxLat = points.maxOf { it.latitude }
            val minLon = points.minOf { it.longitude }
            val maxLon = points.maxOf { it.longitude }

            val latSpan = max(maxLat - minLat, 0.0004)
            val lonSpan = max(maxLon - minLon, 0.0004)

            val scale = minOf(drawW / lonSpan.toFloat(), drawH / latSpan.toFloat())
            val offsetX = (size.width - lonSpan.toFloat() * scale) / 2f
            val offsetY = (size.height - latSpan.toFloat() * scale) / 2f

            fun toOffset(pt: TrackPointEntity): Offset {
                val px = offsetX + ((pt.longitude - minLon).toFloat() * scale)
                val py = size.height - offsetY - ((pt.latitude - minLat).toFloat() * scale)
                return Offset(px, py)
            }

            if (points.size == 1) {
                val single = toOffset(points.first())
                drawCircle(color = accents.cyan.copy(alpha = 0.25f), radius = 16.dp.toPx(), center = single)
                drawCircle(color = accents.cyan, radius = 6.dp.toPx(), center = single)
                return@Canvas
            }

            for (i in 0 until points.lastIndex) {
                val p1 = points[i]
                val p2 = points[i + 1]
                val segColor = speedSegmentColor(
                    speed = (p1.speedKmh + p2.speedKmh) / 2f,
                    emerald = accents.emerald,
                    cyan = accents.cyan,
                    amber = accents.amber,
                    coral = accents.coral
                )
                drawLine(
                    color = segColor,
                    start = toOffset(p1),
                    end = toOffset(p2),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val startOffset = toOffset(points.first())
            val endOffset = toOffset(points.last())

            // Start marker
            drawCircle(color = accents.emerald, radius = 6.dp.toPx(), center = startOffset)
            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = startOffset)

            // Current/End marker
            drawCircle(color = accents.cyan.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = endOffset)
            drawCircle(color = accents.cyan, radius = 6.dp.toPx(), center = endOffset)
            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = endOffset)
        }

        if (points.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Route,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun speedSegmentColor(
    speed: Float,
    emerald: Color,
    cyan: Color,
    amber: Color,
    coral: Color
): Color = when {
    speed < 45f -> emerald
    speed < 90f -> cyan
    speed < 125f -> amber
    else -> coral
}
