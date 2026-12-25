package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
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
import com.example.data.local.SpeedometerStyle
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_GAUGE_SPEED = 220f

@Composable
fun SpeedometerGauge(
    speedKmh: Float,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int = 0,
    style: SpeedometerStyle = SpeedometerStyle.CLASSIC,
    minimalMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clampedSpeed = speedKmh.coerceIn(0f, MAX_GAUGE_SPEED)
    val isOverLimit = speedLimitKmh > 0 && speedKmh > speedLimitKmh
    val animatedSpeed by animateFloatAsState(
        targetValue = clampedSpeed,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "speed_gauge_anim"
    )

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

    when (style) {
        SpeedometerStyle.CLASSIC -> ClassicAnalogGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )

        SpeedometerStyle.DIGITAL -> DigitalMotorsportGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )

        SpeedometerStyle.SPORT -> SportTwinArcGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )

        SpeedometerStyle.MINIMAL -> MinimalHudGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )
    }
}

@Composable
private fun ClassicAnalogGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val activeAccent = if (isOverLimit) accents.coral else accents.cyan

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.06f),
        contentAlignment = Alignment.Center
    ) {
        val compactDial = min(maxWidth.value, maxHeight.value) < 230f
        val speedFontSize = if (compactDial) 52.sp else if (minimalMode) 86.sp else 74.sp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            val strokeWidth = size.minDimension * 0.072f
            val diameter = size.minDimension - strokeWidth * 1.45f
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f + size.minDimension * 0.028f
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
            val bezelPadding = strokeWidth * 0.68f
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

            // 4. Segmented speed-zone outer hairline arc
            val zoneInset = bezelPadding * 0.54f
            val zoneTopLeft = Offset(topLeft.x - zoneInset, topLeft.y - zoneInset)
            val zoneSize = Size(diameter + zoneInset * 2f, diameter + zoneInset * 2f)
            val zoneStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Butt)
            val zones = listOf(
                Triple(0f, 90f, accents.emerald.copy(alpha = 0.42f)),
                Triple(92f, 130f, accents.cyan.copy(alpha = 0.45f)),
                Triple(132f, 160f, accents.amber.copy(alpha = 0.52f)),
                Triple(162f, MAX_GAUGE_SPEED, accents.coral.copy(alpha = 0.62f))
            )
            zones.forEach { (from, to, color) ->
                val aStart = startAngle + (from / MAX_GAUGE_SPEED) * totalSweep
                val aSweep = ((to - from) / MAX_GAUGE_SPEED) * totalSweep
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

            // 5. Recessed background arc track
            drawArc(
                color = trackBg.copy(alpha = 0.48f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // 6. Active speed halo + gradient arc
            val progressSweep = (animatedSpeed / MAX_GAUGE_SPEED) * totalSweep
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
                    style = Stroke(width = strokeWidth * 1.6f, cap = StrokeCap.Round)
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

            // 8. Tick marks
            val outerTickRadius = outerR - strokeWidth * 0.82f
            val tickCount = 44
            for (i in 0..tickCount) {
                val valueAtTick = (i.toFloat() / tickCount) * MAX_GAUGE_SPEED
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

            // 9. Numeric labels
            val labelRadius = outerTickRadius - (size.minDimension * 0.118f).coerceIn(22.dp.toPx(), 35.dp.toPx())
            labelPaint.textSize = (size.minDimension * 0.046f).coerceIn(10.sp.toPx(), 14.sp.toPx())
            val labelOffsetY = (labelPaint.descent() + labelPaint.ascent()) / 2f
            for (v in 0..200 step 40) {
                val angleDeg = startAngle + (v.toFloat() / MAX_GAUGE_SPEED) * totalSweep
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

            // 10. Speed limit marker notch
            if (speedLimitKmh in 1..220) {
                val limitDeg = startAngle + (speedLimitKmh.toFloat() / MAX_GAUGE_SPEED) * totalSweep
                val limitRad = limitDeg * (PI / 180.0)
                val innerLim = outerTickRadius - strokeWidth * 0.85f
                val outerLim = outerTickRadius + strokeWidth * 0.72f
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

            // 11. Floating needle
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

        GaugeCenterReadout(
            speedKmh = speedKmh,
            speedFontSize = speedFontSize,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            activeAccent = activeAccent,
            minimalMode = minimalMode,
            topPaddingDp = if (minimalMode) 6 else 10
        )
    }
}

@Composable
private fun DigitalMotorsportGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val activeAccent = if (isOverLimit) accents.coral else accents.cyan
    val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)
    val segments = 22

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.06f),
        contentAlignment = Alignment.Center
    ) {
        val compact = min(maxWidth.value, maxHeight.value) < 230f
        val speedFontSize = if (compact) 68.sp else if (minimalMode) 114.sp else 96.sp

        // Soft ambient glow panel behind LCD readout
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloAlpha = ((if (isOverLimit) 0.25f else 0.14f) * breath).coerceIn(0.08f, 0.30f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = haloAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.54f
                ),
                radius = size.minDimension * 0.54f,
                center = center
            )
            // Corner tech brackets
            val pad = size.minDimension * 0.08f
            val len = size.minDimension * 0.09f
            val stroke = 2.dp.toPx()
            val bracketColor = activeAccent.copy(alpha = 0.45f)
            // Top-left
            drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), strokeWidth = stroke, cap = StrokeCap.Round)
            // Top-right
            drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), strokeWidth = stroke, cap = StrokeCap.Round)
            // Bottom-left
            drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), strokeWidth = stroke, cap = StrokeCap.Round)
            // Bottom-right
            drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), strokeWidth = stroke, cap = StrokeCap.Round)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 12.dp else 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AnimatedVisibility(visible = !minimalMode || isOverLimit, enter = fadeIn(), exit = fadeOut()) {
                GaugeStatusPill(
                    isTracking = isTracking,
                    isOverLimit = isOverLimit,
                    speedLimitKmh = speedLimitKmh
                )
            }

            Spacer(modifier = Modifier.height(if (compact) 4.dp else 8.dp))

            // Segmented horizontal RPM-style speed bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 18.dp else 26.dp)
                    .widthIn(max = 320.dp)
            ) {
                val gap = 4.dp.toPx()
                val segWidth = (size.width - gap * (segments - 1)) / segments
                val litCount = (progress * segments).roundToInt()
                val limitRatio = (speedLimitKmh / MAX_GAUGE_SPEED).coerceIn(0f, 1f)

                for (i in 0 until segments) {
                    val frac = i.toFloat() / (segments - 1).coerceAtLeast(1)
                    val segHeight = size.height * (0.48f + frac * 0.52f)
                    val topY = size.height - segHeight
                    val leftX = i * (segWidth + gap)
                    val baseColor = when {
                        isOverLimit -> accents.coral
                        frac < 0.42f -> accents.emerald
                        frac < 0.68f -> accents.cyan
                        frac < 0.84f -> accents.amber
                        else -> accents.coral
                    }
                    val active = i < litCount && animatedSpeed > 0.5f
                    drawRoundRect(
                        color = if (active) baseColor else Color.White.copy(alpha = 0.09f),
                        topLeft = Offset(leftX, topY),
                        size = Size(segWidth, segHeight),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }

                if (speedLimitKmh in 1..220) {
                    val lx = limitRatio * size.width
                    drawLine(
                        color = accents.coral,
                        start = Offset(lx, -2.dp.toPx()),
                        end = Offset(lx, size.height + 2.dp.toPx()),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${speedKmh.roundToInt()}",
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedFontSize,
                    lineHeight = speedFontSize,
                    letterSpacing = (-2.5).sp,
                    color = if (isOverLimit) accents.coral else Color.White,
                    fontFeatureSettings = "tnum"
                )
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "km/s",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = activeAccent
                )
                if (!minimalMode && speedLimitKmh > 0) {
                    Surface(
                        color = if (isOverLimit) accents.coral.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, if (isOverLimit) accents.coral else Color.White.copy(alpha = 0.16f)),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "LİMİT $speedLimitKmh",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isOverLimit) accents.coral else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                if (!minimalMode && isAutoSpeed) {
                    Text(
                        text = "ARAÇ",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accents.emerald
                    )
                }
            }
        }
    }
}

