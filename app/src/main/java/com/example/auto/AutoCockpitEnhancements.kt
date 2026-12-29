package com.example.auto

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.CircularProgressIndicator
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.YolDostuApplication
import com.example.data.local.AutoHomeLayout
import com.example.data.local.AutoRightPanelMode
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.EqualizerPreset
import com.example.data.local.SpeedometerStyle
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.location.LaunchTimerPhase
import com.example.location.LaunchTimerState
import com.example.location.MotionTelemetry
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.swatchColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AutoPipMode(val label: String) {
    NONE("Kapalı"),
    RADIO("Mini Radyo"),
    TV("Mini TV")
}

@Composable
fun AutoWallpaperBackground(
    style: AutoWallpaperStyle,
    cinemaNightMode: Boolean,
    weatherCondition: String = "",
    hourOfDay: Int = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) },
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val normalizedWeather = remember(weatherCondition) { weatherCondition.lowercase(Locale("tr", "TR")) }
    val atmosphereColor = remember(normalizedWeather, hourOfDay, accents.cyan, accents.emerald, accents.amber) {
        when {
            normalizedWeather.contains("fırtına") || normalizedWeather.contains("gök gürült") ->
                Color(0xFF3E4F8F)
            normalizedWeather.contains("yağmur") || normalizedWeather.contains("sağanak") || normalizedWeather.contains("çise") ->
                Color(0xFF1F5D8C)
            normalizedWeather.contains("kar") || normalizedWeather.contains("buz") ->
                Color(0xFF6BA6D6)
            normalizedWeather.contains("sis") || normalizedWeather.contains("pus") ->
                Color(0xFF4F6472)
            hourOfDay in 6..18 && (normalizedWeather.contains("açık") || normalizedWeather.contains("güneş")) ->
                accents.amber
            hourOfDay in 19..21 ->
                Color(0xFF5D3A6A)
            hourOfDay !in 6..19 ->
                Color(0xFF112A4A)
            else -> accents.cyan
        }
    }

    Box(modifier = modifier) {
        when (style) {
            AutoWallpaperStyle.BRONZE_AURA -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFF070605))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF7D4E2F).copy(alpha = if (cinemaNightMode) 0.22f else 0.34f),
                                Color(0xFF331E12).copy(alpha = if (cinemaNightMode) 0.14f else 0.20f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.28f, size.height * 0.36f),
                            radius = size.maxDimension * 0.56f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFDFBA95).copy(alpha = if (cinemaNightMode) 0.06f else 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.78f, size.height * 0.72f),
                            radius = size.maxDimension * 0.52f
                        )
                    )
                }
            }
            AutoWallpaperStyle.CARBON_CYAN -> {
                Image(
                    painter = painterResource(id = R.drawable.img_bg_carbon_cyan_1797617936564),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            AutoWallpaperStyle.SPORT_CRIMSON -> {
                Image(
                    painter = painterResource(id = R.drawable.img_bg_sport_crimson_1797617935790),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            AutoWallpaperStyle.NIGHT_AURORA -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFF03070B))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accents.emerald.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.16f, size.height * 0.18f),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accents.cyan.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.22f),
                            radius = size.maxDimension * 0.62f
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF020408).copy(alpha = 0.85f)
                            )
                        )
                    )
                }
            }
            AutoWallpaperStyle.NONE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF101929),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )
            }
        }

        // Subtle weather & time-of-day atmospheric tint (safe pure Compose gradients)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseAlpha = if (cinemaNightMode) 0.10f else 0.22f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        atmosphereColor.copy(alpha = baseAlpha),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.22f, size.height * 0.12f),
                    radius = size.maxDimension * 0.58f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accents.cyan.copy(alpha = baseAlpha * 0.65f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.85f),
                    radius = size.maxDimension * 0.48f
                )
            )
        }

        // Dark scrim keeps foreground gauges razor-sharp; Cinema Night Mode deepens dimming for low-glare driving.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (cinemaNightMode) {
                        Color.Black.copy(alpha = 0.72f)
                    } else {
                        Color(0xFF04070D).copy(alpha = 0.36f)
                    }
                )
        )
    }
}

