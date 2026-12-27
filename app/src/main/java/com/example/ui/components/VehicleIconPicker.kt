package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.VehicleIconStyle
import com.example.ui.theme.NavPrimaryBlue

@DrawableRes
fun VehicleIconStyle.drawableRes(): Int = when (this) {
    VehicleIconStyle.ASURADA -> R.drawable.img_marker_asurada
    VehicleIconStyle.REDBULL_F1 -> R.drawable.img_marker_redbull_f1
    VehicleIconStyle.NIMBUS -> R.drawable.img_marker_nimbus
}

@Composable
fun VehicleSpriteThumbnail(
    style: VehicleIconStyle,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(style.drawableRes())
    } else {
        null
    }
    AsyncImage(
        model = style.drawableRes(),
        contentDescription = style.label,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
    )
}

/**
 * 48.dp circular tactile quick button displaying the currently active vehicle sprite.
 * Tapping opens the 3-ride vehicle icon picker even during active navigation.
 */
@Composable
fun VehicleQuickSwitchButton(
    selectedStyle: VehicleIconStyle,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.5.dp, NavPrimaryBlue.copy(alpha = 0.55f)),
        shadowElevation = 5.dp,
        modifier = modifier
            .size(48.dp)
            .testTag(tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
        ) {
            VehicleSpriteThumbnail(
                style = selectedStyle,
                size = 36.dp,
            )
        }
    }
}

@Composable
fun VehicleStyleSelectorRow(
    selectedStyle: VehicleIconStyle,
    onSelectStyle: (VehicleIconStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        VehicleIconStyle.entries.forEach { style ->
            val selected = style == selectedStyle
            Surface(
                onClick = { onSelectStyle(style) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("vehicle_option_${style.name.lowercase()}"),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "已选中",
                            tint = NavPrimaryBlue,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(16.dp),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            VehicleSpriteThumbnail(
                                style = style,
                                size = 54.dp,
                            )
                        }
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleIconPickerDialog(
    selectedStyle: VehicleIconStyle,
    onSelectStyle: (VehicleIconStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "更换导航车辆图标",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "所有图标均已转为俯视向上前进视角，导航时实时跟随道路方向自动旋转。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VehicleStyleSelectorRow(
                    selectedStyle = selectedStyle,
                    onSelectStyle = { style ->
                        onSelectStyle(style)
                        onDismiss()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        },
    )
}
