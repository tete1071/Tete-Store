package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiAssistantUiState
import com.example.location.VoiceTtsStatus
import com.example.ui.theme.LocalCockpitAccents

@Composable
fun GeminiAssistantCard(
    geminiState: GeminiAssistantUiState,
    ttsStatus: VoiceTtsStatus,
    onRequestRemark: () -> Unit,
    onRequestBriefing: () -> Unit,
    onAskQuestion: (String) -> Unit,
    onStopOrClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var promptDraft by rememberSaveable { mutableStateOf("") }
    val isBusy = geminiState is GeminiAssistantUiState.Loading ||
        geminiState is GeminiAssistantUiState.Streaming

    val (statusLabel, statusColor) = when (ttsStatus) {
        VoiceTtsStatus.READY_TR -> "Ses Hazır (TR)" to accents.emerald
        VoiceTtsStatus.READY_FALLBACK -> "Yedek Dil" to accents.amber
        VoiceTtsStatus.INITIALIZING -> "Hazırlanıyor" to accents.cyan
        VoiceTtsStatus.UNAVAILABLE -> "Ses Kapalı" to accents.coral
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("gemini_assistant_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accents.cyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "Gemini Yol Asistanı",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Canlı hız, eğim ve havaya göre yanıt verir; internet yoksa klasik asistan devam eder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRequestRemark,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_remark_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yorum Al", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onRequestBriefing,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_briefing_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Brifing", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it.take(240) },
                    label = { Text("Yolla ilgili bir şey sor...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_prompt_input")
                )
                Button(
                    onClick = {
                        if (isBusy) {
                            onStopOrClear()
                        } else if (promptDraft.isNotBlank()) {
                            onAskQuestion(promptDraft)
                            promptDraft = ""
                        }
                    },
                    enabled = isBusy || promptDraft.isNotBlank(),
                    modifier = Modifier.testTag("gemini_ask_button")
                ) {
                    Icon(
                        imageVector = if (isBusy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = if (isBusy) "Durdur" else "Sor",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when (geminiState) {
                GeminiAssistantUiState.Idle -> Unit
                GeminiAssistantUiState.Loading -> {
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
                            text = "Gemini düşünüyor...",
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.cyan
                        )
                    }
                }
                is GeminiAssistantUiState.Streaming -> {
                    Surface(
                        color = accents.cyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = geminiState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is GeminiAssistantUiState.Success -> {
                    Surface(
                        color = accents.emerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_response_text")
                    ) {
                        Text(
                            text = "“${geminiState.text}”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is GeminiAssistantUiState.Error -> {
                    val clipboardManager = LocalClipboardManager.current
                    var copied by rememberSaveable(geminiState.debugToken) { mutableStateOf(false) }
                    Surface(
                        color = accents.coral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = geminiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.coral
                            )
                            if (!geminiState.debugToken.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (copied) "Debug Token kopyalandı" else "Cihaz Debug Token:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (copied) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = geminiState.debugToken,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(geminiState.debugToken))
                                                copied = true
                                            },
                                            modifier = Modifier.testTag("gemini_copy_debug_token_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Debug Token Kopyala",
                                                tint = accents.cyan,
                                                modifier = Modifier.size(18.dp)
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
    }
}