@Composable
fun AutoBrandBadgeEmblem(
    badge: CarBrandBadge,
    accent: Color,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        Color(0xFF0B111C).copy(alpha = 0.94f)
                    )
                ),
                radius = r
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent,
                        Color.White.copy(alpha = 0.8f),
                        accent.copy(alpha = 0.45f)
                    )
                ),
                radius = r - 2.dp.toPx(),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = r * 0.78f,
                style = Stroke(width = 1.dp.toPx())
            )
            if (badge == CarBrandBadge.MAZDA) {
                // Sleek minimalist winged emblem inside oval ring
                val cx = center.x
                val cy = center.y
                val w = r * 0.66f
                val wingPath = Path().apply {
                    moveTo(cx - w, cy - r * 0.08f)
                    quadraticTo(cx - w * 0.45f, cy - r * 0.25f, cx, cy + r * 0.18f)
                    quadraticTo(cx + w * 0.45f, cy - r * 0.25f, cx + w, cy - r * 0.08f)
                }
                val outerArc = Path().apply {
                    moveTo(cx - w, cy + r * 0.02f)
                    quadraticTo(cx - w * 0.65f, cy + r * 0.45f, cx, cy + r * 0.46f)
                    quadraticTo(cx + w * 0.65f, cy + r * 0.45f, cx + w, cy + r * 0.02f)
                }
                val topArc = Path().apply {
                    moveTo(cx - w, cy - r * 0.08f)
                    quadraticTo(cx - w * 0.6f, cy - r * 0.48f, cx, cy - r * 0.48f)
                    quadraticTo(cx + w * 0.6f, cy - r * 0.48f, cx + w, cy - r * 0.08f)
                }
                val strokeW = (r * 0.11f).coerceAtLeast(1.4f)
                drawPath(outerArc, color = Color.White.copy(alpha = 0.92f), style = Stroke(width = strokeW))
                drawPath(topArc, color = Color.White.copy(alpha = 0.92f), style = Stroke(width = strokeW))
                drawPath(wingPath, color = accent, style = Stroke(width = strokeW * 1.05f))
            }
        }
        if (badge != CarBrandBadge.MAZDA) {
            Text(
                text = badge.monogram,
                color = Color.White,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.34f).sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AutoTurkishPlateBadge(
    plate: String,
    modifier: Modifier = Modifier
) {
    if (plate.isBlank()) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, Color(0xFF1E293B)),
        color = Color(0xFFF8FAFC),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(30.dp)
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(22.dp)
                    .background(Color(0xFF003399))
                    .padding(bottom = 3.dp)
            ) {
                Text(
                    text = "TR",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
            Text(
                text = plate.uppercase(Locale.forLanguageTag("tr-TR")),
                color = Color(0xFF0F172A),
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                letterSpacing = 1.sp,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
    }
}

@Composable
fun AutoBrandWelcomeSplash(
    visible: Boolean,
    badge: CarBrandBadge,
    modelLabel: String,
    licensePlate: String,
    weatherText: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val clockText = remember(visible) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR")).format(Date())
    }
    val transition = rememberInfiniteTransition(label = "brandGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brandGlowPulse"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(420)),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF03060B).copy(alpha = 0.97f))
                .clickable(onClick = onDismiss)
        ) {
            if (badge == CarBrandBadge.MAZDA) {
                Image(
                    painter = painterResource(id = R.drawable.img_mazda3_sedan_white_1797619143433),
                    contentDescription = "2011 Mazda 3 Sedan Beyaz",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF03060B).copy(alpha = 0.74f),
                                    Color(0xFF03060B).copy(alpha = 0.25f),
                                    Color(0xFF03060B).copy(alpha = 0.88f)
                                )
                            )
                        )
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accents.cyan.copy(alpha = 0.22f * pulse),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.56f
                        )
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (badge == CarBrandBadge.MAZDA) Arrangement.SpaceBetween else Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoBrandBadgeEmblem(
                        badge = badge,
                        accent = accents.cyan,
                        size = if (badge == CarBrandBadge.MAZDA) 58.dp else 92.dp
                    )
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = badge.label.uppercase(Locale.forLanguageTag("tr-TR")),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp,
                            color = Color.White
                        )
                        if (modelLabel.isNotBlank()) {
                            Text(
                                text = modelLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = accents.cyan,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (licensePlate.isNotBlank()) {
                        AutoTurkishPlateBadge(plate = licensePlate)
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.48f)),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "$clockText • $weatherText • İyi Sürüşler",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    Text(
                        text = "Geçmek için dokunun",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

@Composable
fun AutoAudioSpectrumVisualizer(
    isPlaying: Boolean,
    isBuffering: Boolean,
    eqPreset: EqualizerPreset,
    accentColor: Color,
    barCount: Int = 20,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "audioSpectrum")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isPlaying) 1350 else 2800,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "spectrumPhase"
    )

    Canvas(modifier = modifier) {
        val gap = 4.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
        val maxH = size.height

        for (i in 0 until barCount) {
            val normPos = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val eqWeight = when (eqPreset) {
                EqualizerPreset.BASS_BOOST -> if (normPos < 0.35f) 1.15f else 0.72f
                EqualizerPreset.VOICE -> if (normPos in 0.25f..0.75f) 1.08f else 0.52f
                EqualizerPreset.NIGHT -> 0.58f
                EqualizerPreset.NORMAL -> 0.88f
            }

            val amp = when {
                isPlaying -> {
                    val w1 = (sin(phase * 1.4f + i * 0.72f) + 1f) * 0.5f
                    val w2 = (sin(phase * 2.1f - i * 0.48f) + 1f) * 0.5f
                    val base = (0.22f + (w1 * 0.52f + w2 * 0.26f) * eqWeight).coerceIn(0.16f, 0.96f)
                    base
                }
                isBuffering -> {
                    val wave = (sin(phase * 1.6f + i * 0.55f) + 1f) * 0.5f
                    0.14f + wave * 0.28f
                }
                else -> 0.10f
            }

            val barHeight = (maxH * amp).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            val y = maxH - barHeight

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (eqPreset == EqualizerPreset.NIGHT) accentColor.copy(alpha = 0.65f) else accentColor,
                        accentColor.copy(alpha = 0.22f)
                    ),
                    startY = y,
                    endY = maxH
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun AutoEqualizerBar(
    activePreset: EqualizerPreset,
    onSelect: (EqualizerPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(EqualizerPreset.entries, key = { it.name }) { preset ->
            val shortLabel = when (preset) {
                EqualizerPreset.NORMAL -> "Normal"
                EqualizerPreset.VOICE -> "Konuşma"
                EqualizerPreset.BASS_BOOST -> "Bas +"
                EqualizerPreset.NIGHT -> "Gece EQ"
            }
            val selected = activePreset == preset
            FilterChip(
                selected = selected,
                onClick = { onSelect(preset) },
                label = {
                    Text(
                        text = shortLabel,
                        maxLines = 1,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accents.cyan.copy(alpha = 0.25f),
                    selectedLabelColor = accents.cyan
                ),
                modifier = Modifier.height(48.dp)
            )
        }
    }
}

@Composable
fun AutoAmbientEdgeGlow(
    speedKmh: Float,
    speedLimitKmh: Int,
    currentG: Float,
    cinemaNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val isOverLimit = speedLimitKmh > 0 && speedKmh > speedLimitKmh
    val isHighG = currentG >= 0.45f
    val isFast = speedKmh >= 100f

    val glowColor = when {
        isOverLimit -> accents.coral
        isHighG -> accents.amber
        isFast -> accents.emerald
        else -> accents.cyan
    }

    val pulseDurationMs = when {
        isOverLimit -> 650
        isHighG -> 850
        isFast -> 1600
        else -> 2800
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ambientEdgeGlow")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = pulseDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientPulse"
    )

    val intensityScale = when {
        cinemaNightMode -> 0.42f
        isOverLimit -> 0.92f
        isHighG -> 0.85f
        isFast -> 0.72f
        else -> 0.56f
    }
    val edgeAlpha = (pulse * intensityScale).coerceIn(0.18f, 0.92f)
    val glowThicknessDp = if (isOverLimit || isHighG) 32.dp else 22.dp
    val coreStrokeDp = if (isOverLimit || isHighG) 3.dp else 2.dp

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = glowThicknessDp.toPx()
        val w = size.width
        val h = size.height

        // Top edge glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(glowColor.copy(alpha = edgeAlpha * 0.6f), Color.Transparent),
                startY = 0f,
                endY = t
            ),
            topLeft = Offset.Zero,
            size = Size(w, t)
        )
        // Bottom edge glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, glowColor.copy(alpha = edgeAlpha * 0.6f)),
                startY = h - t,
                endY = h
            ),
            topLeft = Offset(0f, h - t),
            size = Size(w, t)
        )
        // Left edge glow
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(glowColor.copy(alpha = edgeAlpha * 0.62f), Color.Transparent),
                startX = 0f,
                endX = t
            ),
            topLeft = Offset.Zero,
            size = Size(t, h)
        )
        // Right edge glow
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, glowColor.copy(alpha = edgeAlpha * 0.62f)),
                startX = w - t,
                endX = w
            ),
            topLeft = Offset(w - t, 0f),
            size = Size(t, h)
        )

        // Crisp inner LED hairline
        val halfStroke = coreStrokeDp.toPx() / 2f
        drawRect(
            color = glowColor.copy(alpha = (edgeAlpha * 0.9f).coerceAtMost(0.95f)),
            topLeft = Offset(halfStroke, halfStroke),
            size = Size(w - coreStrokeDp.toPx(), h - coreStrokeDp.toPx()),
            style = Stroke(width = coreStrokeDp.toPx())
        )
    }
}

