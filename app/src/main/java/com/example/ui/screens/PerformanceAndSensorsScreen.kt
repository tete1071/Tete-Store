package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.location.MotionTelemetry
import com.example.location.TelemetryState
import com.example.ui.theme.LocalCockpitAccents
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private enum class DragStage(val label: String) {
    IDLE("Beklemede"),
    ARMED("Hazır — Hareket bekleniyor"),
    RUNNING("Ölçülüyor..."),
    DONE("Tamamlandı")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceAndSensorsScreen(
    telemetry: TelemetryState,
    motion: MotionTelemetry,
    onStartSensors: () -> Unit,
    onStopSensors: () -> Unit,
    onResetPeakG: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    DisposableEffect(Unit) {
        onStartSensors()
        onDispose { onStopSensors() }
    }

    val accents = LocalCockpitAccents.current
    var dragStage by remember { mutableStateOf(DragStage.IDLE) }
    var runStartMs by remember { mutableLongStateOf(0L) }
    var split50Sec by remember { mutableStateOf<Float?>(null) }
    var split100Sec by remember { mutableStateOf<Float?>(null) }
    var runMaxKmh by remember { mutableFloatStateOf(0f) }

    var rollingStartMs by remember { mutableLongStateOf(0L) }
    var split80to120Sec by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(telemetry.currentSpeedKmh, dragStage) {
        val v = telemetry.currentSpeedKmh
        val now = SystemClock.elapsedRealtime()
        when (dragStage) {
            DragStage.ARMED -> {
                if (v >= 2.5f) {
                    runStartMs = now
                    runMaxKmh = v
                    split50Sec = null
                    split100Sec = null
                    dragStage = DragStage.RUNNING
                }
            }
            DragStage.RUNNING -> {
                runMaxKmh = max(runMaxKmh, v)
                val sec = (now - runStartMs) / 1000f
                if (split50Sec == null && v >= 50f) {
                    split50Sec = sec
                }
                if (split100Sec == null && v >= 100f) {
                    split100Sec = sec
                    dragStage = DragStage.DONE
                }
                if (v < 1f && sec > 3f) {
                    dragStage = DragStage.DONE
                }
            }
            else -> Unit
        }

        // 80-120 km/s rolling acceleration tracker
        if (v in 78f..82f && rollingStartMs == 0L) {
            rollingStartMs = now
        } else if (rollingStartMs > 0L) {
            if (v >= 120f) {
                split80to120Sec = (now - rollingStartMs) / 1000f
                rollingStartMs = 0L
            } else if (v < 70f) {
                rollingStartMs = 0L
            }
        }
    }

    val currentG = hypot(motion.lateralG, motion.longitudinalG)
    val slopePct = telemetry.roadSlopePercent

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("0–100 & G-Kuvveti") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("perf_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // G-Force & Slope Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Canlı G-Kuvveti & Yol Eğimi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = onResetPeakG) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Text("Zirve Sıfırla")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Canvas(modifier = Modifier.size(168.dp)) {
                                val r = size.minDimension / 2f - 8.dp.toPx()
                                val c = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(color = accents.cyan.copy(alpha = 0.2f), radius = r, center = c, style = Stroke(2f))
                                drawCircle(color = accents.cyan.copy(alpha = 0.2f), radius = r * 0.5f, center = c, style = Stroke(1.5f))
                                drawLine(color = Color.White.copy(alpha = 0.16f), start = Offset(c.x - r, c.y), end = Offset(c.x + r, c.y), strokeWidth = 1f)
                                drawLine(color = Color.White.copy(alpha = 0.16f), start = Offset(c.x, c.y - r), end = Offset(c.x, c.y + r), strokeWidth = 1f)

                                val scale = r / 1.5f
                                val ballX = (c.x + motion.lateralG * scale).coerceIn(c.x - r, c.x + r)
                                val ballY = (c.y - motion.longitudinalG * scale).coerceIn(c.y - r, c.y + r)
                                drawCircle(color = accents.emerald.copy(alpha = 0.35f), radius = 16.dp.toPx(), center = Offset(ballX, ballY))
                                drawCircle(color = accents.cyan, radius = 8.dp.toPx(), center = Offset(ballX, ballY))
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricSmallTile("Anlık G", String.format(Locale.US, "%.2f G", currentG), accents.cyan)
                                MetricSmallTile("Zirve G", String.format(Locale.US, "%.2f G", motion.peakG), accents.amber)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Terrain, contentDescription = null, tint = accents.emerald)
                                    val slopeText = when {
                                        slopePct == null -> "Düz / Ölçülüyor"
                                        slopePct > 1.5f -> String.format(Locale.US, "Rampa +%.1f%%", slopePct)
                                        slopePct < -1.5f -> String.format(Locale.US, "İniş %.1f%%", slopePct)
                                        else -> String.format(Locale.US, "Düz (%.1f%%)", slopePct)
                                    }
                                    MetricSmallTile("Yol Eğimi", slopeText, accents.emerald)
                                }
                            }
                        }
                        if (!motion.hasSensor) {
                            Text(
                                text = "Bu cihazda ivmeölçer sensörü bulunamadı.",
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.amber
                            )
                        }
                    }
                }

                // 0-100 Stopwatch Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = accents.cyan)
                            Text("0–100 km/s Performans Kronometresi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = "Anlık Hız: ${telemetry.currentSpeedKmh.roundToInt()} km/s • Durum: ${dragStage.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = accents.cyan
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("0–50 km/s", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = split50Sec?.let { String.format(Locale.US, "%.2f sn", it) } ?: "--.-- sn",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accents.emerald
                                    )
                                }
                            }
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("0–100 km/s", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = split100Sec?.let { String.format(Locale.US, "%.2f sn", it) } ?: "--.-- sn",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accents.amber
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("80–120 km/s Ara Hızlanma", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = split80to120Sec?.let { String.format(Locale.US, "%.2f sn", it) } ?: "--.-- sn",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accents.cyan
                                    )
                                }
                            }
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Deneme Maks Hız", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = "${runMaxKmh.roundToInt()} km/s",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accents.coral
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                split50Sec = null
                                split100Sec = null
                                runMaxKmh = 0f
                                dragStage = if (dragStage == DragStage.ARMED) DragStage.IDLE else DragStage.ARMED
                            },
                            modifier = Modifier.fillMaxWidth().testTag("arm_drag_timer_btn")
                        ) {
                            Text(if (dragStage == DragStage.ARMED) "Hazırlığı İptal Et" else "0–100 Ölçümünü Hazırla")
                        }
                        Text(
                            text = "Not: Yalnızca trafiğe kapalı ve güvenli alanlarda ölçüm yapınız.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricSmallTile(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
    }
}