@Composable
private fun SportTwinArcGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val sportRed = if (isOverLimit) accents.coral else Color(0xFFFF3B5C)
    val activeAccent = if (isOverLimit) accents.coral else accents.amber
    val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.06f),
        contentAlignment = Alignment.Center
    ) {
        val compact = min(maxWidth.value, maxHeight.value) < 230f
        val speedFontSize = if (compact) 56.sp else if (minimalMode) 92.sp else 78.sp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            val outerStroke = size.minDimension * 0.088f
            val innerStroke = size.minDimension * 0.028f
            val diameter = size.minDimension - outerStroke * 1.35f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f + size.minDimension * 0.025f)
            val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
            val outerR = diameter / 2f
            val startAngle = 135f
            val totalSweep = 270f

            // Carbon radial backing
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A0F14).copy(alpha = 0.85f),
                        Color(0xFF070A0F).copy(alpha = 0.96f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR + outerStroke * 0.72f
                ),
                radius = outerR + outerStroke * 0.72f,
                center = center
            )

            // Subtle breathing redline aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sportRed.copy(alpha = (0.12f + progress * 0.14f) * breath),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR * 1.05f
                ),
                radius = outerR * 1.05f,
                center = center
            )

            // Chunky segmented outer track (36 dashes)
            val segCount = 36
            val stepDeg = totalSweep / segCount
            val segSweep = stepDeg * 0.68f
            for (i in 0 until segCount) {
                val frac = i.toFloat() / (segCount - 1)
                val segAngle = startAngle + i * stepDeg
                val isRedZone = frac >= 0.68f
                val lit = frac <= progress && animatedSpeed > 0.5f
                val segColor = when {
                    lit && (isOverLimit || isRedZone) -> sportRed
                    lit && frac >= 0.45f -> accents.amber
                    lit -> accents.cyan
                    isRedZone -> sportRed.copy(alpha = 0.24f)
                    else -> Color.White.copy(alpha = 0.10f)
                }
                drawArc(
                    color = segColor,
                    startAngle = segAngle,
                    sweepAngle = segSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = outerStroke, cap = StrokeCap.Butt)
                )
            }

            // Secondary sleek inner twin-arc
            val innerInset = outerStroke * 1.05f
            val innerSize = Size(diameter - innerInset * 2f, diameter - innerInset * 2f)
            val innerTopLeft = Offset(topLeft.x + innerInset, topLeft.y + innerInset)
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = innerStroke, cap = StrokeCap.Round)
            )
            if (progress > 0.004f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to accents.cyan,
                        0.55f to accents.amber,
                        1.0f to sportRed
                    ),
                    startAngle = startAngle,
                    sweepAngle = progress * totalSweep,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                )
            }

            // Speed limit notch
            if (speedLimitKmh in 1..220) {
                val limRad = (startAngle + (speedLimitKmh / MAX_GAUGE_SPEED) * totalSweep) * (PI / 180.0)
                val rIn = outerR - innerInset - 6.dp.toPx()
                val rOut = outerR + outerStroke * 0.6f
                drawLine(
                    color = Color.White,
                    start = Offset(center.x + (rIn * cos(limRad)).toFloat(), center.y + (rIn * sin(limRad)).toFloat()),
                    end = Offset(center.x + (rOut * cos(limRad)).toFloat(), center.y + (rOut * sin(limRad)).toFloat()),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Aggressive glowing needle tip
            val needleRad = (startAngle + progress * totalSweep) * (PI / 180.0)
            val nStart = outerR * 0.56f
            val nEnd = outerR + outerStroke * 0.25f
            drawLine(
                color = sportRed.copy(alpha = 0.42f),
                start = Offset(center.x + (nStart * cos(needleRad)).toFloat(), center.y + (nStart * sin(needleRad)).toFloat()),
                end = Offset(center.x + (nEnd * cos(needleRad)).toFloat(), center.y + (nEnd * sin(needleRad)).toFloat()),
                strokeWidth = 8.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(center.x + (nStart * cos(needleRad)).toFloat(), center.y + (nStart * sin(needleRad)).toFloat()),
                end = Offset(center.x + (nEnd * cos(needleRad)).toFloat(), center.y + (nEnd * sin(needleRad)).toFloat()),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        GaugeCenterReadout(
            speedKmh = speedKmh,
            speedFontSize = speedFontSize,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            activeAccent = activeAccent,
            minimalMode = minimalMode,
            topPaddingDp = if (minimalMode) 6 else 10
        )
    }
}

@Composable
private fun MinimalHudGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val activeAccent = if (isOverLimit) accents.coral else accents.cyan
    val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.06f),
        contentAlignment = Alignment.Center
    ) {
        val compact = min(maxWidth.value, maxHeight.value) < 230f
        val speedFontSize = if (compact) 68.sp else if (minimalMode) 118.sp else 96.sp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            val strokeWidth = if (compact) 5.dp.toPx() else 7.dp.toPx()
            val diameter = size.minDimension - strokeWidth * 2.4f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val center = Offset(size.width / 2f, size.height / 2f)

            // Soft radial ambient core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = (if (isOverLimit) 0.24f else 0.11f) * breath),
                        Color.Transparent
                    ),
                    center = center,
                    radius = diameter * 0.58f
                ),
                radius = diameter * 0.58f,
                center = center
            )

            // Ultra-clean full thin track ring
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = diameter / 2f,
                center = center,
                style = Stroke(width = strokeWidth)
            )

            // Crisp single progress sweep starting at 12 o'clock
            val sweep = progress * 360f
            if (sweep > 0.5f) {
                drawArc(
                    color = activeAccent.copy(alpha = 0.26f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeAccent,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Minimal dot at speed limit position
            if (speedLimitKmh in 1..220) {
                val limRad = (-90f + (speedLimitKmh / MAX_GAUGE_SPEED) * 360f) * (PI / 180.0)
                val r = diameter / 2f
                val dotCenter = Offset(
                    center.x + (r * cos(limRad)).toFloat(),
                    center.y + (r * sin(limRad)).toFloat()
                )
                drawCircle(color = accents.coral, radius = strokeWidth * 0.9f, center = dotCenter)
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isOverLimit) {
                GaugeStatusPill(
                    isTracking = isTracking,
                    isOverLimit = true,
                    speedLimitKmh = speedLimitKmh
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = "${speedKmh.roundToInt()}",
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedFontSize,
                    lineHeight = speedFontSize,
                    letterSpacing = (-2.5).sp,
                    color = if (isOverLimit) accents.coral else Color.White,
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = if (!minimalMode && speedLimitKmh > 0) "km/s • $speedLimitKmh" else "km/s",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
                color = activeAccent.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun GaugeCenterReadout(
    speedKmh: Float,
    speedFontSize: androidx.compose.ui.unit.TextUnit,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    activeAccent: Color,
    minimalMode: Boolean,
    topPaddingDp: Int
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(top = topPaddingDp.dp)
    ) {
        AnimatedVisibility(
            visible = !minimalMode || isOverLimit,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GaugeStatusPill(
                    isTracking = isTracking,
                    isOverLimit = isOverLimit,
                    speedLimitKmh = speedLimitKmh
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
        }

        Text(
            text = "${speedKmh.roundToInt()}",
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = speedFontSize,
                lineHeight = speedFontSize,
                letterSpacing = (-1.5).sp,
                color = if (isOverLimit) LocalCockpitAccents.current.coral else Color.White,
                fontFeatureSettings = "tnum"
            )
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = when {
                minimalMode && !isOverLimit -> "km/s"
                speedLimitKmh > 0 && isAutoSpeed -> "km/s • ARAÇ • LİMİT $speedLimitKmh"
                speedLimitKmh > 0 -> "km/s • LİMİT $speedLimitKmh"
                isAutoSpeed -> "km/s • ARAÇ VERİSİ"
                else -> stringResource(R.string.speed_unit_kmh)
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = if (isOverLimit) LocalCockpitAccents.current.coral else activeAccent
        )
    }
}

@Composable
private fun GaugeStatusPill(
    isTracking: Boolean,
    isOverLimit: Boolean,
    speedLimitKmh: Int
) {
    val accents = LocalCockpitAccents.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant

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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isOverLimit -> accents.coral
                            isTracking -> accents.emerald
                            else -> onSurfaceMuted
                        }
                    )
            )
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
}
