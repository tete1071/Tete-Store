package com.example.auto

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auto.voice.AutoVoiceStatus
import com.example.auto.voice.AutoVoiceUiState
import com.example.data.poi.PoiCategory
import com.example.data.poi.PoiUiState
import com.example.location.GeocoderHelper
import com.example.location.TelemetryState
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

@Composable
fun AutoVoiceAssistantOverlay(
    voiceState: AutoVoiceUiState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    AnimatedVisibility(
        visible = voiceState.isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            val statusColor = when (voiceState.status) {
                AutoVoiceStatus.LISTENING -> accents.cyan
                AutoVoiceStatus.PROCESSING -> accents.amber
                AutoVoiceStatus.SUCCESS -> accents.emerald
                AutoVoiceStatus.ERROR, AutoVoiceStatus.PERMISSION_REQUIRED -> accents.coral
                AutoVoiceStatus.IDLE -> accents.cyan
            }

            val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
            val pulse by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = if (voiceState.status == AutoVoiceStatus.LISTENING) 1.24f else 1.02f,
                animationSpec = infiniteRepeatable(
                    animation = tween(680, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "voice_scale"
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14100D).copy(alpha = 0.97f)),
                border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.72f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(0.76f)
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sesli Asistan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = Color.White)
                        }
                    }

                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .scale(pulse)
                                .background(statusColor.copy(alpha = 0.22f), CircleShape)
                        )
                        Surface(
                            color = statusColor,
                            shape = CircleShape,
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (voiceState.status) {
                                        AutoVoiceStatus.SUCCESS -> Icons.Rounded.CheckCircle
                                        AutoVoiceStatus.PERMISSION_REQUIRED, AutoVoiceStatus.ERROR -> Icons.Rounded.MicOff
                                        else -> Icons.Rounded.Mic
                                    },
                                    contentDescription = null,
                                    tint = if (statusColor == accents.amber || statusColor == accents.cyan) Color(0xFF16110D) else Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    if (voiceState.transcript.isNotBlank()) {
                        Text(
                            text = "\"${voiceState.transcript}\"",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = voiceState.feedbackText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (voiceState.status == AutoVoiceStatus.ERROR ||
                            voiceState.status == AutoVoiceStatus.PERMISSION_REQUIRED
                        ) {
                            accents.coral
                        } else {
                            Color.White.copy(alpha = 0.90f)
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (voiceState.status == AutoVoiceStatus.LISTENING) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("Kral FM aç", "Hava nasıl?", "YT Müzik Tarkan").forEach { hint ->
                                Surface(
                                    color = Color.White.copy(alpha = 0.08f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = hint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accents.cyan,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (voiceState.status == AutoVoiceStatus.ERROR || voiceState.status == AutoVoiceStatus.PERMISSION_REQUIRED) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = accents.cyan, contentColor = Color(0xFF16110D)),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tekrar Dene", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Kapat", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AutoEmergencyOverlay(
    visible: Boolean,
    telemetry: TelemetryState,
    poiState: PoiUiState,
    carModelLabel: String,
    licensePlate: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val context = LocalContext.current
    var address by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, telemetry.lastLatitude, telemetry.lastLongitude) {
        if (!visible) return@LaunchedEffect
        val lat = telemetry.lastLatitude
        val lon = telemetry.lastLongitude
        if (lat != null && lon != null) {
            address = GeocoderHelper.reverseGeocodeLabel(context, lat, lon)
        }
    }

    val nearestHospital = remember(poiState) {
        (poiState as? PoiUiState.Success)?.items?.firstOrNull { it.category == PoiCategory.HOSPITAL }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF28060A).copy(alpha = 0.94f),
                            Color(0xFF090508).copy(alpha = 0.96f)
                        )
                    )
                )
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14090B).copy(alpha = 0.97f)),
                border = BorderStroke(2.dp, accents.coral),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = accents.coral,
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Emergency,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "ACİL DURUM & KONUM",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Text(
                                    text = listOfNotNull(
                                        carModelLabel.takeIf { it.isNotBlank() },
                                        licensePlate.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "Yol Dostu Acil Panel" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accents.coral
                                )
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kokpite Dön", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Live location card
                    Surface(
                        color = Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = accents.coral,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = address ?: if (telemetry.lastLatitude != null) "Adres çözümleniyor..." else "GPS konumu bekleniyor",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (telemetry.lastLatitude != null && telemetry.lastLongitude != null) {
                                        String.format(Locale.US, "GPS: %.5f, %.5f", telemetry.lastLatitude, telemetry.lastLongitude)
                                    } else {
                                        "Açık alanda GPS sinyali alınır."
                                    },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                            nearestHospital?.let { hosp ->
                                Surface(
                                    color = accents.emerald.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalHospital,
                                            contentDescription = null,
                                            tint = accents.emerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = hosp.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 180.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Primary emergency dial actions (safe ACTION_DIAL — no restricted CALL_PHONE permission)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.coral,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(62.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "112 Acil Yardım",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:155")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp)
                        ) {
                            Text("155 Polis", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:156")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp)
                        ) {
                            Text("156 Jandarma", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val lat = telemetry.lastLatitude
                                val lon = telemetry.lastLongitude
                                val plateInfo = if (licensePlate.isNotBlank()) " Araç: $licensePlate." else ""
                                val shareText = if (lat != null && lon != null) {
                                    "Acil konumum (${address ?: "Bilinmeyen adres"}): https://maps.google.com/?q=$lat,$lon.$plateInfo"
                                } else {
                                    "Acil yardıma ihtiyacım var.$plateInfo"
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Konumu Paylaş").apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.amber,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Konumu Paylaş (SMS / Mesaj)", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = accents.amber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Arama ekranı telefonda açılır.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
