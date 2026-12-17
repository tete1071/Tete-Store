package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SpeedometerGauge(
    speedKmh: Float,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int = 0,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant

    val maxGaugeSpeed = 220f
    val clampedSpeed = speedKmh.coerceIn(0f, maxGaugeSpeed)
    val isOverLimit = speedLimitKmh > 0 && speedKmh > speedLimitKmh
    val animatedSpeed by animateFloatAsState(
        targetValue = clampedSpeed,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "speed_gauge_anim"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.18f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            val strokeWidth = size.minDimension * 0.085f
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f + size.minDimension * 0.04f
            )
            val arcSize = Size(diameter, diameter)
            val startAngle = 150f
            val totalSweep = 240f

            // Background arc
            drawArc(
                color = trackBg.copy(alpha = 0.65f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active speed gradient arc
            val progressSweep = (animatedSpeed / maxGaugeSpeed) * totalSweep
            if (progressSweep > 0.5f) {
                val activeBrush = if (isOverLimit) {
                    Brush.sweepGradient(
                        0.0f to accents.amber,
                        0.5f to accents.coral,
                        1.0f to accents.coral
                    )
                } else {
                    Brush.sweepGradient(
                        0.0f to accents.emerald,
                        0.45f to accents.cyan,
                        0.75f to accents.amber,
                        1.0f to accents.coral
                    )
                }
                drawArc(
                    brush = activeBrush,
                    startAngle = startAngle,
                    sweepAngle = progressSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Tick marks around the gauge
            val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
            val outerTickRadius = diameter / 2f - strokeWidth * 0.95f
            val tickCount = 22
            for (i in 0..tickCount) {
                val angleDeg = startAngle + (i.toFloat() / tickCount) * totalSweep
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 2 == 0
                val innerR = outerTickRadius - if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                val startPt = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                )
                val endPt = Offset(
                    center.x + (outerTickRadius * cos(rad)).toFloat(),
                    center.y + (outerTickRadius * sin(rad)).toFloat()
                )
                val tickPassed = (i.toFloat() / tickCount) * maxGaugeSpeed <= animatedSpeed
                drawLine(
                    color = when {
                        tickPassed && isOverLimit -> accents.coral
                        tickPassed -> accents.cyan
                        else -> onSurfaceMuted.copy(alpha = 0.35f)
                    },
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Speed limit marker tick if enabled
            if (speedLimitKmh in 1..220) {
                val limitDeg = startAngle + (speedLimitKmh.toFloat() / maxGaugeSpeed) * totalSweep
                val limitRad = limitDeg * (PI / 180.0)
                val innerLim = outerTickRadius - 18.dp.toPx()
                val outerLim = outerTickRadius + 4.dp.toPx()
                drawLine(
                    color = accents.coral,
                    start = Offset(
                        center.x + (innerLim * cos(limitRad)).toFloat(),
                        center.y + (innerLim * sin(limitRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerLim * cos(limitRad)).toFloat(),
                        center.y + (outerLim * sin(limitRad)).toFloat()
                    ),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Needle pointer
            val needleAngleRad = (startAngle + progressSweep) * (PI / 180.0)
            val needleLen = diameter / 2f - strokeWidth * 1.35f
            val needleTip = Offset(
                center.x + (needleLen * cos(needleAngleRad)).toFloat(),
                center.y + (needleLen * sin(needleAngleRad)).toFloat()
            )
            drawLine(
                color = if (isOverLimit || animatedSpeed > 120f) accents.coral else accents.cyan,
                start = center,
                end = needleTip,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = onSurface,
                radius = 5.dp.toPx(),
                center = center
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Surface(
                color = when {
                    isOverLimit -> accents.coral.copy(alpha = 0.24f)
                    isTracking -> accents.emerald.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                shape = CircleShape
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(
                            color = when {
                                isOverLimit -> accents.coral
                                isTracking -> accents.emerald
                                else -> onSurfaceMuted
                            }
                        )
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = when {
                            isOverLimit -> "LİMİT AŞILDI ($speedLimitKmh)"
                            isTracking -> stringResource(R.string.recording_active)
                            else -> stringResource(R.string.recording_idle)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isOverLimit -> accents.coral
                            isTracking -> accents.emerald
                            else -> onSurfaceMuted
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "${speedKmh.roundToInt()}",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 62.sp,
                color = if (isOverLimit) accents.coral else MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = when {
                    speedLimitKmh > 0 && isAutoSpeed -> "km/s • ARAÇ • LİMİT $speedLimitKmh"
                    speedLimitKmh > 0 -> "km/s • LİMİT $speedLimitKmh"
                    isAutoSpeed -> "km/s • ARAÇ VERİSİ"
                    else -> stringResource(R.string.speed_unit_kmh)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (isOverLimit) accents.coral else accents.cyan
            )
        }
    }
}
