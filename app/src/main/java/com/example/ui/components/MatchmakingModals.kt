package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.AppConstants
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.SearchPurple
import com.example.ui.theme.SearchPurpleSoft

/**
 * Exact Matchmaking Gender Dialog:
 * Title: "Searching"
 * Options: "All genders", "Man", "Woman"
 * Buttons: "Cancel", "OK"
 */
@Composable
fun GenderSearchDialog(
    initialGender: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var selected by remember { mutableStateOf(initialGender) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.searching_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppConstants.GENDERS_LOOKING_FOR.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selected = option }
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                            .testTag("gender_option_${option.lowercase().replace(" ", "_")}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == option,
                            onClick = { selected = option },
                            colors = RadioButtonDefaults.colors(selectedColor = BrandOrange),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("gender_dialog_cancel"),
            ) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected) },
                modifier = Modifier.testTag("gender_dialog_ok"),
            ) {
                Text(stringResource(R.string.action_ok), color = BrandOrange, fontWeight = FontWeight.Bold)
            }
        },
    )
}

/**
 * Exact Matchmaking Age Range Dialog:
 * Title: "Age range"
 * Exact "18  -  28" picker layout with hard minimum 18.
 * Buttons: "Cancel", "OK"
 */
@Composable
fun AgeRangeDialog(
    initialMin: Long,
    initialMax: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit,
) {
    var minAge by remember { mutableLongStateOf(initialMin.coerceIn(18L, 80L)) }
    var maxAge by remember { mutableLongStateOf(initialMax.coerceIn(minAge, 99L)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.age_range_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                AgeWheelColumn(
                    value = minAge,
                    canDecrement = minAge > 18L,
                    canIncrement = minAge < maxAge,
                    onDecrement = { if (minAge > 18L) minAge -= 1L },
                    onIncrement = { if (minAge < maxAge) minAge += 1L },
                    testTagPrefix = "min_age",
                )
                Text(
                    text = "-",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                AgeWheelColumn(
                    value = maxAge,
                    canDecrement = maxAge > minAge,
                    canIncrement = maxAge < 99L,
                    onDecrement = { if (maxAge > minAge) maxAge -= 1L },
                    onIncrement = { if (maxAge < 99L) maxAge += 1L },
                    testTagPrefix = "max_age",
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("age_dialog_cancel"),
            ) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(minAge, maxAge) },
                modifier = Modifier.testTag("age_dialog_ok"),
            ) {
                Text(stringResource(R.string.action_ok), color = BrandOrange, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun AgeWheelColumn(
    value: Long,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onIncrement,
            enabled = canIncrement,
            modifier = Modifier.testTag("${testTagPrefix}_up"),
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Increase age",
                tint = if (canIncrement) BrandOrange else MaterialTheme.colorScheme.outline,
            )
        }
        Text(
            text = (value - 1).takeIf { it >= 18 }?.toString() ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.height(20.dp),
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.width(68.dp),
        ) {
            Text(
                text = value.toString(),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        Text(
            text = (value + 1).takeIf { it <= 99 }?.toString() ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.height(20.dp),
        )
        IconButton(
            onClick = onDecrement,
            enabled = canDecrement,
            modifier = Modifier.testTag("${testTagPrefix}_down"),
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Decrease age",
                tint = if (canDecrement) BrandOrange else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/**
 * Exact Active Queue Dialog:
 * Title: "Searching"
 * Purple circular magnifying-glass badge
 * Subtitle: "Finding someone new to chat with..."
 * Action: "Cancel"
 */
@Composable
fun SearchingQueueDialog(
    onCancel: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "queuePulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.searching_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(22.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(pulse)
                            .clip(CircleShape)
                            .background(SearchPurpleSoft),
                    )
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(SearchPurple),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Searching for a match",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.searching_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("queue_dialog_cancel"),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = BrandOrange,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
