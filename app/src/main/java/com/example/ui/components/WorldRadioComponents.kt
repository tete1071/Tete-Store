package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.radio.RadioCountry
import com.example.data.radio.RadioStation
import com.example.data.radio.countryFlag
import com.example.data.radio.qualityBadge
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RadioGoldAccent = Color(0xFFD8BF8A)
private val RadioCardSurface = Color(0xFF1A1B1E)
private val RadioIconTileBg = Color(0xFF282A2F)

@Composable
fun RadioEmblemHero(
    isPlaying: Boolean,
    isBuffering: Boolean,
    accentColor: Color = RadioGoldAccent,
    flagEmoji: String? = null,
    diameter: Dp = 168.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radio_hero_ring")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 14000 else 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radio_spin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "radio_pulse"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(diameter)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerRadius = size.minDimension * 0.46f
            val tickInner = size.minDimension * 0.42f
            val ringRadius = size.minDimension * 0.36f
            val innerDiscRadius = size.minDimension * 0.30f

            // Subtle ambient glow
            if (isPlaying || isBuffering) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.22f * pulse),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.50f
                    ),
                    radius = size.minDimension * 0.50f,
                    center = center
                )
            }

            // Outer radial tick dial (matches reference screenshot)
            val tickCount = 72
            for (i in 0 until tickCount) {
                val angleDeg = (i.toFloat() / tickCount) * 360f + if (isPlaying) spin else 0f
                val rad = angleDeg * (PI / 180.0)
                val start = Offset(
                    center.x + (tickInner * cos(rad)).toFloat(),
                    center.y + (tickInner * sin(rad)).toFloat()
                )
                val end = Offset(
                    center.x + (outerRadius * cos(rad)).toFloat(),
                    center.y + (outerRadius * sin(rad)).toFloat()
                )
                val isMajor = i % 6 == 0
                drawLine(
                    color = if (isPlaying && isMajor) {
                        accentColor.copy(alpha = 0.65f)
                    } else {
                        Color.White.copy(alpha = if (isMajor) 0.28f else 0.16f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Middle dark bezel + warm gold/accent sweep arc
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
            val sweepStart = if (isPlaying || isBuffering) spin else -85f
            val sweepAngle = if (isPlaying) 120f else 85f
            drawArc(
                color = accentColor.copy(alpha = if (isPlaying) 0.90f else 0.55f),
                startAngle = sweepStart,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Recessed inner circle
            drawCircle(
                color = Color(0xFF16181C),
                radius = innerDiscRadius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = innerDiscRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        when {
            isBuffering -> CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 3.dp,
                modifier = Modifier.size(diameter * 0.24f)
            )
            !flagEmoji.isNullOrBlank() -> Text(
                text = flagEmoji,
                fontSize = (diameter.value * 0.26f).sp
            )
            else -> Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                contentDescription = "Radyo",
                tint = if (isPlaying) accentColor else Color.White.copy(alpha = 0.56f),
                modifier = Modifier.size(diameter * 0.28f)
            )
        }
    }
}

@Composable
fun RadioCountryRowCard(
    country: RadioCountry,
    accentColor: Color = RadioGoldAccent,
    isActive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (isActive) accentColor.copy(alpha = 0.14f) else RadioCardSurface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) accentColor.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f)
        ),
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = RadioIconTileBg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (country.flag.isNotBlank()) {
                        Text(
                            text = country.flag,
                            fontSize = 24.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = country.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        country.isoCode == RadioCountry.CODE_FAVORITES -> "${country.stationCount} favori istasyon"
                        country.isoCode == RadioCountry.CODE_CUSTOM -> "${country.stationCount} özel istasyon"
                        else -> "${formatStationCount(country.stationCount)} istasyon"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MonoFontFamily,
                    color = Color.White.copy(alpha = 0.56f),
                    maxLines = 1
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun RadioStationDirectoryCard(
    station: RadioStation,
    isSelected: Boolean,
    isPlaying: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    accentColor: Color = RadioGoldAccent,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val activeAccent = if (isSelected && isPlaying) accents.emerald else accentColor
    val subtitle = rememberSubtitle(station)

    Surface(
        onClick = onSelect,
        color = if (isSelected) activeAccent.copy(alpha = 0.14f) else RadioCardSurface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) activeAccent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.08f)
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 62.dp else 68.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = if (onToggleFavorite != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = RadioIconTileBg,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.size(if (compact) 40.dp else 44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isSelected && isPlaying) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Çalıyor",
                            tint = accents.emerald,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = station.countryFlag,
                            fontSize = if (compact) 19.sp else 21.sp
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = station.name,
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected && isPlaying) accents.emerald else Color.White.copy(alpha = 0.54f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (station.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (station.isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                        tint = if (station.isFavorite) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.42f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private fun rememberSubtitle(station: RadioStation): String {
    val parts = buildList {
        if (station.genre.isNotBlank()) add(station.genre)
        val quality = station.qualityBadge
        if (quality.isNotBlank()) add(quality)
    }
    return parts.joinToString(" • ").ifBlank { station.country }
}

fun formatStationCount(count: Int): String {
    return count.toString()
        .reversed()
        .chunked(3)
        .joinToString(".")
        .reversed()
}
