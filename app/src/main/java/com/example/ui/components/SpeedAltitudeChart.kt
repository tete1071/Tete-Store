package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackPointEntity
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun SpeedAltitudeChart(
    points: List<TrackPointEntity>,
    selectedIndex: Int?,
    speedLimitKmh: Int,
    onSelectPointIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    if (points.size < 2) return

    val activeIdx = (selectedIndex ?: points.lastIndex).coerceIn(0, points.lastIndex)
    val activePoint = points[activeIdx]
    val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("tr-TR"))

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hız & Rakım Profili",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = accents.cyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${activePoint.speedKmh.roundToInt()} km/s • ${activePoint.altitudeMeters.roundToInt()} m • ${timeFormatter.format(Date(activePoint.timestampMillis))}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = accents.cyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "● Hız (km/s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.cyan
                )
                Text(
                    text = "● Rakım (m)",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.amber
                )
                if (speedLimitKmh > 0) {
                    Text(
                        text = "-- Limit $speedLimitKmh",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.coral
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val idx = (ratio * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
                            onSelectPointIndex(idx)
                        }
                    }
                    .pointerInput(points.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val idx = (ratio * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
                            onSelectPointIndex(idx)
                        }
                    }
            ) {
                val maxSpeed = max(
                    points.maxOf { it.speedKmh },
                    max(speedLimitKmh.toFloat(), 60f)
                )
                val minAlt = points.minOf { it.altitudeMeters }
                val maxAlt = points.maxOf { it.altitudeMeters }
                val altSpan = max(maxAlt - minAlt, 10.0)

                val altPath = Path()
                val altFillPath = Path()
                val speedPath = Path()

                points.forEachIndexed { idx, pt ->
                    val x = (idx.toFloat() / points.lastIndex) * size.width
                    val altNorm = ((pt.altitudeMeters - minAlt) / altSpan).toFloat().coerceIn(0f, 1f)
                    val altY = size.height - 10f - altNorm * (size.height * 0.48f)

                    val speedNorm = (pt.speedKmh / maxSpeed).coerceIn(0f, 1f)
                    val speedY = size.height - 10f - speedNorm * (size.height - 20f)

                    if (idx == 0) {
                        altPath.moveTo(x, altY)
                        altFillPath.moveTo(x, size.height)
                        altFillPath.lineTo(x, altY)
                        speedPath.moveTo(x, speedY)
                    } else {
                        altPath.lineTo(x, altY)
                        altFillPath.lineTo(x, altY)
                        speedPath.lineTo(x, speedY)
                    }
                    if (idx == points.lastIndex) {
                        altFillPath.lineTo(x, size.height)
                        altFillPath.close()
                    }
                }

                // Altitude area + line
                drawPath(
                    path = altFillPath,
                    brush = Brush.verticalGradient(
                        listOf(accents.amber.copy(alpha = 0.25f), Color.Transparent)
                    )
                )
                drawPath(
                    path = altPath,
                    color = accents.amber.copy(alpha = 0.75f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Speed limit threshold dashed line
                if (speedLimitKmh > 0) {
                    val limitNorm = (speedLimitKmh / maxSpeed).coerceIn(0f, 1f)
                    val limitY = size.height - 10f - limitNorm * (size.height - 20f)
                    drawLine(
                        color = accents.coral.copy(alpha = 0.7f),
                        start = Offset(0f, limitY),
                        end = Offset(size.width, limitY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }

                // Speed curve
                drawPath(
                    path = speedPath,
                    color = accents.cyan,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active scrubber line & dot
                val selX = (activeIdx.toFloat() / points.lastIndex) * size.width
                val selSpeedNorm = (activePoint.speedKmh / maxSpeed).coerceIn(0f, 1f)
                val selSpeedY = size.height - 10f - selSpeedNorm * (size.height - 20f)

                drawLine(
                    color = Color.White.copy(alpha = 0.65f),
                    start = Offset(selX, 0f),
                    end = Offset(selX, size.height),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawCircle(
                    color = accents.amber,
                    radius = 6.dp.toPx(),
                    center = Offset(selX, selSpeedY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.5.dp.toPx(),
                    center = Offset(selX, selSpeedY)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Grafiğe dokunup sürükleyerek rota üzerindeki hızı ve rakımı inceleyin",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
