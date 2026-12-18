package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.media.M3uParser
import com.example.media.M3uTargetMode
import com.example.ui.M3uImportUiState
import com.example.ui.theme.LocalCockpitAccents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class M3uInputSource(val label: String) {
    URL("URL'den"),
    FILE("Dosya Seç"),
    PASTE("Metin Yapıştır")
}

@Composable
fun M3uImportDialog(
    defaultTargetMode: M3uTargetMode,
    importState: M3uImportUiState,
    customCount: Int,
    customItemsLabel: String,
    onImportUrl: (url: String, mode: M3uTargetMode) -> Unit,
    onImportContent: (rawText: String, mode: M3uTargetMode) -> Unit,
    onClearCustomItems: () -> Unit,
    onClearStatus: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    val scope = rememberCoroutineScope()

    var selectedSource by rememberSaveable { mutableStateOf(M3uInputSource.URL) }
    var selectedTarget by rememberSaveable { mutableStateOf(defaultTargetMode) }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var pastedText by rememberSaveable { mutableStateOf("") }
    var pickedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedFileContent by rememberSaveable { mutableStateOf("") }
    var fileReadError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClearCustom by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onClearStatus()
        fileReadError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    var displayName = "playlist.m3u"
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) {
                                displayName = cursor.getString(idx) ?: displayName
                            }
                        }
                    }
                    val text = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()
                    displayName to text
                }
            }
            result.onSuccess { (name, text) ->
                pickedFileName = name
                pickedFileContent = text
                if (text.isBlank()) {
                    fileReadError = "Seçilen dosya boş görünüyor."
                }
            }.onFailure { err ->
                fileReadError = err.message ?: "Dosya okunamadı."
            }
        }
    }

    val previewEntries = remember(selectedSource, pastedText, pickedFileContent) {
        val raw = when (selectedSource) {
            M3uInputSource.PASTE -> pastedText
            M3uInputSource.FILE -> pickedFileContent
            M3uInputSource.URL -> ""
        }
        if (raw.isBlank()) emptyList() else M3uParser.parseM3uContent(raw)
    }

    val isLoading = importState is M3uImportUiState.Loading

    AlertDialog(
        onDismissRequest = {
            if (!isLoading) {
                onClearStatus()
                onDismiss()
            }
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.PlaylistAdd,
                contentDescription = null,
                tint = accents.cyan
            )
        },
        title = {
            Text(
                text = stringResource(R.string.m3u_import_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.m3u_import_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Source tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    M3uInputSource.entries.forEach { source ->
                        val icon = when (source) {
                            M3uInputSource.URL -> Icons.Rounded.Link
                            M3uInputSource.FILE -> Icons.Rounded.FolderOpen
                            M3uInputSource.PASTE -> Icons.Rounded.ContentPaste
                        }
                        FilterChip(
                            selected = selectedSource == source,
                            onClick = {
                                selectedSource = source
                                onClearStatus()
                                fileReadError = null
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(source.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                                selectedLabelColor = accents.cyan
                            ),
                            modifier = Modifier.testTag("m3u_source_${source.name.lowercase()}")
                        )
                    }
                }

                // Target selector
                Text(
                    text = "Eklenecek Liste",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    M3uTargetMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedTarget == mode,
                            onClick = { selectedTarget = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accents.emerald.copy(alpha = 0.2f),
                                selectedLabelColor = accents.emerald
                            ),
                            modifier = Modifier.testTag("m3u_target_${mode.name.lowercase()}")
                        )
                    }
                }

                // Input body per selected source
                when (selectedSource) {
                    M3uInputSource.URL -> {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
                                onClearStatus()
                            },
                            label = { Text(stringResource(R.string.m3u_url_hint)) },
                            placeholder = { Text("https://ornek.com/liste.m3u") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("m3u_url_input")
                        )
                    }

                    M3uInputSource.FILE -> {
                        OutlinedButton(
                            onClick = {
                                filePickerLauncher.launch(
                                    arrayOf(
                                        "audio/x-mpegurl",
                                        "application/vnd.apple.mpegurl",
                                        "application/x-mpegurl",
                                        "text/plain",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("m3u_pick_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pickedFileName ?: stringResource(R.string.m3u_pick_file)
                            )
                        }
                        fileReadError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.coral
                            )
                        }
                    }

                    M3uInputSource.PASTE -> {
                        OutlinedTextField(
                            value = pastedText,
                            onValueChange = {
                                pastedText = it
                                onClearStatus()
                            },
                            label = { Text(stringResource(R.string.m3u_paste_hint)) },
                            placeholder = {
                                Text("#EXTM3U\n#EXTINF:-1 group-title=\"Haber\",TRT Haber\nhttps://...")
                            },
                            minLines = 4,
                            maxLines = 7,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("m3u_raw_text_input")
                        )
                    }
                }

                // Live parse preview for File / Paste
                if (selectedSource != M3uInputSource.URL && previewEntries.isNotEmpty()) {
                    val radioCount = previewEntries.count { it.isLikelyRadio }
                    val tvCount = previewEntries.size - radioCount
                    Surface(
                        color = accents.cyan.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.35f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when (selectedTarget) {
                                M3uTargetMode.AUTO ->
                                    "${previewEntries.size} yayın algılandı ($tvCount TV, $radioCount FM Radyo)"
                                M3uTargetMode.TV_ONLY ->
                                    "${previewEntries.size} yayın Canlı TV listesine eklenecek"
                                M3uTargetMode.RADIO_ONLY ->
                                    "${previewEntries.size} yayın FM Radyo listesine eklenecek"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = accents.cyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                // Import status feedback
                when (importState) {
                    M3uImportUiState.Idle -> Unit
                    M3uImportUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                color = accents.cyan,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "M3U listesi işleniyor...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    is M3uImportUiState.Success -> {
                        Surface(
                            color = accents.emerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.45f)),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accents.emerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = importState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accents.emerald,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    is M3uImportUiState.Error -> {
                        Surface(
                            color = accents.coral.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accents.coral.copy(alpha = 0.45f)),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = accents.coral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = importState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accents.coral
                                )
                            }
                        }
                    }
                }

                // Clear imported custom items option
                if (customCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    if (!confirmClearCustom) {
                        TextButton(
                            onClick = { confirmClearCustom = true },
                            modifier = Modifier.testTag("m3u_clear_custom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = accents.coral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Özel $customItemsLabel Temizle ($customCount)",
                                color = accents.coral
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$customCount özel öğe silinsin mi?",
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.coral
                            )
                            Row {
                                TextButton(onClick = { confirmClearCustom = false }) {
                                    Text(stringResource(R.string.tv_cancel))
                                }
                                TextButton(
                                    onClick = {
                                        onClearCustomItems()
                                        confirmClearCustom = false
                                    }
                                ) {
                                    Text("Sil", color = accents.coral)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoading && when (selectedSource) {
                    M3uInputSource.URL -> urlInput.isNotBlank()
                    M3uInputSource.FILE -> pickedFileContent.isNotBlank()
                    M3uInputSource.PASTE -> pastedText.isNotBlank()
                },
                onClick = {
                    when (selectedSource) {
                        M3uInputSource.URL -> onImportUrl(urlInput, selectedTarget)
                        M3uInputSource.FILE -> onImportContent(pickedFileContent, selectedTarget)
                        M3uInputSource.PASTE -> onImportContent(pastedText, selectedTarget)
                    }
                },
                modifier = Modifier.testTag("m3u_import_submit_button")
            ) {
                Text(stringResource(R.string.m3u_import_action))
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isLoading,
                onClick = {
                    onClearStatus()
                    onDismiss()
                },
                modifier = Modifier.testTag("m3u_close_button")
            ) {
                Text(if (importState is M3uImportUiState.Success) "Kapat" else stringResource(R.string.tv_cancel))
            }
        }
    )
}
