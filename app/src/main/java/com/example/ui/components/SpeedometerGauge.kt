package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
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

    // Subtle breathing glow tied to driving state / limit breach
    val pulseTransition = rememberInfiniteTransition(label = "dial_pulse")
    val breath by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isOverLimit) 720 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dial_breath"
    )

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val activeAccent = if (isOverLimit) accents.coral else accents.cyan

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.06f),
        contentAlignment = Alignment.Center
    ) {
        val compactDial = min(maxWidth.value, maxHeight.value) < 230f
        val speedFontSize = if (compactDial) 54.sp else 78.sp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            val strokeWidth = size.minDimension * 0.074f
            val diameter = size.minDimension - strokeWidth * 1.25f
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f + size.minDimension * 0.032f
            )
            val arcSize = Size(diameter, diameter)
            val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
            val outerR = diameter / 2f
            val startAngle = 145f
            val totalSweep = 250f

            // 1. Deep 3D cockpit bowl backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF101924).copy(alpha = 0.88f),
                        Color(0xFF060B11).copy(alpha = 0.94f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR + strokeWidth * 0.8f
                ),
                radius = outerR + strokeWidth * 0.8f,
                center = center
            )

            // 2. Breathing radial speed aura
            val speedEnergy = (animatedSpeed / 140f).coerceIn(0f, 1f)
            val haloAlpha = ((if (isOverLimit) 0.24f else 0.12f + speedEnergy * 0.14f) * breath)
                .coerceIn(0.08f, 0.34f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = haloAlpha),
                        activeAccent.copy(alpha = haloAlpha * 0.28f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR * 1.12f
                ),
                radius = outerR * 1.12f,
                center = center
            )

            // 3. Subtle brushed metallic outer bezel ring
            val bezelPadding = strokeWidth * 0.72f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.26f),
                        activeAccent.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.05f),
                        activeAccent.copy(alpha = 0.22f)
                    ),
                    start = Offset(center.x - outerR, center.y - outerR),
                    end = Offset(center.x + outerR, center.y + outerR)
                ),
                radius = outerR + bezelPadding,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )

            // 4. Segmented speed-zone outer hairline arc (Eco / Cruise / Sport / Redline)
            val zoneInset = bezelPadding * 0.56f
            val zoneTopLeft = Offset(topLeft.x - zoneInset, topLeft.y - zoneInset)
            val zoneSize = Size(diameter + zoneInset * 2f, diameter + zoneInset * 2f)
            val zoneStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Butt)
            val zones = listOf(
                Triple(0f, 90f, accents.emerald.copy(alpha = 0.42f)),
                Triple(92f, 130f, accents.cyan.copy(alpha = 0.45f)),
                Triple(132f, 160f, accents.amber.copy(alpha = 0.52f)),
                Triple(162f, 220f, accents.coral.copy(alpha = 0.62f))
            )
            zones.forEach { (from, to, color) ->
                val aStart = startAngle + (from / maxGaugeSpeed) * totalSweep
                val aSweep = ((to - from) / maxGaugeSpeed) * totalSweep
                drawArc(
                    color = color,
                    startAngle = aStart,
                    sweepAngle = aSweep,
                    useCenter = false,
                    topLeft = zoneTopLeft,
                    size = zoneSize,
                    style = zoneStroke
                )
            }

            // 5. Recessed background arc track + soft inner glass reflection
            drawArc(
                color = trackBg.copy(alpha = 0.48f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    startY = center.y - outerR * 0.85f,
                    endY = center.y
                ),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(topLeft.x + strokeWidth * 1.15f, topLeft.y + strokeWidth * 1.15f),
                size = Size(diameter - strokeWidth * 2.3f, diameter - strokeWidth * 2.3f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // 6. Active speed halo + gradient arc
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
                        0.42f to accents.cyan,
                        0.72f to accents.amber,
                        1.0f to accents.coral
                    )
                }
                drawArc(
                    color = activeAccent.copy(alpha = 0.28f),
                    startAngle = startAngle,
                    sweepAngle = progressSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.65f, cap = StrokeCap.Round)
                )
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

            // 7. Inner precision ring
            val innerRingRadius = outerR - strokeWidth * 1.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A111A).copy(alpha = 0.72f),
                        Color(0xFF04080D).copy(alpha = 0.35f)
                    ),
                    center = center,
                    radius = innerRingRadius
                ),
                radius = innerRingRadius,
                center = center
            )
            drawCircle(
                color = activeAccent.copy(alpha = 0.14f),
                radius = innerRingRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // 8. Major & minor tick marks around the gauge
            val outerTickRadius = outerR - strokeWidth * 0.82f
            val tickCount = 44
            for (i in 0..tickCount) {
                val valueAtTick = (i.toFloat() / tickCount) * maxGaugeSpeed
                val angleDeg = startAngle + (i.toFloat() / tickCount) * totalSweep
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val isMedium = i % 2 == 0 && !isMajor
                val tickLen = when {
                    isMajor -> (size.minDimension * 0.052f).coerceIn(9.dp.toPx(), 16.dp.toPx())
                    isMedium -> (size.minDimension * 0.032f).coerceIn(5.dp.toPx(), 10.dp.toPx())
                    else -> (size.minDimension * 0.018f).coerceIn(3.dp.toPx(), 6.dp.toPx())
                }
                val innerR = outerTickRadius - tickLen
                val startPt = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                )
                val endPt = Offset(
                    center.x + (outerTickRadius * cos(rad)).toFloat(),
                    center.y + (outerTickRadius * sin(rad)).toFloat()
                )
                val tickPassed = valueAtTick <= animatedSpeed
                val isRedZone = valueAtTick >= 160f
                drawLine(
                    color = when {
                        tickPassed && isOverLimit -> accents.coral
                        tickPassed -> accents.cyan
                        isRedZone && isMajor -> accents.coral.copy(alpha = 0.65f)
                        isMajor -> Color.White.copy(alpha = 0.60f)
                        else -> onSurfaceMuted.copy(alpha = 0.28f)
                    },
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 2.4.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 9. Crisp numeric dial labels (0, 40, 80, 120, 160, 200)
            val labelRadius = outerTickRadius - (size.minDimension * 0.118f).coerceIn(22.dp.toPx(), 35.dp.toPx())
            labelPaint.textSize = (size.minDimension * 0.048f).coerceIn(10.5.sp.toPx(), 14.5.sp.toPx())
            val labelOffsetY = (labelPaint.descent() + labelPaint.ascent()) / 2f
            for (v in 0..200 step 40) {
                val angleDeg = startAngle + (v.toFloat() / maxGaugeSpeed) * totalSweep
                val rad = angleDeg * (PI / 180.0)
                val lx = center.x + (labelRadius * cos(rad)).toFloat()
                val ly = center.y + (labelRadius * sin(rad)).toFloat() - labelOffsetY
                val passed = v <= animatedSpeed
                labelPaint.color = when {
                    passed && isOverLimit -> accents.coral.toArgb()
                    passed -> Color.White.toArgb()
                    v >= 160 -> accents.coral.copy(alpha = 0.78f).toArgb()
                    else -> onSurfaceMuted.copy(alpha = 0.74f).toArgb()
                }
                drawContext.canvas.nativeCanvas.drawText(v.toString(), lx, ly, labelPaint)
            }

            // 10. Speed limit marker notch with glow
            if (speedLimitKmh in 1..220) {
                val limitDeg = startAngle + (speedLimitKmh.toFloat() / maxGaugeSpeed) * totalSweep
                val limitRad = limitDeg * (PI / 180.0)
                val innerLim = outerTickRadius - strokeWidth * 0.9f
                val outerLim = outerTickRadius + strokeWidth * 0.78f
                val limStart = Offset(
                    center.x + (innerLim * cos(limitRad)).toFloat(),
                    center.y + (innerLim * sin(limitRad)).toFloat()
                )
                val limEnd = Offset(
                    center.x + (outerLim * cos(limitRad)).toFloat(),
                    center.y + (outerLim * sin(limitRad)).toFloat()
                )
                drawLine(
                    color = accents.coral.copy(alpha = 0.35f),
                    start = limStart,
                    end = limEnd,
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accents.coral,
                    start = limStart,
                    end = limEnd,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 11. Floating luminous needle
            val needleAngleRad = (startAngle + progressSweep) * (PI / 180.0)
            val needleStartRadius = diameter * 0.255f
            val needleEndRadius = outerTickRadius - 2.dp.toPx()
            val needleStart = Offset(
                center.x + (needleStartRadius * cos(needleAngleRad)).toFloat(),
                center.y + (needleStartRadius * sin(needleAngleRad)).toFloat()
            )
            val needleTip = Offset(
                center.x + (needleEndRadius * cos(needleAngleRad)).toFloat(),
                center.y + (needleEndRadius * sin(needleAngleRad)).toFloat()
            )
            val needleColor = if (isOverLimit || animatedSpeed > 140f) accents.coral else activeAccent
            drawLine(
                color = needleColor.copy(alpha = 0.32f),
                start = needleStart,
                end = needleTip,
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = needleColor,
                start = needleStart,
                end = needleTip,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White,
                radius = 2.6.dp.toPx(),
                center = needleTip
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Surface(
                color = when {
                    isOverLimit -> accents.coral.copy(alpha = 0.26f)
                    isTracking -> accents.emerald.copy(alpha = 0.18f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                },
                shape = CircleShape
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.5.dp)
                ) {
                    Canvas(modifier = Modifier.size(7.dp)) {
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
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isOverLimit -> accents.coral
                            isTracking -> accents.emerald
                            else -> onSurface
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "${speedKmh.roundToInt()}",
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedFontSize,
                    lineHeight = speedFontSize,
                    letterSpacing = (-1.5).sp,
                    color = if (isOverLimit) accents.coral else Color.White,
                    fontFeatureSettings = "tnum"
                )
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = when {
                    speedLimitKmh > 0 && isAutoSpeed -> "km/s • ARAÇ • LİMİT $speedLimitKmh"
                    speedLimitKmh > 0 -> "km/s • LİMİT $speedLimitKmh"
                    isAutoSpeed -> "km/s • ARAÇ VERİSİ"
                    else -> stringResource(R.string.speed_unit_kmh)
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = if (isOverLimit) accents.coral else activeAccent
            )
        }
    }
}
