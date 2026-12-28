package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SpeedometerStyle
import com.example.ui.theme.BronzeCopper
import com.example.ui.theme.BronzeCopperGlow
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.BronzeGoldSoft
import com.example.ui.theme.BronzeWarmWhite
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_GAUGE_SPEED = 220f
private val GaugeAlertCoral = Color(0xFFFF6B57)
private val GaugeLimitRedRing = Color(0xFFD94A38)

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
    val accents = LocalCockpitAccents.current
    val baseGold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val clampedSpeed = speedKmh.coerceIn(0f, MAX_GAUGE_SPEED)
    val isOverLimit = speedLimitKmh > 0 && speedKmh > speedLimitKmh

    val animatedSpeed by animateFloatAsState(
        targetValue = clampedSpeed,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "speed_gauge_anim"
    )

    val activeColor by animateColorAsState(
        targetValue = if (isOverLimit) GaugeAlertCoral else baseGold,
        animationSpec = tween(durationMillis = 220),
        label = "speed_gauge_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "dial_pulse")
    val breath by pulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isOverLimit) 680 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dial_breath"
    )

    when (style) {
        SpeedometerStyle.CLASSIC -> ClassicGlassHorologyGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            accent = baseGold,
            activeColor = activeColor,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )

        SpeedometerStyle.DIGITAL -> DigitalGlassHorologyGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            accent = baseGold,
            activeColor = activeColor,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )

        SpeedometerStyle.SPORT -> SportGlassHorologyGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            accent = baseGold,
            activeColor = activeColor,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )

        SpeedometerStyle.MINIMAL -> MinimalGlassHorologyGauge(
            speedKmh = speedKmh,
            animatedSpeed = animatedSpeed,
            breath = breath,
            accent = baseGold,
            activeColor = activeColor,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode,
            modifier = modifier
        )
    }
}

/**
 * Shared translucent obsidian-glass circular face & crisp rim matching the newest map-overlay gauge.
 */
private fun DrawScope.drawObsidianGlassDial(
    center: Offset,
    outerR: Float,
    isOverLimit: Boolean,
    breath: Float
) {
    val glowAlpha = ((if (isOverLimit) 0.28f else 0.16f) * breath).coerceIn(0.10f, 0.34f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF14110E).copy(alpha = 0.78f),
                Color(0xFF0E0C0A).copy(alpha = 0.62f),
                (if (isOverLimit) GaugeAlertCoral else BronzeCopperGlow).copy(alpha = glowAlpha)
            ),
            center = center,
            radius = outerR
        ),
        radius = outerR,
        center = center
    )

    // Thin crisp outer glass rim
    drawCircle(
        color = if (isOverLimit) GaugeAlertCoral.copy(alpha = 0.68f) else BronzeWarmWhite.copy(alpha = 0.28f),
        radius = outerR,
        center = center,
        style = Stroke(width = 1.6.dp.toPx())
    )
}

/**
 * 1. KLASİK: Obsidian-glass circular horology dial with fine ticks, numeric scale & floating bronze pointer.
 */
