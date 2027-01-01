package com.example.auto

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ObdShiftMode
import com.example.obd.ObdAlert
import com.example.obd.ObdAlertSeverity
import com.example.obd.ObdConnectionStatus
import com.example.obd.ObdDtcExplanationState
import com.example.obd.ObdShiftAdvice
import com.example.obd.ObdUiState
import com.example.ui.theme.BronzeDarkInk
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.BronzeMutedText
import com.example.ui.theme.BronzeObsidianBg
import com.example.ui.theme.BronzeWarmWhite
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Android Auto live OBD-II cockpit view (Bronze Luxe design system).
 * Displays only genuine telemetry when connected to a real ELM327 adapter.
 */
@Composable
fun AutoObdCockpitView(
    obdState: ObdUiState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReadDtcs: () -> Unit,
    onExplainDtcs: () -> Unit,
    onToggleShiftMode: () -> Unit,
    onNavigateToSuggestedPoi: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val emerald = accents.emerald
    val coral = accents.coral
    val amber = accents.amber

    val statusColor = when (obdState.connectionStatus) {
        ObdConnectionStatus.CONNECTED -> emerald
        ObdConnectionStatus.CONNECTING, ObdConnectionStatus.INITIALIZING -> amber
        ObdConnectionStatus.ERROR -> coral
        ObdConnectionStatus.DISCONNECTED -> BronzeMutedText
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BronzeObsidianBg.copy(alpha = 0.94f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color(0xFF211C17),
                border = BorderStroke(1.dp, gold.copy(alpha = 0.30f)),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("auto_obd_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Geri",
                        tint = BronzeWarmWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OBD-II Canlı Araç Bilgisi",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = BronzeWarmWhite,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = buildString {
                            append(obdState.connectionStatus.label)
                            obdState.connectedDeviceLabel?.let { append(" • ").append(it) }
                        },
                        fontSize = 12.sp,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onToggleShiftMode,
                shape = CircleShape,
                color = if (obdState.shiftMode == ObdShiftMode.SPORT) coral.copy(alpha = 0.22f) else emerald.copy(alpha = 0.20f),
                border = BorderStroke(
                    1.dp,
                    if (obdState.shiftMode == ObdShiftMode.SPORT) coral else emerald
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("auto_obd_shift_mode_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (obdState.shiftMode == ObdShiftMode.SPORT) Icons.Rounded.Speed else Icons.Rounded.Eco,
                        contentDescription = "Vites ışığı modu",
                        tint = if (obdState.shiftMode == ObdShiftMode.SPORT) coral else emerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Vites: ${obdState.shiftMode.label}",
                        color = BronzeWarmWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
            }

            Button(
                onClick = { if (obdState.isConnected || obdState.isBusy) onDisconnect() else onConnect() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (obdState.isConnected) coral else gold,
                    contentColor = if (obdState.isConnected) Color.White else BronzeDarkInk
                ),
                shape = CircleShape,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("auto_obd_connect_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Power,
                    contentDescription = if (obdState.isConnected) "Bağlantıyı kes" else "Bağlan",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        obdState.isConnected -> "Kes"
                        obdState.isBusy -> "Durdur"
                        else -> "Bağlan"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (!obdState.isConnected) {
            // Honest disconnected / setup state (no mock telemetry)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1511),
                border = BorderStroke(1.dp, gold.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (obdState.isBusy) {
                        CircularProgressIndicator(color = gold, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = obdState.connectionStatus.label,
                            color = BronzeWarmWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = "OBD adaptörü bekleniyor",
                            tint = gold,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Gerçek ELM327 OBD-II Adaptörü Bekleniyor",
                            color = BronzeWarmWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = obdState.errorMessage
                                ?: "Telefondaki YolDostu Ayarlar → OBD-II bölümünden Bluetooth veya Wi-Fi adaptörünüzü seçin, kontağı açıp Bağlan'a dokunun.",
                            color = BronzeMutedText,
                            fontSize = 13.sp,
                            maxLines = 3
                        )
                        if (obdState.dueReminders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = amber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, amber.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "Yaklaşan bakım: ${obdState.dueReminders.joinToString { it.title }}",
                                    color = amber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Live Shift Light RPM Bar
            ShiftLightRpmBar(
                rpm = obdState.snapshot.rpm,
                advice = obdState.ecoMetrics.shiftAdvice,
                accent = gold,
                emerald = emerald,
                amber = amber,
                coral = coral
            )

            // Main 2-column content: Left = Live Telemetry & Eco Grid, Right = DTC + AI + Maintenance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ObdMetricTile(
                            title = "Motor Suyu",
                            value = obdState.snapshot.coolantTempC?.let { "$it°C" } ?: "—",
                            icon = Icons.Rounded.Thermostat,
                            tint = if ((obdState.snapshot.coolantTempC ?: 0) >= 100) coral else emerald,
                            modifier = Modifier.weight(1f)
                        )
                        ObdMetricTile(
                            title = "Akü Voltajı",
                            value = obdState.snapshot.batteryVoltage?.let {
                                String.format(Locale.forLanguageTag("tr-TR"), "%.1f V", it)
                            } ?: "—",
                            icon = if ((obdState.snapshot.batteryVoltage ?: 14f) < 12.0f) {
                                Icons.Rounded.BatteryAlert
                            } else {
                                Icons.Rounded.BatteryChargingFull
                            },
                            tint = if ((obdState.snapshot.batteryVoltage ?: 14f) < 12.0f) coral else gold,
                            modifier = Modifier.weight(1f)
                        )
                        ObdMetricTile(
                            title = "Yakıt",
                            value = obdState.snapshot.fuelLevelPct?.let { "%${it.roundToInt()}" } ?: "—",
                            icon = Icons.Rounded.LocalGasStation,
                            tint = if ((obdState.snapshot.fuelLevelPct ?: 100f) <= 15f) amber else emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ObdMetricTile(
                            title = "Anlık Tüketim",
                            value = obdState.ecoMetrics.instantLPer100Km?.let {
                                String.format(Locale.forLanguageTag("tr-TR"), "%.1f L", it)
                            } ?: obdState.ecoMetrics.instantLPerHour?.let {
                                String.format(Locale.forLanguageTag("tr-TR"), "%.1f L/s", it)
                            } ?: "—",
                            subtitle = obdState.ecoMetrics.avgLPer100Km?.let {
                                "Ort ${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", it)}"
                            },
                            icon = Icons.Rounded.LocalGasStation,
                            tint = gold,
                            modifier = Modifier.weight(1f)
                        )
                        ObdMetricTile(
                            title = "Eko Skor",
                            value = "${obdState.ecoMetrics.ecoScore}",
                            subtitle = if (obdState.ecoMetrics.tripFuelCostTl >= 1.0) {
                                "${obdState.ecoMetrics.tripFuelCostTl.roundToInt()} TL"
                            } else {
                                "0-100 puan"
                            },
                            icon = Icons.Rounded.Eco,
                            tint = when {
                                obdState.ecoMetrics.ecoScore >= 80 -> emerald
                                obdState.ecoMetrics.ecoScore >= 60 -> amber
                                else -> coral
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ObdMetricTile(
                            title = "Gaz / Yük",
                            value = obdState.snapshot.throttlePct?.let { "%${it.roundToInt()}" } ?: "—",
                            subtitle = obdState.snapshot.engineLoadPct?.let { "Yük %${it.roundToInt()}" },
                            icon = Icons.Rounded.Speed,
                            tint = gold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Right Panel: Arıza Kodları + Gemini Yorumlayıcı + Bakım / Uzun Yol Önerisi
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1A1511),
                    border = BorderStroke(1.dp, gold.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Arıza kodları",
                                    tint = if (obdState.dtcCodes.isEmpty()) emerald else coral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (obdState.dtcCodes.isEmpty()) "Arıza Kodu Yok" else "${obdState.dtcCodes.size} Arıza Kodu",
                                    color = BronzeWarmWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            if (obdState.isReadingDtcs) {
                                CircularProgressIndicator(color = gold, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            }
                        }

                        if (obdState.dtcCodes.isNotEmpty()) {
                            Text(
                                text = obdState.dtcCodes.joinToString(" • "),
                                fontFamily = MonoFontFamily,
                                color = coral,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onReadDtcs,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("auto_obd_read_dtc_button")
                            ) {
                                Text("Tara", color = BronzeWarmWhite, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            Button(
                                onClick = onExplainDtcs,
                                enabled = obdState.dtcCodes.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = gold,
                                    contentColor = BronzeDarkInk
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("auto_obd_explain_dtc_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sesli Açıkla", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        when (val ai = obdState.dtcExplanationState) {
                            ObdDtcExplanationState.Idle -> Unit
                            ObdDtcExplanationState.Loading -> Text(
                                text = "Arıza kodları yorumlanıyor...",
                                color = amber,
                                fontSize = 12.sp
                            )
                            is ObdDtcExplanationState.Streaming -> Text(
                                text = ai.text,
                                color = BronzeWarmWhite,
                                fontSize = 12.sp
                            )
                            is ObdDtcExplanationState.Success -> Text(
                                text = ai.text,
                                color = BronzeWarmWhite,
                                fontSize = 12.sp
                            )
                            is ObdDtcExplanationState.Error -> Text(
                                text = ai.message,
                                color = coral,
                                fontSize = 12.sp
                            )
                        }

                        if (obdState.dueReminders.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = amber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, amber.copy(alpha = 0.40f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Build, contentDescription = "Bakım", tint = amber, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Bakım: ${obdState.dueReminders.joinToString { it.title }}",
                                        color = amber,
                                        fontSize = 12.sp,
                                        maxLines = 2
                                    )
                                }
                            }
                        }

                        obdState.suggestedPoi?.let { poi ->
                            Surface(
                                onClick = onNavigateToSuggestedPoi,
                                shape = RoundedCornerShape(10.dp),
                                color = emerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, emerald.copy(alpha = 0.50f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auto_obd_suggested_poi_card")
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Akıllı Öneri: ${poi.name}",
                                        color = BronzeWarmWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = obdState.suggestedPoiReason ?: "Rotaya eklemek için dokunun",
                                        color = emerald,
                                        fontSize = 11.sp,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftLightRpmBar(
    rpm: Int?,
    advice: ObdShiftAdvice,
    accent: Color,
    emerald: Color,
    amber: Color,
    coral: Color
) {
    val maxRpm = 7000f
    val targetFrac = ((rpm ?: 0) / maxRpm).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(durationMillis = 160),
        label = "obd_rpm_bar"
    )
    val activeColor by animateColorAsState(
        targetValue = when (advice) {
            ObdShiftAdvice.REDLINE -> coral
            ObdShiftAdvice.SHIFT_UP -> amber
            ObdShiftAdvice.OPTIMAL -> emerald
            ObdShiftAdvice.NONE -> accent
        },
        animationSpec = tween(durationMillis = 180),
        label = "obd_shift_color"
    )
    val adviceText = when (advice) {
        ObdShiftAdvice.REDLINE -> "VİTES YÜKSELT!"
        ObdShiftAdvice.SHIFT_UP -> "Vites ↑"
        ObdShiftAdvice.OPTIMAL -> "İdeal Devir"
        ObdShiftAdvice.NONE -> ""
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1A1511),
        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.40f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = rpm?.let { "$it RPM" } ?: "— RPM",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = BronzeWarmWhite
                )
                if (adviceText.isNotEmpty()) {
                    Text(
                        text = adviceText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = activeColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFrac)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(emerald, accent, activeColor)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun ObdMetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1A1511),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(16.dp))
                Text(
                    text = title,
                    color = BronzeMutedText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                color = BronzeWarmWhite,
                maxLines = 1
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Composable
fun AutoObdAlertBanner(
    alert: ObdAlert,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (alert.severity) {
        ObdAlertSeverity.CRITICAL -> Color(0xFFFF4D4F)
        ObdAlertSeverity.WARNING -> Color(0xFFF59E0B)
        ObdAlertSeverity.INFO -> BronzeGold
    }
    Surface(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1B1210).copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, accent),
        shadowElevation = 10.dp,
        modifier = modifier
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("auto_obd_alert_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = alert.title,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = alert.title,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Text(
                    text = alert.message,
                    color = BronzeWarmWhite,
                    fontSize = 12.sp,
                    maxLines = 2
                )
            }
        }
    }
}
