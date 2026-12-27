package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DemoRoutesCatalog
import com.example.model.GeoPoint
import com.example.model.ParkingSpot
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Compact floating parking status card shown on the Map screen whenever a parking spot is saved.
 * Lets the driver immediately locate their car on the map, start walk/drive guidance back to it,
 * add a garage floor/bay note, or clear the marker once back on the road.
 */
@Composable
fun ParkingSpotCard(
    spot: ParkingSpot,
    userLocation: GeoPoint?,
    careMode: Boolean,
    onFocusParking: () -> Unit,
    onNavigateToParking: () -> Unit,
    onEditNote: (String) -> Unit,
    onClearParking: () -> Unit,
    isRefiningLocation: Boolean = false,
    onRefineParkingLocation: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showNoteDialog by remember { mutableStateOf(false) }

    val timeLabel = remember(spot.timestampEpochMs) {
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(spot.timestampEpochMs))
        val elapsedMin = ((System.currentTimeMillis() - spot.timestampEpochMs).coerceAtLeast(0L) / 60_000L)
        when {
            elapsedMin < 1L -> "$hhmm · 刚刚"
            elapsedMin < 60L -> "$hhmm · ${elapsedMin}分钟前"
            else -> "$hhmm · ${elapsedMin / 60}小时前"
        }
    }

    val distanceLabel = remember(spot.position, userLocation) {
        val loc = userLocation ?: return@remember null
        val meters = DemoRoutesCatalog.haversineMeters(loc, spot.position)
        when {
            meters < 25.0 -> "就在附近"
            meters < 1000.0 -> "距你 ${meters.toInt()} 米"
            else -> String.format(Locale.US, "距你 %.1f 公里", meters / 1000.0)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(1.2.dp, NavPrimaryBlue.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("parking_spot_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (careMode) 44.dp else 38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavPrimaryBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "已标记停车图钉",
                        tint = Color.White,
                        modifier = Modifier.size(if (careMode) 26.dp else 22.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "停车图钉",
                            style = if (careMode) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.titleSmall
                            },
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SignalGreen.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = spot.source.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SignalGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        if (isRefiningLocation) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    strokeWidth = 1.8.dp,
                                    color = NavPrimaryBlue,
                                )
                                Text(
                                    text = "校准中",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NavPrimaryBlue,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else if (spot.accuracyMeters != null) {
                            val accInt = spot.accuracyMeters.toInt().coerceAtLeast(1)
                            val isHighPrecision = spot.accuracyMeters <= 20f
                            val badgeColor = if (isHighPrecision) SignalGreen else SignalAmber
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = badgeColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "±${accInt}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = buildString {
                            append(spot.addressLabel)
                            if (spot.floorOrNote.isNotBlank()) {
                                append(" · ")
                                append(spot.floorOrNote)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("parking_spot_address_text"),
                    )

                    Text(
                        text = buildString {
                            append(timeLabel)
                            if (distanceLabel != null) {
                                append(" · ")
                                append(distanceLabel)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onClearParking,
                    modifier = Modifier.testTag("clear_parking_spot_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除停车标记",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onFocusParking,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("focus_parking_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "看车位",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                val needsPrecisionRefine = !isRefiningLocation &&
                    onRefineParkingLocation != null &&
                    (spot.accuracyMeters == null || spot.accuracyMeters > 20f)
                if (needsPrecisionRefine) {
                    OutlinedButton(
                        onClick = onRefineParkingLocation!!,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refine_parking_accuracy_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = null,
                            tint = SignalAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "校准≤20m",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 3.dp),
                        )
                    }
                } else if (!careMode) {
                    OutlinedButton(
                        onClick = { showNoteDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_parking_note_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = if (spot.floorOrNote.isBlank()) "记车位" else "改备注",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 3.dp),
                        )
                    }
                }

                Button(
                    onClick = onNavigateToParking,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavPrimaryBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("navigate_to_parking_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "去寻车",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }

    if (showNoteDialog) {
        ParkingNoteDialog(
            initialNote = spot.floorOrNote,
            onDismiss = { showNoteDialog = false },
            onConfirm = { note ->
                showNoteDialog = false
                onEditNote(note)
            },
        )
    }
}

@Composable
private fun ParkingNoteDialog(
    initialNote: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var noteInput by remember(initialNote) { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "车位楼层与编号备注",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "地下车库信号弱时，记录楼层和柱号可更快找到爱车。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    singleLine = true,
                    placeholder = { Text("例如：B2层 A区 108号车位") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_note_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(noteInput) },
                modifier = Modifier.testTag("save_parking_note_button"),
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