@Composable
private fun ClassicGlassHorologyGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    accent: Color,
    activeColor: Color,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.04f),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = min(maxWidth.value, maxHeight.value)
        val compactDial = dialSize < 220f
        val speedSp = (dialSize * 0.30f).coerceIn(48f, 88f).sp
        val unitSp = (dialSize * 0.075f).coerceIn(12f, 18f).sp
        val badgeSize = (dialSize * 0.165f).coerceIn(30f, 42f).dp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val outerR = size.minDimension * 0.49f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val centerPt = Offset(cx, cy)

            drawObsidianGlassDial(centerPt, outerR, isOverLimit, breath)

            val startAngle = 140f
            val sweepTotal = 260f
            val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)
            val activeSweep = sweepTotal * progress
            val arcRadius = outerR * 0.855f
            val trackStroke = (outerR * 0.082f).coerceIn(4.dp.toPx(), 9.dp.toPx())
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            // Base frosted arc track
            drawArc(
                color = BronzeWarmWhite.copy(alpha = 0.16f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
            )

            // Active bronze-copper-to-gold sweep arc
            if (activeSweep > 0.6f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = if (isOverLimit) listOf(accent, GaugeAlertCoral)
                        else listOf(BronzeCopper, accent, BronzeGoldSoft),
                        start = Offset(cx - arcRadius, cy + arcRadius * 0.35f),
                        end = Offset(cx + arcRadius, cy - arcRadius * 0.35f)
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
            }

            // Precision radial ticks
            val tickCount = 22
            val innerBase = arcRadius - trackStroke * 0.92f
            for (i in 0..tickCount) {
                val frac = i / tickCount.toFloat()
                val rad = (startAngle + sweepTotal * frac) * (PI / 180.0)
                val isMajor = i % 2 == 0
                val tickLen = if (isMajor) outerR * 0.11f else outerR * 0.058f
                val isLit = frac <= progress && progress > 0.005f
                val isOverTick = speedLimitKmh > 0 && (frac * MAX_GAUGE_SPEED) > speedLimitKmh
                val tickColor = when {
                    isLit && isOverTick -> GaugeAlertCoral
                    isLit -> accent
                    isOverTick -> GaugeAlertCoral.copy(alpha = 0.38f)
                    isMajor -> BronzeWarmWhite.copy(alpha = 0.56f)
                    else -> BronzeWarmWhite.copy(alpha = 0.28f)
                }
                drawLine(
                    color = tickColor,
                    start = Offset(cx + (innerBase * cos(rad)).toFloat(), cy + (innerBase * sin(rad)).toFloat()),
                    end = Offset(cx + ((innerBase - tickLen) * cos(rad)).toFloat(), cy + ((innerBase - tickLen) * sin(rad)).toFloat()),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Subtle classic numeric dial labels
            if (!compactDial) {
                val labelRadius = innerBase - outerR * 0.195f
                labelPaint.textSize = (outerR * 0.095f).coerceIn(9.sp.toPx(), 12.sp.toPx())
                val offsetY = (labelPaint.descent() + labelPaint.ascent()) / 2f
                for (v in 0..200 step 40) {
                    val rad = (startAngle + (v / MAX_GAUGE_SPEED) * sweepTotal) * (PI / 180.0)
                    val lx = cx + (labelRadius * cos(rad)).toFloat()
                    val ly = cy + (labelRadius * sin(rad)).toFloat() - offsetY
                    val passed = v <= animatedSpeed
                    labelPaint.color = when {
                        passed && isOverLimit -> GaugeAlertCoral.toArgb()
                        passed -> BronzeWarmWhite.toArgb()
                        else -> BronzeWarmWhite.copy(alpha = 0.44f).toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText(v.toString(), lx, ly, labelPaint)
                }
            }

            // Floating horology pointer tip
            val needleRad = (startAngle + activeSweep) * (PI / 180.0)
            val nIn = innerBase - outerR * 0.12f
            val nOut = arcRadius + trackStroke * 0.35f
            drawLine(
                color = activeColor.copy(alpha = 0.40f),
                start = Offset(cx + (nIn * cos(needleRad)).toFloat(), cy + (nIn * sin(needleRad)).toFloat()),
                end = Offset(cx + (nOut * cos(needleRad)).toFloat(), cy + (nOut * sin(needleRad)).toFloat()),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = BronzeWarmWhite,
                start = Offset(cx + (nIn * cos(needleRad)).toFloat(), cy + (nIn * sin(needleRad)).toFloat()),
                end = Offset(cx + (nOut * cos(needleRad)).toFloat(), cy + (nOut * sin(needleRad)).toFloat()),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        GlassGaugeCenterContent(
            speedKmh = speedKmh,
            speedSp = speedSp,
            unitSp = unitSp,
            activeColor = activeColor,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode
        )

        if (speedLimitKmh > 0) {
            SpeedLimitDiscBadge(
                speedLimitKmh = speedLimitKmh,
                isOverLimit = isOverLimit,
                badgeSize = badgeSize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compactDial) 8.dp else 14.dp)
            )
        }
    }
}

/**
 * 2. DİJİTAL: Obsidian-glass circular dial + glowing bronze sweep + crisp segmented RPM bar inside.
 */
@Composable
private fun DigitalGlassHorologyGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    accent: Color,
    activeColor: Color,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)
    val segments = 16

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.04f),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = min(maxWidth.value, maxHeight.value)
        val compact = dialSize < 220f
        val speedSp = (dialSize * 0.34f).coerceIn(54f, 100f).sp
        val unitSp = (dialSize * 0.075f).coerceIn(12f, 18f).sp
        val badgeSize = (dialSize * 0.165f).coerceIn(30f, 42f).dp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val outerR = size.minDimension * 0.49f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            drawObsidianGlassDial(Offset(cx, cy), outerR, isOverLimit, breath)

            val startAngle = 140f
            val sweepTotal = 260f
            val arcRadius = outerR * 0.87f
            val trackStroke = (outerR * 0.068f).coerceIn(3.5.dp.toPx(), 7.dp.toPx())
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            drawArc(
                color = BronzeWarmWhite.copy(alpha = 0.14f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
            )

            val activeSweep = sweepTotal * progress
            if (activeSweep > 0.6f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = if (isOverLimit) listOf(accent, GaugeAlertCoral)
                        else listOf(BronzeCopper, accent, BronzeGoldSoft),
                        start = Offset(cx - arcRadius, cy + arcRadius * 0.35f),
                        end = Offset(cx + arcRadius, cy - arcRadius * 0.35f)
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(bottom = if (speedLimitKmh > 0) 20.dp else 4.dp)
        ) {
            AnimatedVisibility(visible = !minimalMode || isOverLimit, enter = fadeIn(), exit = fadeOut()) {
                GaugeStatusPill(
                    isTracking = isTracking,
                    isAutoSpeed = isAutoSpeed,
                    isOverLimit = isOverLimit,
                    speedLimitKmh = speedLimitKmh
                )
            }

            Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))

            Text(
                text = "${speedKmh.roundToInt()}",
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedSp,
                    lineHeight = speedSp,
                    letterSpacing = (-2.0).sp,
                    color = if (isOverLimit) GaugeAlertCoral else BronzeWarmWhite,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )

            // Crisp micro RPM-style bronze progress strip inside the glass face
            Canvas(
                modifier = Modifier
                    .widthIn(min = 90.dp, max = 148.dp)
                    .fillMaxWidth(0.48f)
                    .height(if (compact) 10.dp else 13.dp)
            ) {
                val gap = 3.dp.toPx()
                val segW = (size.width - gap * (segments - 1)) / segments
                val litCount = (progress * segments).roundToInt()
                for (i in 0 until segments) {
                    val frac = i / (segments - 1).coerceAtLeast(1).toFloat()
                    val segH = size.height * (0.45f + frac * 0.55f)
                    val topY = size.height - segH
                    val leftX = i * (segW + gap)
                    val isLit = i < litCount && animatedSpeed > 0.5f
                    val segColor = when {
                        !isLit -> BronzeWarmWhite.copy(alpha = 0.14f)
                        isOverLimit || frac > 0.80f -> GaugeAlertCoral
                        frac > 0.45f -> BronzeGoldSoft
                        else -> BronzeCopper
                    }
                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset(leftX, topY),
                        size = Size(segW, segH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "km/s",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = unitSp,
                color = activeColor,
                letterSpacing = 1.4.sp,
                maxLines = 1
            )
        }

        if (speedLimitKmh > 0) {
            SpeedLimitDiscBadge(
                speedLimitKmh = speedLimitKmh,
                isOverLimit = isOverLimit,
                badgeSize = badgeSize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compact) 8.dp else 14.dp)
            )
        }
    }
}

