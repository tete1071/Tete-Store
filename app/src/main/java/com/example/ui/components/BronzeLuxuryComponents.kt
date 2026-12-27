package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BronzeCardBorder
import com.example.ui.theme.BronzeCopper
import com.example.ui.theme.BronzeCopperGlow
import com.example.ui.theme.BronzeDarkInk
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.BronzeGoldSoft
import com.example.ui.theme.BronzeMutedText
import com.example.ui.theme.BronzeObsidianBg
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.BronzeWarmWhite
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class BronzeArtworkKind {
    YOUTUBE,
    MUSIC,
    TV,
    RADIO,
    TRIP,
    WEB
}

data class BronzeDockItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

fun timeOfDayGreeting(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
    when (hourOfDay) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        in 18..22 -> "İyi akşamlar"
        else -> "İyi geceler"
    }

/**
 * Original YolDostu luxury hero emblem: warm bronze sculpted road-ribbon chevron
 * with a subtle horizon light streak and ambient copper aura.
 */
@Composable
fun YolDostuHeroEmblem(
    isActive: Boolean,
    accentColor: Color = BronzeGold,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.62f
        val cy = h * 0.44f

        // Warm copper spotlight behind emblem
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BronzeCopperGlow.copy(alpha = if (isActive) 0.56f else 0.42f),
                    BronzeCopper.copy(alpha = if (isActive) 0.22f else 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = size.minDimension * 0.72f
            ),
            radius = size.minDimension * 0.72f,
            center = Offset(cx, cy)
        )

        // Subtle sweeping horizon beam
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = if (isActive) 0.42f else 0.24f),
                    Color.Transparent
                ),
                start = Offset(w * 0.15f, h * 0.78f),
                end = Offset(w * 1.02f, h * 0.34f)
            ),
            start = Offset(w * 0.15f, h * 0.78f),
            end = Offset(w * 1.02f, h * 0.34f),
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )

        // Sculpted Y-road ribbon (original YolDostu emblem)
        val strokeW = size.minDimension * 0.14f
        val ribbonBrush = Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.56f),
                BronzeCopper.copy(alpha = 0.42f),
                Color(0xFF3E2414).copy(alpha = 0.55f)
            ),
            start = Offset(cx - w * 0.26f, cy - h * 0.30f),
            end = Offset(cx + w * 0.24f, cy + h * 0.34f)
        )

        val roadArc = Path().apply {
            moveTo(cx - w * 0.22f, cy + h * 0.28f)
            cubicTo(
                cx - w * 0.16f, cy - h * 0.04f,
                cx - w * 0.02f, cy - h * 0.26f,
                cx + w * 0.10f, cy - h * 0.24f
            )
            cubicTo(
                cx + w * 0.22f, cy - h * 0.22f,
                cx + w * 0.18f, cy + h * 0.08f,
                cx + w * 0.02f, cy + h * 0.24f
            )
        }
        drawPath(
            path = roadArc,
            brush = ribbonBrush,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Inner highlight crest along the road ribbon
        val innerHighlight = Path().apply {
            moveTo(cx - w * 0.16f, cy + h * 0.16f)
            cubicTo(
                cx - w * 0.06f, cy - h * 0.08f,
                cx + w * 0.04f, cy - h * 0.16f,
                cx + w * 0.11f, cy - h * 0.14f
            )
        }
        drawPath(
            path = innerHighlight,
            color = accentColor.copy(alpha = if (isActive) 0.36f else 0.20f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )

        // Twin stylized wing/arrow stroke echoing a steering compass
        val compassWing = Path().apply {
            moveTo(cx - w * 0.06f, cy - h * 0.04f)
            lineTo(cx + w * 0.24f, cy + h * 0.16f)
        }
        drawPath(
            path = compassWing,
            brush = Brush.linearGradient(
                listOf(accentColor.copy(alpha = 0.45f), BronzeCopper.copy(alpha = 0.18f))
            ),
            style = Stroke(width = strokeW * 0.72f, cap = StrokeCap.Round)
        )

        // Soft glowing apex node
        drawCircle(
            color = accentColor.copy(alpha = if (isActive) 0.45f else 0.26f),
            radius = strokeW * 0.24f,
            center = Offset(cx + w * 0.10f, cy - h * 0.24f)
        )
    }
}

