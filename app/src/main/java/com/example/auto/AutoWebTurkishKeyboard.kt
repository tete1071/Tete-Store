package com.example.auto

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalCockpitAccents
import java.util.Locale

private val TURKISH_LOCALE = Locale("tr", "TR")

private fun turkishUpper(ch: String): String = when (ch) {
    "i" -> "İ"
    "ı" -> "I"
    else -> ch.uppercase(TURKISH_LOCALE)
}

/**
 * Built-in Turkish Q touch keyboard for YouTube, YouTube Music, and Google Sign-In fields
 * inside Android Auto's Presentation WebView (where Android's system IME does not appear).
 */
@Composable
fun AutoWebTurkishKeyboardOverlay(
    value: String,
    label: String,
    isPassword: Boolean,
    isSearchMode: Boolean,
    isMusic: Boolean,
    quickSuggestions: List<String>,
    onValueChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    onVoiceSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val primaryAccent = if (isMusic) accents.amber else accents.coral
    val primaryContent = if (isMusic) Color.Black else Color.White

    var isUppercase by remember { mutableStateOf(false) }
    var isSymbols by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }

    val letterRow1 = remember { listOf("q", "w", "e", "r", "t", "y", "u", "ı", "o", "p", "ğ", "ü") }
    val letterRow2 = remember { listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ş", "i") }
    val letterRow3 = remember { listOf("z", "x", "c", "v", "b", "n", "m", "ö", "ç") }
    val numberRow = remember { listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0") }

    val symRow1 = remember { listOf("!", "@", "#", "$", "%", "&", "*", "(", ")", "_") }
    val symRow2 = remember { listOf("-", "+", "=", "/", ":", ";", "'", "\"", ",", ".") }
    val symRow3 = remember { listOf("?", "!", "~", "|", "\\", "<", ">") }
    val emailChips = remember { listOf("@gmail.com", ".com", ".tr", "www.") }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.54f))
    ) {
        val compactHeight = maxHeight < 460.dp
        val keyHeight = when {
            maxHeight < 410.dp -> 36.dp
            maxHeight < 470.dp -> 40.dp
            else -> 44.dp
        }
        val rowGap = if (compactHeight) 3.dp else 4.dp

        // Tap dimmed area above the keyboard to dismiss
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Surface(
            color = Color(0xFF0A111A).copy(alpha = 0.98f),
            border = BorderStroke(1.5.dp, primaryAccent.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("auto_web_turkish_keyboard")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = if (compactHeight) 6.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                // Input preview + actions bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color(0xFF132030),
                        border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.48f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            val rawDisplay = when {
                                value.isEmpty() -> label
                                isPassword && !showPassword -> "•".repeat(value.length.coerceAtMost(48))
                                else -> value
                            }
                            val displayText = if (value.isNotEmpty() && rawDisplay.length > 34) {
                                "…" + rawDisplay.takeLast(33)
                            } else {
                                rawDisplay
                            }
                            Text(
                                text = displayText,
                                color = if (value.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (value.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isPassword && value.isNotEmpty()) {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "Şifreyi gizle" else "Şifreyi göster",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (value.isNotEmpty()) {
                                IconButton(onClick = { onValueChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Temizle",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (onVoiceSearch != null && !isPassword) {
                        Surface(
                            onClick = {
                                onDismiss()
                                onVoiceSearch()
                            },
                            color = accents.cyan.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Sesli Ara",
                                    tint = accents.cyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onSubmit(value) },
                        color = primaryAccent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("auto_web_keyboard_submit")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = primaryContent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isSearchMode) "ARA" else "GİT",
                                color = primaryContent,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = onDismiss,
                        color = Color(0xFF1A2838),
                        border = BorderStroke(1.dp, accents.cardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardHide,
                                contentDescription = "Klavyeyi kapat",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Quick suggestion chips (when empty in search mode) or email helper chips (in symbols/login mode)
                if (isSymbols && !isSearchMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        emailChips.forEach { snippet ->
                            WebKeyCap(
                                label = snippet,
                                height = (keyHeight - 6.dp).coerceAtLeast(30.dp),
                                containerColor = Color(0xFF182A3D),
                                onClick = { onValueChange(value + snippet) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else if (isSearchMode && value.isEmpty() && quickSuggestions.isNotEmpty() && !compactHeight) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 1.dp)
                    ) {
                        items(quickSuggestions, key = { it }) { chip ->
                            Surface(
                                onClick = {
                                    onValueChange(chip)
                                    onSubmit(chip)
                                },
                                color = Color(0xFF162536),
                                border = BorderStroke(1.dp, accents.cardBorder),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = chip,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Row 1: Numbers / Symbols
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val row = if (isSymbols) symRow1 else numberRow
                    row.forEach { key ->
                        WebKeyCap(
                            label = key,
                            height = (keyHeight - 4.dp).coerceAtLeast(32.dp),
                            containerColor = Color(0xFF14202E),
                            onClick = { onValueChange(value + key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Row 2: Q..Ü or Symbols
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val row = if (isSymbols) symRow2 else letterRow1
                    row.forEach { key ->
                        val out = if (!isSymbols && isUppercase) turkishUpper(key) else key
                        WebKeyCap(
                            label = out,
                            height = keyHeight,
                            onClick = { onValueChange(value + out) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Row 3: A..İ or Symbols
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isSymbols) {
                        emailChips.forEach { snippet ->
                            WebKeyCap(
                                label = snippet,
                                height = keyHeight,
                                containerColor = Color(0xFF162A3E),
                                onClick = { onValueChange(value + snippet) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        letterRow2.forEach { key ->
                            val out = if (isUppercase) turkishUpper(key) else key
                            WebKeyCap(
                                label = out,
                                height = keyHeight,
                                onClick = { onValueChange(value + out) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Row 4: Shift + Z..Ç + Backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = {
                            if (isSymbols) {
                                isSymbols = false
                            } else {
                                isUppercase = !isUppercase
                            }
                        },
                        color = if (isUppercase && !isSymbols) accents.cyan.copy(alpha = 0.30f) else Color(0xFF192838),
                        border = BorderStroke(1.dp, if (isUppercase && !isSymbols) accents.cyan else accents.cardBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(keyHeight)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Büyük/küçük harf",
                                tint = if (isUppercase && !isSymbols) accents.cyan else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val row = if (isSymbols) symRow3 else letterRow3
                    row.forEach { key ->
                        val out = if (!isSymbols && isUppercase) turkishUpper(key) else key
                        WebKeyCap(
                            label = out,
                            height = keyHeight,
                            onClick = { onValueChange(value + out) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        onClick = {
                            if (value.isNotEmpty()) onValueChange(value.dropLast(1))
                        },
                        color = accents.coral.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, accents.coral.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(keyHeight)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Sil",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Row 5: ?123 / ABC + @ + Space + . + Submit
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    WebKeyCap(
                        label = if (isSymbols) "ABC" else "?123",
                        height = keyHeight,
                        containerColor = Color(0xFF192838),
                        onClick = { isSymbols = !isSymbols },
                        modifier = Modifier.weight(1.2f)
                    )
                    WebKeyCap(
                        label = "@",
                        height = keyHeight,
                        containerColor = Color(0xFF152233),
                        onClick = { onValueChange("$value@") },
                        modifier = Modifier.weight(0.8f)
                    )
                    Surface(
                        onClick = { onValueChange("$value ") },
                        color = Color(0xFF17273A),
                        border = BorderStroke(1.dp, accents.cardBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(3.1f)
                            .height(keyHeight)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SpaceBar,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "BOŞLUK",
                                color = Color.White.copy(alpha = 0.92f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    WebKeyCap(
                        label = ".",
                        height = keyHeight,
                        containerColor = Color(0xFF152233),
                        onClick = { onValueChange("$value.") },
                        modifier = Modifier.weight(0.8f)
                    )
                    Surface(
                        onClick = { onSubmit(value) },
                        color = primaryAccent,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(keyHeight)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isSearchMode) "ARA" else "GİT",
                                color = primaryContent,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebKeyCap(
    label: String,
    height: Dp,
    onClick: () -> Unit,
    containerColor: Color = Color(0xFF1B2B3E),
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Surface(
        onClick = onClick,
        color = containerColor,
        border = BorderStroke(1.dp, accents.cardBorder.copy(alpha = 0.72f)),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.height(height)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = if (label.length > 2) 12.sp else 15.sp,
                maxLines = 1
            )
        }
    }
}
