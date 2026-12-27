package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlaceSuggestion
import com.example.model.SavedPlace
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalRed
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dropdown / popup recommendation card attached to the destination input bar.
 * Combines Google Maps-style live POI & address autocomplete with saved frequent destinations and history.
 */
@Composable
fun DestinationSuggestionsPanel(
    searchQuery: String,
    places: List<SavedPlace>,
    onSelectPlace: (SavedPlace) -> Unit,
    onSearchRawQuery: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onRemovePlace: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
    remoteSuggestions: List<PlaceSuggestion> = emptyList(),
    isSearchingSuggestions: Boolean = false,
    onSelectRemoteSuggestion: (PlaceSuggestion) -> Unit = {},
    onPickFromMap: (() -> Unit)? = null,
    careMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val trimmed = searchQuery.trim()
    val hasRemovableHistory = places.any { !it.isPinned }
    val totalMatches = remoteSuggestions.size + places.size

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shadowElevation = 9.dp,
        tonalElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("destination_suggestions_panel"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isSearchingSuggestions && trimmed.isNotBlank()) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = NavPrimaryBlue,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (trimmed.isBlank()) Icons.Rounded.History else Icons.Rounded.Search,
                            contentDescription = null,
                            tint = NavPrimaryBlue,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = when {
                            trimmed.isBlank() -> "常去位置与历史记录"
                            isSearchingSuggestions && totalMatches == 0 -> "正在联想附近地点..."
                            remoteSuggestions.isNotEmpty() -> "地点联想（$totalMatches）"
                            else -> "匹配推荐（${places.size}）"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (trimmed.isBlank() && hasRemovableHistory) {
                        TextButton(
                            onClick = onClearHistory,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("clear_saved_history_button"),
                        ) {
                            Text(
                                text = "清空历史",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_suggestions_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "收起推荐列表",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )

            if (onPickFromMap != null && trimmed.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(NavPrimaryBlue.copy(alpha = 0.07f))
                        .clickable { onPickFromMap() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("pick_dest_from_map_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = SignalRed,
                        modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "点击地图任意位置自动填入目的地",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = NavPrimaryBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "点此收起列表与键盘，查看全图选点",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )
            }

            if (remoteSuggestions.isEmpty() && places.isEmpty()) {
                if (trimmed.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { onSearchRawQuery(trimmed) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("search_raw_query_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NavPrimaryBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = NavPrimaryBlue,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSearchingSuggestions) "正在联想「$trimmed」附近地点..." else "搜索并规划「$trimmed」",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "也可直接点此按输入关键词规划路线",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "暂无历史地址，搜索并规划目的地后会自动保存常去位置",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 264.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    if (trimmed.isNotBlank() && remoteSuggestions.isNotEmpty()) {
                        itemsIndexed(
                            items = remoteSuggestions,
                            key = { idx, item -> "${item.id}_$idx" },
                        ) { index, suggestion ->
                            RemotePlaceSuggestionRow(
                                suggestion = suggestion,
                                index = index,
                                careMode = careMode,
                                onSelect = { onSelectRemoteSuggestion(suggestion) },
                            )
                            if (index < remoteSuggestions.lastIndex || places.isNotEmpty()) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                )
                            }
                        }
                    }

                    itemsIndexed(places, key = { _, item -> "saved_${item.name.lowercase()}" }) { index, place ->
                        SavedPlaceSuggestionRow(
                            place = place,
                            index = index,
                            careMode = careMode,
                            onSelect = { onSelectPlace(place) },
                            onTogglePin = { onTogglePin(place.name) },
                            onRemove = { onRemovePlace(place.name) },
                        )
                        if (index < places.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemotePlaceSuggestionRow(
    suggestion: PlaceSuggestion,
    index: Int,
    careMode: Boolean,
    onSelect: () -> Unit,
) {
    val distanceLabel = suggestion.distanceMeters?.let { meters ->
        when {
            meters < 1000 -> "${meters}m"
            meters < 100_000 -> String.format(java.util.Locale.US, "%.1fkm", meters / 1000.0)
            else -> "${meters / 1000}km"
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (careMode) 64.dp else 56.dp)
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = if (careMode) 8.dp else 6.dp)
            .testTag("remote_place_suggestion_$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (careMode) 40.dp else 34.dp)
                .clip(CircleShape)
                .background(NavPrimaryBlue.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = NavPrimaryBlue,
                modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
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
                    text = suggestion.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                suggestion.categoryLabel?.let { cat ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = NavPrimaryBlue.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = NavPrimaryBlue,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            if (suggestion.address.isNotBlank()) {
                Text(
                    text = suggestion.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (distanceLabel != null) {
            Text(
                text = distanceLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SavedPlaceSuggestionRow(
    place: SavedPlace,
    index: Int,
    careMode: Boolean,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onRemove: () -> Unit,
) {
    val isFrequent = place.isFrequent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (careMode) 64.dp else 52.dp)
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 2.dp, top = if (careMode) 8.dp else 4.dp, bottom = if (careMode) 8.dp else 4.dp)
            .testTag("saved_place_item_$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (careMode) 40.dp else 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isFrequent) SignalAmber.copy(alpha = 0.18f)
                    else NavPrimaryBlue.copy(alpha = 0.12f)
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isFrequent) Icons.Rounded.Star else Icons.Rounded.History,
                contentDescription = null,
                tint = if (isFrequent) SignalAmber else NavPrimaryBlue,
                modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = place.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isFrequent) {
                        SignalAmber.copy(alpha = 0.18f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ) {
                    Text(
                        text = when {
                            place.isPinned -> "常去"
                            place.visitCount >= 2 -> "常去 · ${place.visitCount}次"
                            else -> "历史"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isFrequent) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (place.subtitle.isNotBlank()) {
                    Text(
                        text = place.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        IconButton(
            onClick = onTogglePin,
            modifier = Modifier.testTag("pin_saved_place_$index"),
        ) {
            Icon(
                imageVector = if (place.isPinned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (place.isPinned) "取消常去" else "设为常去",
                tint = if (place.isPinned) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier.testTag("remove_saved_place_$index"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "删除历史记录",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

private data class UmbrellaActionItem(
    val label: String,
    val icon: ImageVector,
    val contentDesc: String,
    val tint: Color,
    val tag: String,
    val onClick: () -> Unit,
)

/**
 * Draggable umbrella / radial-fan floating map tools button rendered on the topmost layer.
 * Can be freely dragged anywhere on screen; automatically fans out away from the nearest
 * horizontal edge and stays inside screen bounds when expanded.
 */
@Composable
fun CollapsibleRightMapControls(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    showCarPreviewFrame: Boolean,
    isMuted: Boolean,
    onToggleCarPreviewFrame: () -> Unit,
    onToggleMute: () -> Unit,
    onMarkParkingClick: () -> Unit,
    onLocateClick: () -> Unit,
    anchorX: Float,
    anchorY: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onDragStart: () -> Unit = {},
    onDragDelta: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    hasParkingSpot: Boolean = false,
    careMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }

    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    val toggleRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quick_menu_rotation",
    )
    val expandProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "umbrella_expand_progress",
    )
    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quick_menu_drag_scale",
    )
    val anchorElevation by animateDpAsState(
        targetValue = when {
            isDragging -> 12.dp
            expanded -> 10.dp
            else -> 6.dp
        },
        label = "quick_menu_elevation",
    )

    val buttonSize = if (careMode) 56.dp else 48.dp
    val iconSize = if (careMode) 26.dp else 22.dp
    val muteDesc = stringResource(R.string.content_desc_voice)
    val locateDesc = stringResource(R.string.content_desc_locate)
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    val actions = buildList {
        if (!careMode) {
            add(
                UmbrellaActionItem(
                    label = if (showCarPreviewFrame) "关闭车机预览" else "车机预览",
                    icon = Icons.Rounded.DirectionsCar,
                    contentDesc = "开关车机尺寸预览框",
                    tint = if (showCarPreviewFrame) NavPrimaryBlue else onSurfaceColor,
                    tag = "toggle_car_preview_button",
                    onClick = {
                        onToggleExpanded()
                        onToggleCarPreviewFrame()
                    },
                )
            )
        }
        add(
            UmbrellaActionItem(
                label = if (isMuted) "取消静音" else "静音播报",
                icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDesc = muteDesc,
                tint = if (isMuted) SignalRed else primaryColor,
                tag = "quick_mute_button",
                onClick = {
                    onToggleExpanded()
                    onToggleMute()
                },
            )
        )
        add(
            UmbrellaActionItem(
                label = if (hasParkingSpot) "更新停车标记" else "停车标记",
                icon = Icons.Rounded.LocalParking,
                contentDesc = "标记当前停车位置",
                tint = NavPrimaryBlue,
                tag = "mark_parking_button",
                onClick = {
                    onToggleExpanded()
                    onMarkParkingClick()
                },
            )
        )
        add(
            UmbrellaActionItem(
                label = "重新定位",
                icon = Icons.Rounded.MyLocation,
                contentDesc = locateDesc,
                tint = NavPrimaryBlue,
                tag = "locate_button",
                onClick = {
                    onToggleExpanded()
                    onLocateClick()
                },
            )
        )
    }

    val anglesDeg = when (actions.size) {
        3 -> listOf(-56f, 0f, 56f)
        else -> listOf(-70f, -24f, 24f, 70f)
    }
    val fanRadiusPx = with(density) { (if (careMode) 128.dp else 120.dp).toPx() }
    val buttonSizePx = with(density) { buttonSize.toPx() }
    val radialEstWidthPx = with(density) { (if (careMode) 96.dp else 88.dp).toPx() }
    val radialEstHeightPx = with(density) { (if (careMode) 82.dp else 72.dp).toPx() }
    val safeMarginPx = with(density) { 8.dp.toPx() }

    val anchorCenterX = anchorX + buttonSizePx / 2f
    val anchorCenterY = anchorY + buttonSizePx / 2f
    val fanDirX = if (anchorCenterX < containerWidthPx / 2f) 1f else -1f
    val showFan = expanded || expandProgress > 0.02f

    Box(modifier = modifier.fillMaxSize()) {
        if (showFan) {
            val maxItemX = (containerWidthPx - radialEstWidthPx - safeMarginPx).coerceAtLeast(safeMarginPx)
            val maxItemY = (containerHeightPx - radialEstHeightPx - safeMarginPx).coerceAtLeast(safeMarginPx)

            actions.forEachIndexed { index, item ->
                val rad = anglesDeg[index] * PI / 180.0
                val targetCenterX = anchorCenterX + (fanDirX * fanRadiusPx * cos(rad) * expandProgress).toFloat()
                val targetCenterY = anchorCenterY + (fanRadiusPx * sin(rad) * expandProgress).toFloat()
                val rawX = targetCenterX - radialEstWidthPx / 2f
                val rawY = targetCenterY - buttonSizePx / 2f
                val clampedX = rawX.coerceIn(safeMarginPx, maxItemX)
                val clampedY = rawY.coerceIn(safeMarginPx, maxItemY)
                val itemScale = (0.55f + 0.45f * expandProgress).coerceIn(0f, 1.08f)
                val itemAlpha = expandProgress.coerceIn(0f, 1f)

                UmbrellaRadialButton(
                    item = item,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    modifier = Modifier
                        .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                        .scale(itemScale)
                        .alpha(itemAlpha),
                )
            }
        }

        // Draggable circular anchor button (48.dp+ touch target)
        Surface(
            onClick = onToggleExpanded,
            shape = CircleShape,
            color = if (expanded) NavPrimaryBlue else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(
                width = 1.dp,
                color = if (expanded) NavPrimaryBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
            ),
            shadowElevation = anchorElevation,
            modifier = Modifier
                .offset { IntOffset(anchorX.roundToInt(), anchorY.roundToInt()) }
                .scale(dragScale)
                .size(buttonSize)
                .testTag("quick_menu_toggle_button")
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            latestOnDragStart()
                        },
                        onDragEnd = {
                            isDragging = false
                            latestOnDragEnd()
                        },
                        onDragCancel = {
                            isDragging = false
                            latestOnDragEnd()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestOnDragDelta(dragAmount)
                        },
                    )
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.Close else Icons.Rounded.Tune,
                    contentDescription = if (expanded) "收起快捷工具栏" else "展开快捷工具栏，可拖动移动位置",
                    tint = if (expanded) Color.White else NavPrimaryBlue,
                    modifier = Modifier
                        .size(iconSize)
                        .rotate(toggleRotation),
                )
            }
        }
    }
}

@Composable
private fun UmbrellaRadialButton(
    item: UmbrellaActionItem,
    buttonSize: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Surface(
            onClick = item.onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(buttonSize)
                .testTag(item.tag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.contentDesc,
                    tint = item.tint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(100.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            shadowElevation = 3.dp,
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}
