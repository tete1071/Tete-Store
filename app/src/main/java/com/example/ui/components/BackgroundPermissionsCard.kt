package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.LocalCockpitAccents

@Composable
fun BackgroundPermissionsCard(
    isMirroring: Boolean,
    onRequestRuntimePermissions: () -> Unit,
    onStartMirrorFromPhone: () -> Unit,
    onStopMirrorFromPhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accents = LocalCockpitAccents.current
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val hasLocation = remember(context, refreshTick) {
        hasAnyLocationPermission(context)
    }
    val hasNotifications = remember(context, refreshTick) {
        hasNotificationPermission(context)
    }
    val isBatteryUnrestricted = remember(context, refreshTick) {
        isIgnoringBatteryOptimizations(context)
    }

    val allCoreReady = hasLocation && hasNotifications && isBatteryUnrestricted

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("background_permissions_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (allCoreReady) accents.emerald else accents.amber,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "Arka Plan & İzin Durumu",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ekran kilitliyken Android Auto bağlantısının kesilmemesi için izinleri tek yerden yönetin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = (if (allCoreReady) accents.emerald else accents.amber).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (allCoreReady) "Hazır" else "Kontrol",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allCoreReady) accents.emerald else accents.amber,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            PermissionStatusRow(
                icon = Icons.Rounded.LocationOn,
                title = "Konum İzni",
                subtitle = if (hasLocation) {
                    "Verildi — arka plan için Ayarlar'dan 'Her zaman' seçebilirsiniz"
                } else {
                    "Hız, rota ve araç kamerası konumu için gerekli"
                },
                isGranted = hasLocation,
                accentColor = if (hasLocation) accents.emerald else accents.coral,
                actionLabel = if (hasLocation) null else "İzin Ver",
                actionTestTag = "bg_perm_location_btn",
                onAction = onRequestRuntimePermissions
            )

            PermissionStatusRow(
                icon = Icons.Rounded.Notifications,
                title = "Bildirim İzni",
                subtitle = if (hasNotifications) {
                    "Verildi — sürüş ve yansıtma servisi kesintisiz çalışır"
                } else {
                    "Servisin arka planda canlı kalması için gerekli"
                },
                isGranted = hasNotifications,
                accentColor = if (hasNotifications) accents.emerald else accents.amber,
                actionLabel = if (hasNotifications) null else "İzin Ver",
                actionTestTag = "bg_perm_notif_btn",
                onAction = onRequestRuntimePermissions
            )

            PermissionStatusRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Pil Kısıtlaması",
                subtitle = if (isBatteryUnrestricted) {
                    "Kısıtlama yok — ekran kilitliyken bağlantı korunur"
                } else {
                    "YolDostu için 'Kısıtlama Yok' seçmeniz önerilir"
                },
                isGranted = isBatteryUnrestricted,
                accentColor = if (isBatteryUnrestricted) accents.emerald else accents.amber,
                actionLabel = "Pil Ayarları",
                actionTestTag = "bg_perm_battery_btn",
                onAction = {
                    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    val fallbackIntent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    runCatching { context.startActivity(batteryIntent) }
                        .onFailure { runCatching { context.startActivity(fallbackIntent) } }
                }
            )

            PermissionStatusRow(
                icon = Icons.Rounded.CastConnected,
                title = "Canlı Ekran Yansıtma",
                subtitle = if (isMirroring) {
                    "Aktif — YouTube ve YT Music tekrar onay istemeden yansır"
                } else {
                    "Yola çıkmadan önce 1 kez başlatıp hazır bırakabilirsiniz"
                },
                isGranted = isMirroring,
                accentColor = if (isMirroring) accents.emerald else accents.cyan,
                actionLabel = if (isMirroring) "Durdur" else "Hazırla",
                actionTestTag = "bg_perm_mirror_btn",
                onAction = {
                    if (isMirroring) onStopMirrorFromPhone() else onStartMirrorFromPhone()
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bg_perm_app_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uygulama İzin Ayarları", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!isMirroring) {
                    Button(
                        onClick = onStartMirrorFromPhone,
                        modifier = Modifier.testTag("bg_perm_quick_mirror_btn")
                    ) {
                        Text("Yansıt", maxLines = 1)
                    }
                }
            }

            Surface(
                color = accents.cyan.copy(alpha = 0.10f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Android güvenlik kuralı gereği canlı ekran yansıtma her yeni oturumda 1 kez onay ister; onaylandıktan sonra YouTube, YT Music ve diğer uygulamalar tekrar onay istemeden yansır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    accentColor: Color,
    actionLabel: String?,
    actionTestTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = if (isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = if (isGranted) "Aktif" else "İzin gerekli",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionLabel != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.testTag(actionTestTag)
            ) {
                Text(actionLabel, maxLines = 1)
            }
        }
    }
}

private fun hasAnyLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
}

private fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        ?: return true
    return runCatching {
        powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(false)
}
