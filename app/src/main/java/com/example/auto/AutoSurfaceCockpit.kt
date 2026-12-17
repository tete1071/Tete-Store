package com.example.auto

import android.graphics.Rect
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

data class AutoSurfaceState(
    val activeTabId: String = AutoDashboardScreen.TAB_SPEED,
    val visibleArea: Rect? = null,
    val surfaceWidth: Int = 0,
    val surfaceHeight: Int = 0,
    val tvVideoChannel: TvChannel? = null,
    val isTvVideoActive: Boolean = false
)

@Composable
fun AutoSurfaceCockpit(
    app: YolDostuApplication,
    surfaceState: AutoSurfaceState
) {
    val telemetry by app.telemetryHolder.state.collectAsStateWithLifecycle()
    val weatherState by app.weatherRepository.weatherState.collectAsStateWithLifecycle()
    val accents = LocalCockpitAccents.current
    val density = LocalDensity.current

    val rect = surfaceState.visibleArea
    val hasValidRect = rect != null &&
        rect.width() > 40 &&
        rect.height() > 40 &&
        surfaceState.surfaceWidth > 0 &&
        surfaceState.surfaceHeight > 0

    val padStart = if (hasValidRect) with(density) { rect!!.left.coerceAtLeast(0).toDp() } else 16.dp
    val padTop = if (hasValidRect) with(density) { rect!!.top.coerceAtLeast(0).toDp() } else 16.dp
    val padEnd = if (hasValidRect) {
        with(density) { (surfaceState.surfaceWidth - rect!!.right).coerceAtLeast(0).toDp() }
    } else 16.dp
    val padBottom = if (hasValidRect) {
        with(density) { (surfaceState.surfaceHeight - rect!!.bottom).coerceAtLeast(0).toDp() }
    } else 16.dp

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
            .padding(start = padStart, top = padTop, end = padEnd, bottom = padBottom)
            .padding(10.dp)
    ) {
        val activeChannel = surfaceState.tvVideoChannel
        if (surfaceState.isTvVideoActive && activeChannel != null) {
            AutoSurfaceTvPlayer(
                channel = activeChannel,
                speedKmh = telemetry.currentSpeedKmh,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val isOverLimit = telemetry.speedLimitKmh > 0 &&
                telemetry.currentSpeedKmh > telemetry.speedLimitKmh

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideArea = maxWidth >= 420.dp
                if (isWideArea) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Speedometer Gauge + Limit Warning
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.5.dp,
                                if (isOverLimit) accents.coral else accents.cardBorder
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                SpeedometerGauge(
                                    speedKmh = telemetry.currentSpeedKmh,
                                    isTracking = telemetry.isTracking,
                                    isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                                    speedLimitKmh = telemetry.speedLimitKmh,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Right: Telemetry Grid + Weather + Live Route
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutoMiniMetricCard(
                                    label = "Ort / Maks",
                                    value = "${telemetry.avgSpeedKmh.roundToInt()} / ${telemetry.maxSpeedKmh.roundToInt()} km/s",
                                    accent = accents.cyan,
                                    modifier = Modifier.weight(1f)
                                )
                                AutoMiniMetricCard(
                                    label = "Mesafe • Süre",
                                    value = "${AutoDashboardScreen.formatDistance(telemetry.distanceMeters)} • ${AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds)}",
                                    accent = accents.emerald,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val headingText = formatCompass(telemetry.bearingDegrees)
                                AutoMiniMetricCard(
                                    label = "Yön • Rakım",
                                    value = "$headingText • ${telemetry.lastAltitudeMeters?.roundToInt()?.let { "$it m" } ?: "--"}",
                                    accent = accents.amber,
                                    modifier = Modifier.weight(1f)
                                )
                                val weatherLabel = when (val w = weatherState) {
                                    is WeatherUiState.Success -> "${w.info.temperatureC}°C • ${w.info.conditionText}"
                                    WeatherUiState.Loading -> "Yükleniyor..."
                                    is WeatherUiState.Error -> w.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
                                }
                                AutoMiniMetricCard(
                                    label = "Hava Durumu",
                                    value = weatherLabel,
                                    accent = accents.cyan,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, accents.cardBorder),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                ) {
                                    RoutePathCanvas(
                                        points = telemetry.livePoints,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Text(
                                        text = if (telemetry.isTracking) {
                                            "Canlı Rota (${telemetry.pointCount} nokta)"
                                        } else {
                                            "Canlı Rota İzi"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accents.cyan,
                                        modifier = Modifier.align(Alignment.TopStart)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Compact visible area fallback
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SpeedometerGauge(
                            speedKmh = telemetry.currentSpeedKmh,
                            isTracking = telemetry.isTracking,
                            isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                            speedLimitKmh = telemetry.speedLimitKmh,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoMiniMetricCard(
                                label = "Ort / Maks",
                                value = "${telemetry.avgSpeedKmh.roundToInt()} / ${telemetry.maxSpeedKmh.roundToInt()}",
                                accent = accents.cyan,
                                modifier = Modifier.weight(1f)
                            )
                            AutoMiniMetricCard(
                                label = "Mesafe",
                                value = AutoDashboardScreen.formatDistance(telemetry.distanceMeters),
                                accent = accents.emerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoMiniMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.small
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun AutoSurfaceTvPlayer(
    channel: TvChannel,
    speedKmh: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) YolDostu/1.0")
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setAudioAttributes(audioAttributes, true)
            .build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = "Yayın yüklenemedi (${error.errorCodeName})"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(channel.id, channel.streamUrl) {
        playbackError = null
        isBuffering = true
        val builder = MediaItem.Builder()
            .setMediaId(channel.id)
            .setUri(channel.streamUrl)
        if (channel.streamUrl.contains("m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.Black),
        border = BorderStroke(1.5.dp, accents.cyan),
        shape = MaterialTheme.shapes.medium
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    val view = LayoutInflater.from(ctx)
                        .inflate(R.layout.view_auto_player_texture, null, false) as PlayerView
                    view.player = exoPlayer
                    view
                },
                update = { view -> view.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && playbackError == null) {
                CircularProgressIndicator(
                    color = accents.cyan,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            playbackError?.let { err ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = accents.coral,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = err,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Surface(
                color = accents.coral,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "CANLI • ${channel.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "${speedKmh.roundToInt()} km/s",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = accents.cyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

fun formatCompass(bearingDegrees: Float?): String {
    if (bearingDegrees == null) return "--"
    val dirs = listOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
    val normalized = ((bearingDegrees % 360f) + 360f) % 360f
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return "${dirs[index]} (${normalized.roundToInt()}°)"
}
