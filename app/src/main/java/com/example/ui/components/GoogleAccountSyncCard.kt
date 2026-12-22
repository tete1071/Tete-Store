package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudSyncUiState
import com.example.data.cloud.GoogleAuthManager
import com.example.data.cloud.GoogleUserProfile
import com.example.ui.theme.LocalCockpitAccents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleAccountSyncCard(
    googleUser: GoogleUserProfile?,
    cloudSyncState: CloudSyncUiState,
    authError: String?,
    onAuthError: (String) -> Unit,
    onClearAuthError: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accents = LocalCockpitAccents.current
    var isSigningIn by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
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
                        imageVector = if (googleUser != null) Icons.Rounded.CloudDone else Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = if (googleUser != null) accents.emerald else accents.cyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = if (googleUser != null) googleUser.displayName else "Google Hesabı & Bulut Yedek",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (googleUser != null) {
                                googleUser.email.ifBlank { "Bulut senkronizasyonu aktif" }
                            } else {
                                "Ayarlar, araç bilgisi, favoriler, yakıt kayıtları ve özel kanallar Google hesabında güvenle saklansın."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (googleUser != null) {
                    Surface(
                        color = accents.emerald.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.emerald,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (googleUser == null) {
                Button(
                    onClick = {
                        onClearAuthError()
                        isSigningIn = true
                        GoogleAuthManager.onGoogleSignInClicked(
                            context = context,
                            scope = scope,
                            onAuthSuccess = { isSigningIn = false },
                            onAuthError = { msg ->
                                isSigningIn = false
                                onAuthError(msg)
                            },
                            onAuthCancelled = { isSigningIn = false }
                        )
                    },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSigningIn) "Giriş yapılıyor..." else "Google ile Giriş Yap")
                }
            } else {
                val isSyncing = cloudSyncState is CloudSyncUiState.Syncing
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cloud_sync_upload_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yedekle", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRestoreNow,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cloud_sync_restore_button")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Geri Yükle", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("google_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Çıkış Yap")
                    }
                }
            }

            if (!authError.isNullOrBlank()) {
                Surface(
                    color = accents.coral.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.bodySmall,
                        color = accents.coral,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            when (cloudSyncState) {
                CloudSyncUiState.Idle -> Unit
                is CloudSyncUiState.Syncing -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accents.cyan
                        )
                        Text(
                            text = cloudSyncState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.cyan
                        )
                    }
                }
                is CloudSyncUiState.Success -> {
                    val timeLabel = remember(cloudSyncState.syncedAtMillis) {
                        SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR"))
                            .format(Date(cloudSyncState.syncedAtMillis))
                    }
                    Surface(
                        color = accents.emerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${cloudSyncState.message} ($timeLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.emerald,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is CloudSyncUiState.Error -> {
                    Surface(
                        color = accents.coral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = cloudSyncState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.coral,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactGoogleSignInBanner(
    googleUser: GoogleUserProfile?,
    onOpenAccountSettings: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accents = LocalCockpitAccents.current
    var isSigningIn by remember { mutableStateOf(false) }

    if (googleUser != null) {
        Surface(
            onClick = onOpenAccountSettings,
            shape = RoundedCornerShape(14.dp),
            color = accents.emerald.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.35f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("dashboard_google_signed_in_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = "Google ile eşitleniyor",
                    tint = accents.emerald,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${googleUser.displayName} • Ayarlar bulutta korunuyor",
                    style = MaterialTheme.typography.bodySmall,
                    color = accents.emerald,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, accents.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                tint = accents.cyan,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ayarlarını bulutta koru",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = "Google ile giriş yap, hiçbir ayar kaybolmasın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = {
                    isSigningIn = true
                    GoogleAuthManager.onGoogleSignInClicked(
                        context = context,
                        scope = scope,
                        onAuthSuccess = { isSigningIn = false },
                        onAuthError = { msg ->
                            isSigningIn = false
                            onAuthError(msg)
                        },
                        onAuthCancelled = { isSigningIn = false }
                    )
                },
                enabled = !isSigningIn,
                modifier = Modifier.testTag("dashboard_google_sign_in_button")
            ) {
                Text(if (isSigningIn) "..." else "Giriş")
            }
        }
    }
}