@Composable
fun AutoSportSpeedGraphCard(
    speedHistory: List<Float>,
    currentSpeedKmh: Float,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val peakSpeed = remember(speedHistory, currentSpeedKmh) {
        maxOf(currentSpeedKmh, speedHistory.maxOrNull() ?: 0f)
    }
    val chartMax = remember(peakSpeed) {
        when {
            peakSpeed <= 60f -> 80f
            peakSpeed <= 110f -> 130f
            peakSpeed <= 160f -> 180f
            else -> (peakSpeed * 1.15f).coerceAtLeast(220f)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HIZ–ZAMAN GRAFİĞİ",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = accents.cyan,
                    maxLines = 1
                )
                Text(
                    text = "Tepe ${peakSpeed.roundToInt()} km/s",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accents.amber,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val padY = 6.dp.toPx()
                    val usableH = (h - padY * 2f).coerceAtLeast(8f)

                    // Subtle horizontal reference grid lines
                    listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                        val gy = padY + usableH * frac
                        drawLine(
                            color = Color.White.copy(alpha = 0.1f),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val samples = if (speedHistory.size >= 2) {
                        speedHistory
                    } else {
                        listOf(0f, currentSpeedKmh)
                    }
                    val stepX = if (samples.size > 1) w / (samples.size - 1) else w

                    val linePath = Path()
                    val areaPath = Path()
                    var lastX = 0f
                    var lastY = h - padY

                    samples.forEachIndexed { idx, spd ->
                        val x = idx * stepX
                        val norm = (spd / chartMax).coerceIn(0f, 1f)
                        val y = padY + usableH * (1f - norm)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            areaPath.moveTo(x, h)
                            areaPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            areaPath.lineTo(x, y)
                        }
                        lastX = x
                        lastY = y
                    }
                    areaPath.lineTo(lastX, h)
                    areaPath.close()

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accents.cyan.copy(alpha = 0.36f),
                                accents.cyan.copy(alpha = 0.02f)
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = accents.cyan,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawCircle(
                        color = accents.cyan.copy(alpha = 0.35f),
                        radius = 7.dp.toPx(),
                        center = Offset(lastX, lastY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.5.dp.toPx(),
                        center = Offset(lastX, lastY)
                    )
                }
            }
        }
    }
}