/**
 * Large luxury Hero Now-Playing Card inspired by high-end automotive dark bronze dashboards.
 */
@Composable
fun BronzeHeroPlayerCard(
    categoryLabel: String,
    title: String,
    statusLabel: String,
    isPlaying: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val statusDotColor by animateColorAsState(
        targetValue = if (isPlaying) accents.emerald else Color(0xFF8A8580),
        animationSpec = tween(260),
        label = "hero_status_dot"
    )
    val cardHeight = if (compact) Dp.Unspecified else 258.dp

    Surface(
        onClick = onCardClick,
        shape = RoundedCornerShape(if (compact) 24.dp else 28.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    gold.copy(alpha = 0.26f),
                    BronzeCardBorder.copy(alpha = 0.7f),
                    Color(0xFF1F160F).copy(alpha = 0.45f)
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (!compact) Modifier.height(cardHeight) else Modifier)
            .testTag("bronze_hero_player_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0D0A08),
                            Color(0xFF150E09),
                            Color(0xFF080706)
                        )
                    )
                )
        ) {
            YolDostuHeroEmblem(
                isActive = isPlaying,
                accentColor = gold,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom subtle vignette for guaranteed text contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                BronzeObsidianBg.copy(alpha = 0.55f)
                            )
                        )
                    )
            )

            if (trailingBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    trailingBadge()
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 18.dp else 22.dp, vertical = if (compact) 16.dp else 20.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = categoryLabel.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = BronzeMutedText,
                    letterSpacing = 1.4.sp,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 28.sp else 32.sp,
                    lineHeight = if (compact) 32.sp else 36.sp,
                    color = BronzeWarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = statusLabel.uppercase(),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPlaying) accents.emerald else BronzeMutedText,
                        letterSpacing = 1.1.sp,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(if (compact) 14.dp else 18.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp)
                ) {
                    BronzeRoundMediaButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Önceki",
                        containerColor = Color(0xFF2F251E).copy(alpha = 0.88f),
                        iconTint = BronzeWarmWhite,
                        diameter = if (compact) 52.dp else 56.dp,
                        iconSize = 26.dp,
                        onClick = onPrev,
                        modifier = Modifier.testTag("hero_prev_button")
                    )
                    BronzeRoundMediaButton(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                        containerColor = gold,
                        iconTint = BronzeDarkInk,
                        diameter = if (compact) 68.dp else 72.dp,
                        iconSize = 34.dp,
                        onClick = onPlayPause,
                        modifier = Modifier.testTag("hero_play_pause_button")
                    )
                    BronzeRoundMediaButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Sonraki",
                        containerColor = Color(0xFF2F251E).copy(alpha = 0.88f),
                        iconTint = BronzeWarmWhite,
                        diameter = if (compact) 52.dp else 56.dp,
                        iconSize = 26.dp,
                        onClick = onNext,
                        modifier = Modifier.testTag("hero_next_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun BronzeRoundMediaButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    diameter: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        modifier = modifier.size(diameter)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Illustrated Quick Access Card with champagne-gold circular icon badge,
 * eyebrow subtitle, crisp title, and bespoke right-anchored bronze line art.
 */
@Composable
fun BronzeQuickAccessCard(
    eyebrow: String,
    title: String,
    icon: ImageVector,
    artwork: BronzeArtworkKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 122.dp,
    badgeActive: Boolean = false,
    testTag: String = ""
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (badgeActive) 1.4.dp else 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    if (badgeActive) gold.copy(alpha = 0.72f) else gold.copy(alpha = 0.22f),
                    BronzeCardBorder.copy(alpha = 0.8f)
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1D1814),
                            BronzeSurface,
                            Color(0xFF0E0C0A)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(600f, 400f)
                    )
                )
                .clip(RoundedCornerShape(22.dp))
        ) {
            // Subtle warm copper glow on right behind the illustration
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                BronzeCopperGlow.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(340f, 150f),
                            radius = 220f
                        )
                    )
            )

            // Right-side bespoke bronze line-art illustration
            BronzeQuickCardArtwork(
                kind = artwork,
                gold = gold,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(0.88f)
                    .fillMaxWidth(0.62f)
                    .padding(end = 4.dp, top = 4.dp, bottom = 4.dp)
            )

            // Text readability gradient overlay on the left edge
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF13100D).copy(alpha = 0.86f),
                                Color(0xFF13100D).copy(alpha = 0.36f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = gold,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = BronzeDarkInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.bodySmall,
                        color = BronzeMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = title,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 20.sp,
                        color = BronzeWarmWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BronzeQuickCardArtwork(
    kind: BronzeArtworkKind,
    gold: Color,
    modifier: Modifier = Modifier
) {
    val lineSoft = gold.copy(alpha = 0.56f)
    val lineFill = BronzeCopper.copy(alpha = 0.22f)
    val lineDim = gold.copy(alpha = 0.28f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            BronzeArtworkKind.YOUTUBE -> {
                rotate(degrees = -9f, pivot = Offset(w * 0.58f, h * 0.50f)) {
                    val left = w * 0.12f
                    val top = h * 0.14f
                    val bw = w * 0.86f
                    val bh = h * 0.72f
                    drawRoundRect(
                        color = lineFill,
                        topLeft = Offset(left, top),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(18f, 18f)
                    )
                    drawRoundRect(
                        color = lineSoft,
                        topLeft = Offset(left, top),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = stroke
                    )
                    // Center play badge
                    val px = left + bw * 0.50f
                    val py = top + bh * 0.44f
                    drawCircle(color = lineFill.copy(alpha = 0.48f), radius = bh * 0.25f, center = Offset(px, py))
                    val tri = Path().apply {
                        moveTo(px - bh * 0.08f, py - bh * 0.11f)
                        lineTo(px + bh * 0.12f, py)
                        lineTo(px - bh * 0.08f, py + bh * 0.11f)
                        close()
                    }
                    drawPath(path = tri, color = gold.copy(alpha = 0.88f))
                    // Progress bar at bottom
                    val barY = top + bh * 0.82f
                    drawLine(
                        color = lineDim,
                        start = Offset(left + bw * 0.14f, barY),
                        end = Offset(left + bw * 0.86f, barY),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = gold.copy(alpha = 0.86f),
                        start = Offset(left + bw * 0.14f, barY),
                        end = Offset(left + bw * 0.44f, barY),
                        strokeWidth = 4.6f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = gold, radius = 6.5f, center = Offset(left + bw * 0.44f, barY))
                }
            }

            BronzeArtworkKind.MUSIC -> {
                val center = Offset(w * 0.58f, h * 0.52f)
                val outerR = minOf(w, h) * 0.48f
                drawCircle(color = lineFill.copy(alpha = 0.35f), radius = outerR, center = center)
                drawCircle(color = lineSoft, radius = outerR, center = center, style = stroke)
                listOf(0.84f, 0.70f, 0.56f).forEach { frac ->
                    drawCircle(color = lineDim, radius = outerR * frac, center = center, style = thinStroke)
                }
                drawCircle(color = gold.copy(alpha = 0.84f), radius = outerR * 0.30f, center = center)
                drawCircle(color = Color(0xFF14110E), radius = outerR * 0.09f, center = center)
                // Tonearm
                val pivot = Offset(w * 0.90f, h * 0.14f)
                val elbow = Offset(w * 0.88f, h * 0.56f)
                val tip = Offset(w * 0.68f, h * 0.80f)
                drawCircle(color = gold, radius = 7f, center = pivot)
                drawLine(color = gold.copy(alpha = 0.85f), start = pivot, end = elbow, strokeWidth = 4.2f, cap = StrokeCap.Round)
                drawLine(color = gold.copy(alpha = 0.85f), start = elbow, end = tip, strokeWidth = 4.2f, cap = StrokeCap.Round)
                drawCircle(color = gold, radius = 5f, center = tip)
            }

            BronzeArtworkKind.TV -> {
                rotate(degrees = 7f, pivot = Offset(w * 0.56f, h * 0.50f)) {
                    val left = w * 0.06f
                    val top = h * 0.14f
                    val bw = w * 0.92f
                    val bh = h * 0.70f
                    drawRoundRect(color = lineFill, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(14f, 14f))
                    drawRoundRect(color = lineSoft, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(14f, 14f), style = stroke)
                    // Inner split frames (filmstrip feel)
                    val innerH = bh * 0.62f
                    val innerY = top + bh * 0.19f
                    val f1W = bw * 0.40f
                    drawRoundRect(color = lineSoft, topLeft = Offset(left + bw * 0.08f, innerY), size = Size(f1W, innerH), cornerRadius = CornerRadius(8f, 8f), style = thinStroke)
                    drawRoundRect(color = lineSoft, topLeft = Offset(left + bw * 0.52f, innerY), size = Size(f1W, innerH), cornerRadius = CornerRadius(8f, 8f), style = thinStroke)
                    // Sun & peaks in frame 1
                    drawCircle(color = gold.copy(alpha = 0.82f), radius = innerH * 0.15f, center = Offset(left + bw * 0.36f, innerY + innerH * 0.28f))
                    val mountain = Path().apply {
                        moveTo(left + bw * 0.08f, innerY + innerH)
                        lineTo(left + bw * 0.22f, innerY + innerH * 0.44f)
                        lineTo(left + bw * 0.35f, innerY + innerH * 0.78f)
                        lineTo(left + bw * 0.48f, innerY + innerH * 0.56f)
                        lineTo(left + bw * 0.48f, innerY + innerH)
                        close()
                    }
                    drawPath(mountain, color = gold.copy(alpha = 0.44f))
                    // Play triangle in frame 2
                    val px = left + bw * 0.72f
                    val py = innerY + innerH * 0.50f
                    val tri = Path().apply {
                        moveTo(px - innerH * 0.14f, py - innerH * 0.20f)
                        lineTo(px + innerH * 0.18f, py)
                        lineTo(px - innerH * 0.14f, py + innerH * 0.20f)
                        close()
                    }
                    drawPath(tri, color = gold.copy(alpha = 0.86f))
                    // Film sprockets
                    for (i in 0 until 6) {
                        val sx = left + bw * (0.10f + i * 0.15f)
                        drawRoundRect(color = gold.copy(alpha = 0.48f), topLeft = Offset(sx, top + 6f), size = Size(8f, 6f), cornerRadius = CornerRadius(2f, 2f))
                        drawRoundRect(color = gold.copy(alpha = 0.48f), topLeft = Offset(sx, top + bh - 12f), size = Size(8f, 6f), cornerRadius = CornerRadius(2f, 2f))
                    }
                }
            }

            BronzeArtworkKind.RADIO -> {
                val left = w * 0.14f
                val top = h * 0.30f
                val bw = w * 0.80f
                val bh = h * 0.58f
                // Antenna + signal waves
                drawLine(color = lineSoft, start = Offset(left + bw * 0.20f, top), end = Offset(left + bw * 0.72f, h * 0.06f), strokeWidth = 3f, cap = StrokeCap.Round)
                drawArc(
                    color = gold.copy(alpha = 0.52f),
                    startAngle = -70f,
                    sweepAngle = 55f,
                    useCenter = false,
                    topLeft = Offset(left + bw * 0.62f, h * 0.02f),
                    size = Size(w * 0.20f, h * 0.22f),
                    style = thinStroke
                )
                drawRoundRect(color = lineFill, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(18f, 18f))
                drawRoundRect(color = lineSoft, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(18f, 18f), style = stroke)
                // Speaker grille circle
                val spk = Offset(left + bw * 0.29f, top + bh * 0.52f)
                drawCircle(color = lineSoft, radius = bh * 0.30f, center = spk, style = stroke)
                drawCircle(color = gold.copy(alpha = 0.74f), radius = bh * 0.12f, center = spk)
                // Tuning dial window
                val dialX = left + bw * 0.56f
                val dialY = top + bh * 0.20f
                val dialW = bw * 0.35f
                val dialH = bh * 0.28f
                drawRoundRect(color = Color(0xFF281F18), topLeft = Offset(dialX, dialY), size = Size(dialW, dialH), cornerRadius = CornerRadius(6f, 6f))
                for (i in 1..4) {
                    val tx = dialX + dialW * (i / 5f)
                    drawLine(color = gold.copy(alpha = 0.62f), start = Offset(tx, dialY + 4f), end = Offset(tx, dialY + dialH - 4f), strokeWidth = 2f)
                }
                drawLine(color = Color(0xFFEF6C4A), start = Offset(dialX + dialW * 0.64f, dialY + 2f), end = Offset(dialX + dialW * 0.64f, dialY + dialH - 2f), strokeWidth = 3f)
                // Knobs
                drawCircle(color = gold.copy(alpha = 0.85f), radius = bh * 0.10f, center = Offset(left + bw * 0.66f, top + bh * 0.74f))
                drawCircle(color = gold.copy(alpha = 0.85f), radius = bh * 0.10f, center = Offset(left + bw * 0.83f, top + bh * 0.74f))
            }

            BronzeArtworkKind.TRIP -> {
                val left = w * 0.08f
                val top = h * 0.12f
                val bw = w * 0.88f
                val bh = h * 0.76f
                drawRoundRect(color = lineFill, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(18f, 18f))
                drawRoundRect(color = lineDim, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(18f, 18f), style = thinStroke)
                // Winding dashed road
                val road = Path().apply {
                    moveTo(left + bw * 0.42f, top + bh)
                    cubicTo(
                        left + bw * 0.90f, top + bh * 0.72f,
                        left + bw * 0.24f, top + bh * 0.56f,
                        left + bw * 0.52f, top + bh * 0.28f
                    )
                }
                drawPath(
                    path = road,
                    color = gold.copy(alpha = 0.78f),
                    style = Stroke(
                        width = 3.2f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f)
                    )
                )
                // Location pin
                val pinCenter = Offset(left + bw * 0.52f, top + bh * 0.24f)
                drawCircle(color = gold, radius = bh * 0.13f, center = pinCenter)
                drawCircle(color = Color(0xFF1A1410), radius = bh * 0.055f, center = pinCenter)
            }

            BronzeArtworkKind.WEB -> {
                val globeCenter = Offset(w * 0.52f, h * 0.44f)
                val r = minOf(w, h) * 0.40f
                drawCircle(color = lineFill.copy(alpha = 0.30f), radius = r, center = globeCenter)
                drawCircle(color = lineSoft, radius = r, center = globeCenter, style = thinStroke)
                drawOval(color = lineDim, topLeft = Offset(globeCenter.x - r * 0.50f, globeCenter.y - r), size = Size(r, r * 2f), style = thinStroke)
                drawLine(color = lineDim, start = Offset(globeCenter.x - r, globeCenter.y), end = Offset(globeCenter.x + r, globeCenter.y), strokeWidth = 1.6f)
                drawLine(color = lineDim, start = Offset(globeCenter.x - r * 0.85f, globeCenter.y - r * 0.48f), end = Offset(globeCenter.x + r * 0.85f, globeCenter.y - r * 0.48f), strokeWidth = 1.4f)
                // Floating browser card
                val bx = w * 0.42f
                val by = h * 0.48f
                val bw = w * 0.52f
                val bh = h * 0.40f
                drawRoundRect(color = Color(0xFF1E1813), topLeft = Offset(bx, by), size = Size(bw, bh), cornerRadius = CornerRadius(12f, 12f))
                drawRoundRect(color = gold.copy(alpha = 0.72f), topLeft = Offset(bx, by), size = Size(bw, bh), cornerRadius = CornerRadius(12f, 12f), style = stroke)
                drawLine(color = gold.copy(alpha = 0.72f), start = Offset(bx + 10f, by + bh * 0.34f), end = Offset(bx + bw - 10f, by + bh * 0.34f), strokeWidth = 2f)
                drawLine(color = lineSoft, start = Offset(bx + 10f, by + bh * 0.58f), end = Offset(bx + bw * 0.72f, by + bh * 0.58f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(color = lineSoft, start = Offset(bx + 10f, by + bh * 0.76f), end = Offset(bx + bw * 0.58f, by + bh * 0.76f), strokeWidth = 2.6f, cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * Floating translucent obsidian-bronze dock bar with a prominent champagne-gold
 * Microphone button on the far right (safe-inset aware for gesture / 3-button nav).
 */
@Composable
fun BronzeFloatingBottomDock(
    items: List<BronzeDockItem>,
    onVoiceClick: () -> Unit,
    modifier: Modifier = Modifier,
    isVoiceListening: Boolean = false
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF171412).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, gold.copy(alpha = 0.22f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    items.forEach { item ->
                        val interaction = remember { MutableInteractionSource() }
                        val pillColor by animateColorAsState(
                            targetValue = if (item.selected) Color(0xFF6B533F) else Color.Transparent,
                            animationSpec = tween(220),
                            label = "dock_pill"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (item.selected) BronzeWarmWhite else BronzeMutedText,
                            animationSpec = tween(220),
                            label = "dock_tint"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(width = 48.dp, height = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(pillColor)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = ripple(bounded = true, radius = 24.dp),
                                    onClick = item.onClick
                                )
                                .testTag(item.testTag)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    onClick = onVoiceClick,
                    shape = CircleShape,
                    color = if (isVoiceListening) accents.emerald else gold,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("dock_voice_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Sesli Asistan",
                            tint = BronzeDarkInk,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Luxury obsidian-bronze big digital speedometer hero card for Android Auto.
 * Replaces the hero radio card with an automotive horology-style bronze arc gauge,
 * giant tabular speed readout, clickable speed limit sign, and live trip stats/toggle.
 */
@Composable
fun BronzeDigitalSpeedHeroCard(
    speedKmh: Float,
    speedLimitKmh: Int,
    isTracking: Boolean,
    isCarHardwareSpeed: Boolean,
    distanceLabel: String,
    avgSpeedKmh: Int,
    maxSpeedKmh: Int,
    onCardClick: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onToggleTrip: () -> Unit,
    modifier: Modifier = Modifier,
    maxScaleKmh: Float = 220f
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val coralAlert = Color(0xFFFF6B57)
    val clampedSpeed = speedKmh.coerceAtLeast(0f)
    val isOverLimit = speedLimitKmh > 0 && clampedSpeed > speedLimitKmh
    val animatedSpeed by animateFloatAsState(
        targetValue = clampedSpeed.coerceAtMost(maxScaleKmh),
        animationSpec = tween(durationMillis = 220),
        label = "bronze_hero_speed"
    )
    val activeAccent by animateColorAsState(
        targetValue = if (isOverLimit) coralAlert else gold,
        animationSpec = tween(durationMillis = 260),
        label = "bronze_hero_accent"
    )
    val borderAccent by animateColorAsState(
        targetValue = if (isOverLimit) coralAlert.copy(alpha = 0.72f) else gold.copy(alpha = 0.30f),
        animationSpec = tween(durationMillis = 260),
        label = "bronze_hero_border"
    )
    val dotColor by animateColorAsState(
        targetValue = when {
            isOverLimit -> coralAlert
            isTracking -> accents.emerald
            else -> gold.copy(alpha = 0.80f)
        },
        animationSpec = tween(durationMillis = 240),
        label = "bronze_hero_source_dot"
    )

    val roundedSpeed = clampedSpeed.roundToInt()

    Surface(
        onClick = onCardClick,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (isOverLimit) 1.5.dp else 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    borderAccent,
                    BronzeCardBorder.copy(alpha = 0.78f),
                    Color(0xFF1F160F).copy(alpha = 0.45f)
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Dijital hız göstergesi, $roundedSpeed kilometre saat. Tam kokpit görünümü için dokunun."
            }
            .testTag("auto_digital_speed_hero_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0E0B09),
                            Color(0xFF18110B),
                            Color(0xFF0A0807)
                        )
                    )
                )
        ) {
            val minSide = minOf(maxWidth.value, maxHeight.value)
            val speedFontSize = (minSide * 0.28f).coerceIn(54f, 96f).sp
            val unitFontSize = (minSide * 0.056f).coerceIn(13f, 17f).sp
            val isCompactHeight = maxHeight < 260.dp

            // Subtle luxury horology-style bronze radial aura & open arc dial
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.50f
                val cy = h * if (isCompactHeight) 0.49f else 0.48f
                val dialDiameter = minOf(w * 0.84f, h * 0.84f)
                val radius = dialDiameter * 0.5f

                // Warm radial backlight behind the digits
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isOverLimit) coralAlert else BronzeCopperGlow).copy(alpha = if (isOverLimit) 0.34f else 0.28f),
                            (if (isOverLimit) coralAlert else BronzeCopper).copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius * 1.38f
                    ),
                    radius = radius * 1.38f,
                    center = Offset(cx, cy)
                )

                val startAngle = 142f
                val sweepTotal = 256f
                val progress = (animatedSpeed / maxScaleKmh).coerceIn(0f, 1f)
                val activeSweep = sweepTotal * progress
                val arcTopLeft = Offset(cx - radius, cy - radius)
                val arcSize = Size(dialDiameter, dialDiameter)
                val trackStroke = (radius * 0.075f).coerceIn(5f, 10f)

                // Outer delicate hairline rim
                drawArc(
                    color = gold.copy(alpha = 0.14f),
                    startAngle = startAngle - 3f,
                    sweepAngle = sweepTotal + 6f,
                    useCenter = false,
                    topLeft = Offset(arcTopLeft.x - trackStroke * 1.15f, arcTopLeft.y - trackStroke * 1.15f),
                    size = Size(arcSize.width + trackStroke * 2.3f, arcSize.height + trackStroke * 2.3f),
                    style = Stroke(width = 1.4f, cap = StrokeCap.Round)
                )

                // Main brushed-obsidian track arc
                drawArc(
                    color = Color(0xFF2B211A).copy(alpha = 0.85f),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )

                // Refined precision tick marks (every 10 km/s, major every 20 km/s)
                val tickCount = 22
                val innerBase = radius - trackStroke * 0.95f
                for (i in 0..tickCount) {
                    val frac = i / tickCount.toFloat()
                    val angleDeg = startAngle + sweepTotal * frac
                    val angleRad = angleDeg * (PI / 180.0)
                    val isMajor = i % 2 == 0
                    val tickLen = if (isMajor) radius * 0.095f else radius * 0.052f
                    val isLit = frac <= progress && progress > 0.004f
                    val isOverTick = speedLimitKmh > 0 && (frac * maxScaleKmh) > speedLimitKmh

                    val tickColor = when {
                        isLit && isOverTick -> coralAlert.copy(alpha = 0.92f)
                        isLit -> gold.copy(alpha = 0.90f)
                        isOverTick -> coralAlert.copy(alpha = 0.28f)
                        isMajor -> BronzeWarmWhite.copy(alpha = 0.26f)
                        else -> BronzeMutedText.copy(alpha = 0.16f)
                    }

                    val x1 = cx + (innerBase * cos(angleRad)).toFloat()
                    val y1 = cy + (innerBase * sin(angleRad)).toFloat()
                    val x2 = cx + ((innerBase - tickLen) * cos(angleRad)).toFloat()
                    val y2 = cy + ((innerBase - tickLen) * sin(angleRad)).toFloat()
                    drawLine(
                        color = tickColor,
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = if (isMajor) 2.4f else 1.4f,
                        cap = StrokeCap.Round
                    )
                }

                // Active glowing champagne-bronze sweep arc
                if (activeSweep > 0.5f) {
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = if (isOverLimit) {
                                listOf(gold, coralAlert, Color(0xFFFF8F7A))
                            } else {
                                listOf(BronzeCopper, gold, BronzeGoldSoft)
                            },
                            start = Offset(cx - radius, cy + radius * 0.4f),
                            end = Offset(cx + radius, cy - radius * 0.5f)
                        ),
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                    )

                    // Glowing tip marker
                    val tipRad = (startAngle + activeSweep) * (PI / 180.0)
                    val tx = cx + (radius * cos(tipRad)).toFloat()
                    val ty = cy + (radius * sin(tipRad)).toFloat()
                    drawCircle(
                        color = activeAccent.copy(alpha = 0.36f),
                        radius = trackStroke * 1.45f,
                        center = Offset(tx, ty)
                    )
                    drawCircle(
                        color = BronzeWarmWhite,
                        radius = trackStroke * 0.52f,
                        center = Offset(tx, ty)
                    )
                }
            }

            // Bottom subtle vignette for crisp footer readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                BronzeObsidianBg.copy(alpha = 0.62f)
                            )
                        )
                    )
            )

            // Top row: Live source pill (left) + tappable Speed Limit disc (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xFF1A1410).copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, gold.copy(alpha = 0.24f)),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = if (isCarHardwareSpeed) "ARAÇ HIZI" else "GPS HIZ",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BronzeWarmWhite.copy(alpha = 0.90f),
                            letterSpacing = 0.9.sp,
                            maxLines = 1
                        )
                    }
                }

                // 48dp minimum touch target European speed limit badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            onClick = onCycleSpeedLimit
                        )
                        .semantics {
                            contentDescription = if (speedLimitKmh > 0) {
                                "Hız limiti $speedLimitKmh kilometre saat. Değiştirmek için dokunun."
                            } else {
                                "Hız limiti kapalı. Ayarlamak için dokunun."
                            }
                        }
                        .testTag("auto_speed_limit_badge")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (speedLimitKmh > 0) Color(0xFFF6F2EC) else Color(0xFF1A1410).copy(alpha = 0.88f),
                        border = BorderStroke(
                            width = if (speedLimitKmh > 0) 3.5.dp else 1.2.dp,
                            color = when {
                                isOverLimit -> coralAlert
                                speedLimitKmh > 0 -> Color(0xFFD94A38)
                                else -> gold.copy(alpha = 0.36f)
                            }
                        ),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (speedLimitKmh > 0) "$speedLimitKmh" else "—",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = if (speedLimitKmh >= 100) 12.sp else 14.sp,
                                color = if (speedLimitKmh > 0) Color(0xFF191410) else BronzeMutedText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Center giant tabular digital speed readout
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = if (isCompactHeight) 14.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "$roundedSpeed",
                    style = TextStyle(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = speedFontSize,
                        lineHeight = speedFontSize,
                        color = if (isOverLimit) coralAlert else BronzeWarmWhite,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "km/s",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = unitFontSize,
                    color = if (isOverLimit) coralAlert.copy(alpha = 0.92f) else activeAccent,
                    letterSpacing = 2.sp,
                    maxLines = 1
                )
                if (isOverLimit) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = coralAlert.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, coralAlert.copy(alpha = 0.7f)),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "LİMİT AŞILDI",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = coralAlert,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            // Bottom telemetry strip + tactile Start/Stop trip pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    BronzeSpeedStatItem(label = "MESAFE", value = distanceLabel, accent = gold)
                    BronzeSpeedStatItem(label = "ORT", value = "$avgSpeedKmh", accent = BronzeWarmWhite)
                    BronzeSpeedStatItem(label = "MAKS", value = "$maxSpeedKmh", accent = BronzeWarmWhite)
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    onClick = onToggleTrip,
                    shape = CircleShape,
                    color = if (isTracking) Color(0xFF2B2018).copy(alpha = 0.94f) else gold,
                    border = if (isTracking) BorderStroke(1.dp, accents.emerald.copy(alpha = 0.72f)) else null,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_speed_trip_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (isTracking) "Sürüşü bitir" else "Sürüşü başlat",
                            tint = if (isTracking) accents.emerald else BronzeDarkInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isTracking) "Bitir" else "Başlat",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isTracking) BronzeWarmWhite else BronzeDarkInk,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BronzeSpeedStatItem(
    label: String,
    value: String,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = BronzeMutedText,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = accent,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

