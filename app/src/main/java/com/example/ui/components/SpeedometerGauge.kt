package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
            .aspectRatio(1.16f),
        contentAlignment = Alignment.Center
    ) {
        val compactDial = min(maxWidth.value, maxHeight.value) < 230f
        val speedFontSize = if (compactDial) 50.sp else 68.sp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val strokeWidth = size.minDimension * 0.072f
            val diameter = size.minDimension - strokeWidth * 1.45f
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f + size.minDimension * 0.045f
            )
            val arcSize = Size(diameter, diameter)
            val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
            val startAngle = 145f
            val totalSweep = 250f

            // Atmospheric inner radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = if (isOverLimit) 0.20f else 0.12f),
                        activeAccent.copy(alpha = 0.03f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = diameter * 0.54f
                ),
                radius = diameter * 0.54f,
                center = center
            )

            // Outer hairline bezel arc
            val bezelPadding = strokeWidth * 0.68f
            drawArc(
                color = onSurfaceMuted.copy(alpha = 0.16f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(topLeft.x - bezelPadding, topLeft.y - bezelPadding),
                size = Size(diameter + bezelPadding * 2f, diameter + bezelPadding * 2f),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Background arc track
            drawArc(
                color = trackBg.copy(alpha = 0.55f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Subtle inner guide ring
            val innerGuideInset = strokeWidth * 1.65f
            drawCircle(
                color = onSurfaceMuted.copy(alpha = 0.09f),
                radius = diameter / 2f - innerGuideInset,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Active speed halo + gradient arc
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
                // Soft glow under active arc
                drawArc(
                    color = activeAccent.copy(alpha = 0.24f),
                    startAngle = startAngle,
                    sweepAngle = progressSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.55f, cap = StrokeCap.Round)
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

            // Major & minor tick marks around the gauge
            val outerTickRadius = diameter / 2f - strokeWidth * 0.85f
            val tickCount = 44
            for (i in 0..tickCount) {
                val valueAtTick = (i.toFloat() / tickCount) * maxGaugeSpeed
                val angleDeg = startAngle + (i.toFloat() / tickCount) * totalSweep
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val isMedium = i % 2 == 0 && !isMajor
                val tickLen = when {
                    isMajor -> (size.minDimension * 0.048f).coerceIn(8.dp.toPx(), 15.dp.toPx())
                    isMedium -> (size.minDimension * 0.030f).coerceIn(5.dp.toPx(), 9.dp.toPx())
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
                        isRedZone && isMajor -> accents.coral.copy(alpha = 0.50f)
                        isMajor -> onSurface.copy(alpha = 0.45f)
                        else -> onSurfaceMuted.copy(alpha = 0.24f)
                    },
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Crisp numeric dial labels (0, 40, 80, 120, 160, 200)
            val labelRadius = outerTickRadius - (size.minDimension * 0.115f).coerceIn(22.dp.toPx(), 34.dp.toPx())
            labelPaint.textSize = (size.minDimension * 0.046f).coerceIn(10.sp.toPx(), 13.5.sp.toPx())
            val labelOffsetY = (labelPaint.descent() + labelPaint.ascent()) / 2f
            for (v in 0..200 step 40) {
                val angleDeg = startAngle + (v.toFloat() / maxGaugeSpeed) * totalSweep
                val rad = angleDeg * (PI / 180.0)
                val lx = center.x + (labelRadius * cos(rad)).toFloat()
                val ly = center.y + (labelRadius * sin(rad)).toFloat() - labelOffsetY
                val passed = v <= animatedSpeed
                labelPaint.color = when {
                    passed && isOverLimit -> accents.coral.toArgb()
                    passed -> accents.cyan.toArgb()
                    v >= 160 -> accents.coral.copy(alpha = 0.65f).toArgb()
                    else -> onSurfaceMuted.copy(alpha = 0.62f).toArgb()
                }
                drawContext.canvas.nativeCanvas.drawText(v.toString(), lx, ly, labelPaint)
            }

            // Speed limit marker notch
            if (speedLimitKmh in 1..220) {
                val limitDeg = startAngle + (speedLimitKmh.toFloat() / maxGaugeSpeed) * totalSweep
                val limitRad = limitDeg * (PI / 180.0)
                val innerLim = outerTickRadius - strokeWidth * 0.9f
                val outerLim = outerTickRadius + strokeWidth * 0.72f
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

            // Needle pointer reaching from just outside the center readout to the inner tick arc
            val needleAngleRad = (startAngle + progressSweep) * (PI / 180.0)
            val needleStartRadius = diameter * 0.25f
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
                color = needleColor.copy(alpha = 0.28f),
                start = needleStart,
                end = needleTip,
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = needleColor,
                start = needleStart,
                end = needleTip,
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Small luminous bead at tip
            drawCircle(
                color = Color.White,
                radius = 2.2.dp.toPx(),
                center = needleTip
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 14.dp)
        ) {
            Surface(
                color = when {
                    isOverLimit -> accents.coral.copy(alpha = 0.24f)
                    isTracking -> accents.emerald.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                },
                shape = CircleShape
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp)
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
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            isOverLimit -> accents.coral
                            isTracking -> accents.emerald
                            else -> onSurfaceMuted
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "${speedKmh.roundToInt()}",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = speedFontSize,
                lineHeight = speedFontSize,
                color = if (isOverLimit) accents.coral else MaterialTheme.colorScheme.onSurface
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
                fontWeight = FontWeight.SemiBold,
                color = if (isOverLimit) accents.coral else activeAccent
            )
        }
    }
}