@Composable
fun AutoSportCockpitView(
    speedKmh: Float,
    motion: MotionTelemetry,
    launchState: LaunchTimerState,
    activeTheme: CockpitThemePreset,
    speedHistory: List<Float> = emptyList(),
    onArmLaunch: () -> Unit,
    onResetLaunch: () -> Unit,
    onResetPeakG: () -> Unit,
    onSelectTheme: (CockpitThemePreset) -> Unit,
    onBackToSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val currentG = hypot(motion.lateralG, motion.longitudinalG)
    val isHighG = currentG >= 0.45f
    val gCardBorderColor = if (isHighG) {
        if (currentG >= 0.70f) accents.coral else accents.amber
    } else {
        accents.cyan.copy(alpha = 0.5f)
    }

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left: Live 2D G-Force Ball Gauge
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
            border = BorderStroke(if (isHighG) 2.5.dp else 1.5.dp, gCardBorderColor),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "G-FORCE ÖLÇER",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = if (isHighG) gCardBorderColor else accents.cyan
                            )
                            if (isHighG) {
                                Surface(
                                    color = gCardBorderColor.copy(alpha = 0.22f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = if (currentG >= 0.70f) "YÜKSEK G" else "SERT",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = gCardBorderColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (motion.hasSensor) "Canlı ivmeölçer" else "Sensör bulunamadı",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onResetPeakG,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Peak", maxLines = 1)
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .padding(6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f - 8.dp.toPx()

                        // Concentric G rings (0.5G, 1.0G, 1.5G)
                        listOf(0.33f, 0.66f, 1f).forEachIndexed { idx, frac ->
                            drawCircle(
                                color = if (idx == 2) accents.coral.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.16f),
                                radius = maxR * frac,
                                center = c,
                                style = Stroke(width = if (idx == 1) 2.dp.toPx() else 1.2.dp.toPx())
                            )
                        }
                        // Crosshair
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(c.x - maxR, c.y),
                            end = Offset(c.x + maxR, c.y),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(c.x, c.y - maxR),
                            end = Offset(c.x, c.y + maxR),
                            strokeWidth = 1.dp.toPx()
                        )

                        // Peak halo ring
                        val peakNorm = (motion.peakG / 1.5f).coerceIn(0f, 1f)
                        if (peakNorm > 0.05f) {
                            drawCircle(
                                color = accents.amber.copy(alpha = 0.55f),
                                radius = maxR * peakNorm,
                                center = c,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        // Live ball position
                        val normX = (motion.lateralG / 1.5f).coerceIn(-1f, 1f)
                        val normY = (motion.longitudinalG / 1.5f).coerceIn(-1f, 1f)
                        val ball = Offset(c.x + normX * maxR, c.y + normY * maxR)

                        drawLine(
                            color = accents.cyan.copy(alpha = 0.65f),
                            start = c,
                            end = ball,
                            strokeWidth = 3.dp.toPx()
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accents.cyan, accents.cyan.copy(alpha = 0.12f)),
                                center = ball,
                                radius = 18.dp.toPx()
                            ),
                            radius = 18.dp.toPx(),
                            center = ball
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 7.dp.toPx(),
                            center = ball
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoMiniMetricCard(
                        label = "Anlık G",
                        value = String.format(Locale.US, "%.2f G", currentG),
                        accent = accents.cyan,
                        modifier = Modifier.weight(1f)
                    )
                    AutoMiniMetricCard(
                        label = "Maks (Peak)",
                        value = String.format(Locale.US, "%.2f G", motion.peakG),
                        accent = accents.amber,
                        modifier = Modifier.weight(1f)
                    )
                    AutoMiniMetricCard(
                        label = "Yanal / Boyl.",
                        value = String.format(Locale.US, "%.1f / %.1f", motion.lateralG, motion.longitudinalG),
                        accent = accents.emerald,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Right: 0-100 Timer + Tilt Horizon + Quick Theme Switcher
        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 0-100 km/h Launch Timer Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                border = BorderStroke(
                    1.5.dp,
                    when (launchState.phase) {
                        LaunchTimerPhase.RUNNING -> accents.emerald
                        LaunchTimerPhase.ARMED -> accents.amber
                        LaunchTimerPhase.FINISHED -> accents.cyan
                        LaunchTimerPhase.IDLE -> accents.cardBorder
                    }
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = accents.amber, modifier = Modifier.size(20.dp))
                            Text(
                                text = "0–100 KM/S KRONOMETRE",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = when (launchState.phase) {
                                LaunchTimerPhase.RUNNING -> accents.emerald.copy(alpha = 0.2f)
                                LaunchTimerPhase.ARMED -> accents.amber.copy(alpha = 0.22f)
                                LaunchTimerPhase.FINISHED -> accents.cyan.copy(alpha = 0.22f)
                                LaunchTimerPhase.IDLE -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CircleShape
                        ) {
                            Text(
                                text = launchState.phase.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when (launchState.phase) {
                                    LaunchTimerPhase.RUNNING -> accents.emerald
                                    LaunchTimerPhase.ARMED -> accents.amber
                                    LaunchTimerPhase.FINISHED -> accents.cyan
                                    LaunchTimerPhase.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f s", launchState.elapsedSec),
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 36.sp,
                            color = Color.White
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Hız: ${speedKmh.roundToInt()} km/s",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = accents.cyan
                            )
                            Text(
                                text = "0–60: ${launchState.split0To60Sec?.let { String.format(Locale.US, "%.2f s", it) } ?: "--"} • En İyi: ${launchState.bestResultSec?.let { String.format(Locale.US, "%.2f s", it) } ?: "--"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accents.amber
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onArmLaunch,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.emerald,
                                contentColor = Color(0xFF042218)
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (launchState.phase == LaunchTimerPhase.ARMED) "Hazır • Kalkış Yap" else "Ölçümü Hazırla",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onResetLaunch,
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                        ) {
                            Text("Sıfırla", maxLines = 1)
                        }
                    }
                }
            }

            // Live Speed-vs-Time Graph + Pitch & Roll Artificial Horizon Tilt
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutoSportSpeedGraphCard(
                    speedHistory = speedHistory,
                    currentSpeedKmh = speedKmh,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxHeight(0.86f)
                                .aspectRatio(1f)
                        ) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val r = size.minDimension / 2f - 4.dp.toPx()
                            drawCircle(color = Color(0xFF0B1322), radius = r, center = c)
                            rotate(degrees = -motion.rollDeg.coerceIn(-35f, 35f), pivot = c) {
                                val pitchOffset = (motion.pitchDeg.coerceIn(-30f, 30f) / 30f) * (r * 0.6f)
                                drawLine(
                                    color = accents.cyan,
                                    start = Offset(c.x - r * 0.78f, c.y + pitchOffset),
                                    end = Offset(c.x + r * 0.78f, c.y + pitchOffset),
                                    strokeWidth = 3.dp.toPx()
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = 0.35f),
                                    start = Offset(c.x - r * 0.35f, c.y + pitchOffset - r * 0.25f),
                                    end = Offset(c.x + r * 0.35f, c.y + pitchOffset - r * 0.25f),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = 0.35f),
                                    start = Offset(c.x - r * 0.35f, c.y + pitchOffset + r * 0.25f),
                                    end = Offset(c.x + r * 0.35f, c.y + pitchOffset + r * 0.25f),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                            val p = Path().apply {
                                moveTo(c.x - 14.dp.toPx(), c.y + 4.dp.toPx())
                                lineTo(c.x, c.y - 4.dp.toPx())
                                lineTo(c.x + 14.dp.toPx(), c.y + 4.dp.toPx())
                            }
                            drawPath(path = p, color = accents.amber, style = Stroke(width = 2.5.dp.toPx()))
                            drawCircle(
                                color = accents.cyan.copy(alpha = 0.55f),
                                radius = r,
                                center = c,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "EĞİM",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = String.format(Locale.US, "Ön %+.0f°", motion.pitchDeg),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (abs(motion.pitchDeg) > 15f) accents.amber else accents.cyan,
                                maxLines = 1
                            )
                            Text(
                                text = String.format(Locale.US, "Yan %+.0f°", motion.rollDeg),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (abs(motion.rollDeg) > 15f) accents.coral else accents.emerald,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Quick Theme Switcher + Back
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onBackToSpeed,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kokpit", maxLines = 1)
                }
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(CockpitThemePreset.entries, key = { it.name }) { preset ->
                        FilterChip(
                            selected = activeTheme == preset,
                            onClick = { onSelectTheme(preset) },
                            label = { Text(preset.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accents.cyan.copy(alpha = 0.25f),
                                selectedLabelColor = accents.cyan
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AutoStyleCustomizerDialog(
    activeTheme: CockpitThemePreset,
    activeWallpaper: AutoWallpaperStyle,
    activeBrand: CarBrandBadge,
    licensePlate: String = "",
    cinemaNightMode: Boolean,
    ambientEdgeGlowEnabled: Boolean = true,
    autoHideCockpitChrome: Boolean = true,
    activeRightPanelMode: AutoRightPanelMode = AutoRightPanelMode.AUTO_MEDIA,
    activeHomeLayout: AutoHomeLayout = AutoHomeLayout.CLASSIC_SPLIT,
    activeSpeedometerStyle: SpeedometerStyle = SpeedometerStyle.CLASSIC,
    onSelectTheme: (CockpitThemePreset) -> Unit,
    onSelectWallpaper: (AutoWallpaperStyle) -> Unit,
    onSelectBrand: (CarBrandBadge) -> Unit,
    onSelectRightPanelMode: (AutoRightPanelMode) -> Unit = {},
    onSelectHomeLayout: (AutoHomeLayout) -> Unit = {},
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit = {},
    onToggleAutoHideCockpitChrome: () -> Unit = {},
    onToggleCinemaNightMode: () -> Unit,
    onToggleAmbientEdgeGlow: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, accents.cyan.copy(alpha = 0.65f)),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = accents.cyan)
                        Text(
                            text = "Kokpit Görünümü & Marka",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (licensePlate.isNotBlank()) {
                            AutoTurkishPlateBadge(plate = licensePlate)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                    }
                }

                // Cinema Night Mode row
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = accents.amber)
                            Column {
                                Text("Gece Sinema Modu", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Göz yormayan ultra koyu sürüş görünümü",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = cinemaNightMode,
                            onCheckedChange = { onToggleCinemaNightMode() }
                        )
                    }
                }

                // Ambient Edge LED Glow row
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accents.cyan)
                            Column {
                                Text("Ambiyans Kenar LED Işığı", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Hıza ve G-Force'a duyarlı nefes alan kenar şeridi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = ambientEdgeGlowEnabled,
                            onCheckedChange = { onToggleAmbientEdgeGlow() }
                        )
                    }
                }

                // Auto-hide cockpit chrome (calm immersive mode)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = accents.emerald)
                            Column {
                                Text("Sakin Mod (Yazıları Otomatik Gizle)", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "6 saniye sonra sadece kadran ve harita/medya kalır; dokununca açılır",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = autoHideCockpitChrome,
                            onCheckedChange = { onToggleAutoHideCockpitChrome() }
                        )
                    }
                }

                // Speedometer style selector cards
                Text("Kadran Tipi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accents.cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SpeedometerStyle.entries, key = { it.name }) { gaugeStyle ->
                        val selected = activeSpeedometerStyle == gaugeStyle
                        Surface(
                            onClick = { onSelectSpeedometerStyle(gaugeStyle) },
                            color = if (selected) accents.cyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) accents.cyan else accents.cardBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(176.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = if (selected) accents.cyan else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = gaugeStyle.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) accents.cyan else Color.White,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = gaugeStyle.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                // Home layout selector cards
                Text("Ana Ekran Düzeni", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accents.cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutoHomeLayout.entries, key = { it.name }) { layout ->
                        val selected = activeHomeLayout == layout
                        val icon = when (layout) {
                            AutoHomeLayout.CLASSIC_SPLIT -> Icons.Rounded.ViewQuilt
                            AutoHomeLayout.MEDIA_FIRST -> Icons.Rounded.PlayCircle
                            AutoHomeLayout.TILE_LAUNCHER -> Icons.Rounded.GridView
                            AutoHomeLayout.MINIMAL_CLUSTER -> Icons.Rounded.Dashboard
                            AutoHomeLayout.MAP_OVERLAY -> Icons.Rounded.Map
                        }
                        Surface(
                            onClick = { onSelectHomeLayout(layout) },
                            color = if (selected) accents.cyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) accents.cyan else accents.cardBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(196.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) accents.cyan else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = layout.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) accents.cyan else Color.White,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = layout.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                // Accent Theme selector with color swatches
                Text("Renk Teması", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accents.cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CockpitThemePreset.entries, key = { it.name }) { preset ->
                        val swatch = preset.swatchColor()
                        FilterChip(
                            selected = activeTheme == preset,
                            onClick = { onSelectTheme(preset) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            },
                            label = { Text(preset.label, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                // Right panel mode selector (Harita / YouTube / YT Music)
                Text("Sağ Panel (Harita / Medya)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accents.cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutoRightPanelMode.entries, key = { it.name }) { mode ->
                        FilterChip(
                            selected = activeRightPanelMode == mode,
                            onClick = { onSelectRightPanelMode(mode) },
                            label = { Text(mode.label, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                // Wallpaper selector
                Text("Duvar Kağıdı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accents.cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutoWallpaperStyle.entries, key = { it.name }) { style ->
                        FilterChip(
                            selected = activeWallpaper == style,
                            onClick = { onSelectWallpaper(style) },
                            label = { Text(style.label, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                // Car Brand Badge selector
                Text("Araç Markası Logosu", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accents.cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CarBrandBadge.entries, key = { it.name }) { badge ->
                        FilterChip(
                            selected = activeBrand == badge,
                            onClick = { onSelectBrand(badge) },
                            leadingIcon = {
                                AutoBrandBadgeEmblem(
                                    badge = badge,
                                    accent = if (activeBrand == badge) accents.cyan else Color.Gray,
                                    size = 24.dp
                                )
                            },
                            label = { Text(badge.label, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AutoSplitPipOverlay(
    pipMode: AutoPipMode,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    isRadioBuffering: Boolean,
    eqPreset: EqualizerPreset,
    activeChannel: TvChannel?,
    onToggleRadioPlayPause: () -> Unit,
    onStepRadio: (Int) -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (pipMode == AutoPipMode.NONE) return
    val accents = LocalCockpitAccents.current

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF060A12).copy(alpha = 0.94f)),
        border = BorderStroke(1.5.dp, if (pipMode == AutoPipMode.TV) accents.coral else accents.emerald),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .width(268.dp)
    ) {
        when (pipMode) {
            AutoPipMode.RADIO -> {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isRadioPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                                contentDescription = null,
                                tint = accents.emerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = activeStation?.name ?: "Canlı Radyo",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            IconButton(onClick = onExpand) {
                                Icon(Icons.Rounded.OpenInFull, contentDescription = "Büyüt", tint = accents.cyan, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onClose) {
                                Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    AutoAudioSpectrumVisualizer(
                        isPlaying = isRadioPlaying,
                        isBuffering = isRadioBuffering,
                        eqPreset = eqPreset,
                        accentColor = if (isRadioPlaying) accents.emerald else accents.cyan,
                        barCount = 16,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onToggleRadioPlayPause,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.emerald,
                                contentColor = Color(0xFF042218)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isRadioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isRadioPlaying) "Duraklat" else "Oynat", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onStepRadio(1) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            AutoPipMode.TV -> {
                val context = LocalContext.current
                val streamUrl = activeChannel?.streamUrl
                var pipBuffering by remember(streamUrl) { mutableStateOf(true) }
                var pipError by remember(streamUrl) { mutableStateOf<String?>(null) }
                var pipRetryTick by remember(streamUrl) { mutableIntStateOf(0) }
                val app = remember(context) { context.applicationContext as? YolDostuApplication }
                val isAssistantDucked by (app?.voiceAlertManager?.duckingActive?.collectAsStateWithLifecycle()
                    ?: remember { mutableStateOf(false) })

                val miniPlayer = remember(context) {
                    runCatching {
                        ExoPlayer.Builder(context)
                            .setMediaSourceFactory(
                                DefaultMediaSourceFactory(
                                    DefaultHttpDataSource.Factory()
                                        .setUserAgent("YolDostu/1.0")
                                        .setConnectTimeoutMs(12_000)
                                        .setReadTimeoutMs(15_000)
                                        .setAllowCrossProtocolRedirects(true)
                                )
                            )
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(C.USAGE_MEDIA)
                                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                                    .build(),
                                true
                            )
                            .build()
                    }.getOrNull()
                }
                LaunchedEffect(isAssistantDucked, miniPlayer) {
                    miniPlayer?.volume = if (isAssistantDucked) 0.22f else 1f
                }
                LaunchedEffect(streamUrl, miniPlayer, pipRetryTick) {
                    val player = miniPlayer ?: return@LaunchedEffect
                    if (!streamUrl.isNullOrBlank()) {
                        pipError = null
                        pipBuffering = true
                        runCatching {
                            val item = MediaItem.Builder()
                                .setUri(streamUrl)
                                .setMimeType(if (streamUrl.contains(".m3u8", true)) MimeTypes.APPLICATION_M3U8 else null)
                                .build()
                            player.setMediaItem(item)
                            player.prepare()
                            player.playWhenReady = true
                        }.onFailure { err ->
                            pipBuffering = false
                            pipError = "Yayın başlatılamadı (${err.localizedMessage ?: "Hata"})"
                        }
                    } else {
                        pipBuffering = false
                    }
                }
                DisposableEffect(miniPlayer) {
                    val listener = object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            pipBuffering = playbackState == Player.STATE_BUFFERING
                            if (playbackState == Player.STATE_READY) {
                                pipError = null
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            pipBuffering = false
                            pipError = "Yayın kesildi (${error.errorCodeName})"
                        }
                    }
                    miniPlayer?.addListener(listener)
                    onDispose {
                        runCatching {
                            miniPlayer?.removeListener(listener)
                            miniPlayer?.release()
                        }
                    }
                }

                Column(modifier = Modifier.padding(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        if (miniPlayer != null) {
                            AndroidView(
                                factory = { ctx ->
                                    runCatching {
                                        (LayoutInflater.from(ctx).inflate(R.layout.view_auto_player_texture, null, false) as PlayerView).apply {
                                            useController = false
                                            player = miniPlayer
                                        }
                                    }.getOrElse {
                                        android.view.View(ctx)
                                    }
                                },
                                update = { (it as? PlayerView)?.player = miniPlayer },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (pipBuffering && pipError == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = accents.cyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else if (pipError != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.78f))
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = pipError.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            textAlign = TextAlign.Center
                                        )
                                        TextButton(onClick = { pipRetryTick++ }) {
                                            Text("Tekrar Dene", color = accents.cyan)
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Mini oynatıcı başlatılamadı",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = accents.coral, modifier = Modifier.size(14.dp))
                                Text(
                                    text = activeChannel?.name ?: "Canlı TV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(onClick = onExpand) {
                                    Icon(Icons.Rounded.OpenInFull, contentDescription = "Tam Ekran", tint = accents.cyan, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = onClose) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
            AutoPipMode.NONE -> Unit
        }
    }
}