/**
 * 3. SPOR: Obsidian-glass circular dial with segmented bronze-to-coral twin-arc & glowing needle tip.
 */
@Composable
private fun SportGlassHorologyGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    accent: Color,
    activeColor: Color,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)
    val redline = if (isOverLimit) GaugeAlertCoral else Color(0xFFE85A4F)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.04f),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = min(maxWidth.value, maxHeight.value)
        val compact = dialSize < 220f
        val speedSp = (dialSize * 0.31f).coerceIn(48f, 92f).sp
        val unitSp = (dialSize * 0.075f).coerceIn(12f, 18f).sp
        val badgeSize = (dialSize * 0.165f).coerceIn(30f, 42f).dp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val outerR = size.minDimension * 0.49f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            drawObsidianGlassDial(Offset(cx, cy), outerR, isOverLimit, breath)

            val startAngle = 140f
            val sweepTotal = 260f
            val arcRadius = outerR * 0.855f
            val segStroke = (outerR * 0.095f).coerceIn(5.dp.toPx(), 11.dp.toPx())
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            // Segmented outer track (30 dashes)
            val segCount = 30
            val stepDeg = sweepTotal / segCount
            val segSweep = stepDeg * 0.66f
            for (i in 0 until segCount) {
                val frac = i / (segCount - 1).toFloat()
                val segAngle = startAngle + i * stepDeg
                val isRedZone = frac >= 0.72f
                val lit = frac <= progress && animatedSpeed > 0.5f
                val color = when {
                    lit && (isOverLimit || isRedZone) -> redline
                    lit && frac >= 0.45f -> BronzeGoldSoft
                    lit -> BronzeCopper
                    isRedZone -> redline.copy(alpha = 0.25f)
                    else -> BronzeWarmWhite.copy(alpha = 0.13f)
                }
                drawArc(
                    color = color,
                    startAngle = segAngle,
                    sweepAngle = segSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = segStroke, cap = StrokeCap.Butt)
                )
            }

            // Sleek inner hairline twin-arc
            val innerR = arcRadius - segStroke * 1.1f
            val innerTopLeft = Offset(cx - innerR, cy - innerR)
            val innerSize = Size(innerR * 2f, innerR * 2f)
            drawArc(
                color = BronzeWarmWhite.copy(alpha = 0.14f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            if (progress > 0.005f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(BronzeCopper, accent, redline),
                        start = Offset(cx - innerR, cy + innerR * 0.3f),
                        end = Offset(cx + innerR, cy - innerR * 0.3f)
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * progress,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Glowing sport needle tip
            val needleRad = (startAngle + sweepTotal * progress) * (PI / 180.0)
            val nStart = innerR * 0.72f
            val nEnd = arcRadius + segStroke * 0.32f
            drawLine(
                color = redline.copy(alpha = 0.42f),
                start = Offset(cx + (nStart * cos(needleRad)).toFloat(), cy + (nStart * sin(needleRad)).toFloat()),
                end = Offset(cx + (nEnd * cos(needleRad)).toFloat(), cy + (nEnd * sin(needleRad)).toFloat()),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = BronzeWarmWhite,
                start = Offset(cx + (nStart * cos(needleRad)).toFloat(), cy + (nStart * sin(needleRad)).toFloat()),
                end = Offset(cx + (nEnd * cos(needleRad)).toFloat(), cy + (nEnd * sin(needleRad)).toFloat()),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        GlassGaugeCenterContent(
            speedKmh = speedKmh,
            speedSp = speedSp,
            unitSp = unitSp,
            activeColor = activeColor,
            isTracking = isTracking,
            isAutoSpeed = isAutoSpeed,
            speedLimitKmh = speedLimitKmh,
            isOverLimit = isOverLimit,
            minimalMode = minimalMode
        )

        if (speedLimitKmh > 0) {
            SpeedLimitDiscBadge(
                speedLimitKmh = speedLimitKmh,
                isOverLimit = isOverLimit,
                badgeSize = badgeSize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compact) 8.dp else 14.dp)
            )
        }
    }
}

