package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
