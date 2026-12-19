package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppConstants
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.WallpaperPreset
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.DuskWallpaperDark
import com.example.ui.theme.DuskWallpaperLight
import com.example.ui.theme.LightChatWallpaper
import com.example.ui.theme.LocalRandoChatColors
import com.example.ui.theme.SageWallpaperDark
import com.example.ui.theme.SageWallpaperLight
import com.example.ui.theme.SunsetWallpaperDark
import com.example.ui.theme.SunsetWallpaperLight

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TalkDetailsDialog(
    chat: ChatThread,
    messages: List<ChatMessage>,
    myInterests: List<String>,
    onDismiss: () -> Unit,
) {
    val audioCount = messages.count { it.messageType == "audio" }
    val photoCount = messages.sumOf { if (it.messageType == "photos") it.photoUrls.size.coerceAtLeast(1) else 0 }
    val shared = chat.peerInterests.intersect(myInterests.toSet()).toList()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Talk Details", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DetailStatRow("Participant", "${chat.peerName}, ${chat.peerAge} (${chat.peerGender})")
                DetailStatRow("Intent", chat.peerIntent.ifBlank { "Make new friends" })
                DetailStatRow("Messages", messages.size.toString())
                DetailStatRow("Voice notes", audioCount.toString())
                DetailStatRow("Shared photos", photoCount.toString())
                if (shared.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Shared interests",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            shared.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = BrandOrange, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun DetailStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun WallpaperPickerDialog(
    currentKey: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val extras = LocalRandoChatColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Wallpaper", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WallpaperPreset.entries.forEach { preset ->
                    val swatch = when (preset) {
                        WallpaperPreset.DOODLE_WARM -> if (extras.isDark) Color(0xFF0F1418) else LightChatWallpaper
                        WallpaperPreset.SAGE -> if (extras.isDark) SageWallpaperDark else SageWallpaperLight
                        WallpaperPreset.DUSK -> if (extras.isDark) DuskWallpaperDark else DuskWallpaperLight
                        WallpaperPreset.SUNSET -> if (extras.isDark) SunsetWallpaperDark else SunsetWallpaperLight
                    }
                    val selected = currentKey == preset.key || (currentKey == "default" && preset == WallpaperPreset.DOODLE_WARM)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(preset.key) }
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = BrandOrange,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = BrandOrange, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
fun PhotosGalleryDialog(
    chat: ChatThread,
    messages: List<ChatMessage>,
    onDismiss: () -> Unit,
) {
    val revealedPhotos = messages
        .filter { it.messageType == "photos" && it.photosConsented }
        .flatMap { it.photoUrls }
    val hiddenCount = messages
        .filter { it.messageType == "photos" && !it.photosConsented && !it.photosDismissed }
        .sumOf { it.photoUrls.size }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Photos", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (revealedPhotos.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (hiddenCount > 0) {
                                "$hiddenCount photo(s) from ${chat.peerName} are waiting for your consent in chat."
                            } else {
                                "No shared photos in this chat yet."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        revealedPhotos.take(3).forEach { url ->
                            PhotoAssetImage(
                                keyOrUrl = url,
                                contentDescription = "Shared photo",
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = BrandOrange, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
fun ReportUserDialog(
    peerName: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit,
) {
    var selectedReason by remember { mutableStateOf(AppConstants.REPORT_REASONS.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Report $peerName", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppConstants.REPORT_REASONS.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedReason = reason },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = BrandOrange),
                        )
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(400) },
                    label = { Text("Additional details (optional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(selectedReason, details) }) {
                Text("Submit Report", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
    )
}