/**
 * 4. MİNİMAL: Ultra-clean obsidian-glass circle with hairline full track and bronze-gold sweep from 12 o'clock.
 */
@Composable
private fun MinimalGlassHorologyGauge(
    speedKmh: Float,
    animatedSpeed: Float,
    breath: Float,
    accent: Color,
    activeColor: Color,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean,
    modifier: Modifier = Modifier
) {
    val progress = (animatedSpeed / MAX_GAUGE_SPEED).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.04f),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = min(maxWidth.value, maxHeight.value)
        val compact = dialSize < 220f
        val speedSp = (dialSize * 0.35f).coerceIn(54f, 104f).sp
        val unitSp = (dialSize * 0.080f).coerceIn(13f, 19f).sp
        val badgeSize = (dialSize * 0.165f).coerceIn(30f, 42f).dp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val outerR = size.minDimension * 0.49f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            drawObsidianGlassDial(Offset(cx, cy), outerR, isOverLimit, breath)

            val trackStroke = (outerR * 0.055f).coerceIn(3.5.dp.toPx(), 6.5.dp.toPx())
            val arcRadius = outerR * 0.875f
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            drawCircle(
                color = BronzeWarmWhite.copy(alpha = 0.13f),
                radius = arcRadius,
                center = Offset(cx, cy),
                style = Stroke(width = trackStroke)
            )

            val sweep = progress * 360f
            if (sweep > 0.6f) {
                drawArc(
                    color = activeColor.copy(alpha = 0.24f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke * 2.0f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.linearGradient(
                        colors = if (isOverLimit) listOf(accent, GaugeAlertCoral)
                        else listOf(BronzeCopper, accent, BronzeGoldSoft),
                        start = Offset(cx, cy - arcRadius),
                        end = Offset(cx, cy + arcRadius)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
            }

            if (speedLimitKmh in 1..220) {
                val limRad = (-90f + (speedLimitKmh / MAX_GAUGE_SPEED) * 360f) * (PI / 180.0)
                drawCircle(
                    color = GaugeAlertCoral,
                    radius = trackStroke * 0.85f,
                    center = Offset(
                        cx + (arcRadius * cos(limRad)).toFloat(),
                        cy + (arcRadius * sin(limRad)).toFloat()
                    )
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(bottom = if (speedLimitKmh > 0) 18.dp else 0.dp)
        ) {
            if (isOverLimit) {
                GaugeStatusPill(
                    isTracking = isTracking,
                    isAutoSpeed = isAutoSpeed,
                    isOverLimit = true,
                    speedLimitKmh = speedLimitKmh
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = "${speedKmh.roundToInt()}",
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedSp,
                    lineHeight = speedSp,
                    letterSpacing = (-2.2).sp,
                    color = if (isOverLimit) GaugeAlertCoral else BronzeWarmWhite,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
            Text(
                text = "km/s",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = unitSp,
                color = activeColor,
                letterSpacing = 1.4.sp,
                maxLines = 1
            )
        }

        if (!minimalMode && speedLimitKmh > 0) {
            SpeedLimitDiscBadge(
                speedLimitKmh = speedLimitKmh,
                isOverLimit = isOverLimit,
                badgeSize = badgeSize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compact) 8.dp else 14.dp)
            )
        }
    }
}

@Composable
private fun GlassGaugeCenterContent(
    speedKmh: Float,
    speedSp: androidx.compose.ui.unit.TextUnit,
    unitSp: androidx.compose.ui.unit.TextUnit,
    activeColor: Color,
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    minimalMode: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(bottom = if (speedLimitKmh > 0) 18.dp else 4.dp)
    ) {
        AnimatedVisibility(
            visible = !minimalMode || isOverLimit,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GaugeStatusPill(
                    isTracking = isTracking,
                    isAutoSpeed = isAutoSpeed,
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
                fontSize = speedSp,
                lineHeight = speedSp,
                letterSpacing = (-1.6).sp,
                color = if (isOverLimit) GaugeAlertCoral else BronzeWarmWhite,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )

        Text(
            text = stringResource(R.string.speed_unit_kmh),
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = unitSp,
            letterSpacing = 1.2.sp,
            color = activeColor,
            maxLines = 1
        )
    }
}

@Composable
private fun SpeedLimitDiscBadge(
    speedLimitKmh: Int,
    isOverLimit: Boolean,
    badgeSize: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color(0xFFF6F2EC).copy(alpha = 0.94f),
        border = BorderStroke(
            width = 2.6.dp,
            color = if (isOverLimit) GaugeAlertCoral else GaugeLimitRedRing
        ),
        modifier = modifier.size(badgeSize)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$speedLimitKmh",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = if (speedLimitKmh >= 100) 11.sp else 13.sp,
                color = Color(0xFF191410),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GaugeStatusPill(
    isTracking: Boolean,
    isAutoSpeed: Boolean,
    isOverLimit: Boolean,
    speedLimitKmh: Int
) {
    val accents = LocalCockpitAccents.current
    val statusColor = when {
        isOverLimit -> GaugeAlertCoral
        isAutoSpeed -> accents.emerald
        isTracking -> accents.emerald
        else -> BronzeWarmWhite.copy(alpha = 0.72f)
    }

    Surface(
        color = when {
            isOverLimit -> GaugeAlertCoral.copy(alpha = 0.24f)
            isTracking || isAutoSpeed -> Color(0xFF181410).copy(alpha = 0.58f)
            else -> Color(0xFF181410).copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 0.8.dp,
            color = if (isOverLimit) GaugeAlertCoral.copy(alpha = 0.6f) else BronzeWarmWhite.copy(alpha = 0.16f)
        ),
        shape = CircleShape
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.size(5.dp))
            Text(
                text = when {
                    isOverLimit -> "LİMİT $speedLimitKmh"
                    isAutoSpeed -> "ARAÇ"
                    isTracking -> stringResource(R.string.recording_active)
                    else -> stringResource(R.string.recording_idle)
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (isOverLimit) GaugeAlertCoral else BronzeWarmWhite.copy(alpha = 0.86f),
                maxLines = 1
            )
        }
    }
}
