package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BroadcastDensity
import com.example.model.MapStyleOption
import com.example.model.ParkingSpot
import com.example.model.ThemeMode
import com.example.model.TtsStatus
import com.example.model.VehicleIconStyle
import com.example.model.VoiceCategory
import com.example.model.VoiceLogEntry
import com.example.model.VoicePack
import com.example.model.VoicePersona
import com.example.model.VoiceSettings
import com.example.ui.components.VehicleSpriteThumbnail
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TabularNumericStyle
import com.example.util.MapsConfig
import com.example.viewmodel.SettingsSubPage

/**
 * Unified Settings Hub consolidating Display/Care Mode, Cockpit Style (Vehicle + Voice Pack),
 * Voice Guidance Studio, Map & Car Settings, and Broadcast Logs into clean logical categories.
 */
@Composable
fun LogsAndSettingsScreen(
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    logs: List<VoiceLogEntry>,
    activeSubPage: SettingsSubPage,
    onOpenSubPage: (SettingsSubPage) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onSelectVehicleIcon: (VehicleIconStyle) -> Unit,
    onSelectVoicePack: (VoicePack) -> Unit,
    onPreviewVoicePack: (VoicePack) -> Unit,
    onToggleCareMode: (Boolean) -> Unit,
    onToggleTrafficOverlay: (Boolean) -> Unit,
    onToggleAutoCarLandscape: (Boolean) -> Unit,
    parkingSpot: ParkingSpot? = null,
    onToggleAutoParkingMark: (Boolean) -> Unit = {},
    onToggleQuickDestChips: (Boolean) -> Unit = {},
    onToggleRoutePreviewCards: (Boolean) -> Unit = {},
    onToggleMapCompass: (Boolean) -> Unit = {},
    onToggleWakeWord: (Boolean) -> Unit = {},
    onSelectBroadcastDensity: (BroadcastDensity) -> Unit = {},
    onSelectMinBroadcastInterval: (Int) -> Unit = {},
    onSelectPersona: (VoicePersona) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onToggleTrafficLightVoice: (Boolean) -> Unit,
    onSelectWarnSeconds: (Int) -> Unit,
    onToggleGreenGo: (Boolean) -> Unit,
    onToggleLaneVoice: (Boolean) -> Unit,
    onToggleAdvancePreview: (Boolean) -> Unit,
    onSelectAdvanceDistance: (Int) -> Unit,
    onToggleCameraAlert: (Boolean) -> Unit,
    onToggleChime: (Boolean) -> Unit,
    onPreviewSpeech: (String, VoiceCategory) -> Unit,
    onReplayLog: (VoiceLogEntry) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (activeSubPage) {
        SettingsSubPage.COCKPIT_STYLE -> {
            CockpitStyleSubScreen(
                settings = settings,
                ttsStatus = ttsStatus,
                onSelectVehicleIcon = onSelectVehicleIcon,
                onSelectVoicePack = onSelectVoicePack,
                onPreviewVoicePack = onPreviewVoicePack,
                onBack = { onOpenSubPage(SettingsSubPage.MAIN) },
                modifier = modifier,
            )
            return
        }

        SettingsSubPage.VOICE_STUDIO -> {
            VoiceStudioScreen(
                settings = settings,
                ttsStatus = ttsStatus,
                onSelectPersona = onSelectPersona,
                onSpeechRateChange = onSpeechRateChange,
                onSpeechPitchChange = onSpeechPitchChange,
                onToggleTrafficLightVoice = onToggleTrafficLightVoice,
                onSelectWarnSeconds = onSelectWarnSeconds,
                onToggleGreenGo = onToggleGreenGo,
                onToggleLaneVoice = onToggleLaneVoice,
                onToggleAdvancePreview = onToggleAdvancePreview,
                onSelectAdvanceDistance = onSelectAdvanceDistance,
                onToggleCameraAlert = onToggleCameraAlert,
                onToggleChime = onToggleChime,
                onSelectBroadcastDensity = onSelectBroadcastDensity,
                onSelectMinBroadcastInterval = onSelectMinBroadcastInterval,
                onPreviewSpeech = onPreviewSpeech,
                onBack = { onOpenSubPage(SettingsSubPage.MAIN) },
                modifier = modifier,
            )
            return
        }

        SettingsSubPage.VOICE_LOGS -> {
            VoiceLogsSubScreen(
                logs = logs,
                onReplayLog = onReplayLog,
                onClearLogs = onClearLogs,
                onBack = { onOpenSubPage(SettingsSubPage.MAIN) },
                modifier = modifier,
            )
            return
        }

        SettingsSubPage.MAIN -> Unit
    }

    val careMode = settings.enableCareMode
    val iconSize = if (careMode) 24.dp else 20.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "设置",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (!careMode) {
                        Text(
                            text = "关怀模式、车标与语音包、播报定制及地图偏好",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // CATEGORY 1: 显示与关怀 (Care Mode + Theme)
            item {
                SettingsGroupHeader(
                    title = "显示与关怀",
                    icon = Icons.Rounded.AccessibilityNew,
                    careMode = careMode,
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (careMode) 1.5.dp else 1.dp,
                        color = if (careMode) SignalGreen.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Care Mode Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (careMode) 44.dp else 38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SignalGreen.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccessibilityNew,
                                        contentDescription = null,
                                        tint = SignalGreen,
                                        modifier = Modifier.size(iconSize),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "关怀模式",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "极简界面、放大字体和图标，隐藏次要信息",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = settings.enableCareMode,
                                onCheckedChange = onToggleCareMode,
                                modifier = Modifier.testTag("toggle_care_mode"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Theme Mode Selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(iconSize),
                                )
                                Text(
                                    text = "界面主题",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.themeMode == mode,
                                        onClick = { onSelectTheme(mode) },
                                        label = { Text(mode.label) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // CATEGORY 2: 座舱与语音 (Unified Sub-menus: Cockpit Style + Voice Studio)
            item {
                SettingsGroupHeader(
                    title = "座舱与语音",
                    icon = Icons.Rounded.RecordVoiceOver,
                    careMode = careMode,
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Sub-menu 1: Vehicle Icon & Voice Pack
                        Surface(
                            onClick = { onOpenSubPage(SettingsSubPage.COCKPIT_STYLE) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, NavPrimaryBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_cockpit_style_submenu"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (careMode) 52.dp else 46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    VehicleSpriteThumbnail(
                                        style = settings.vehicleIconStyle,
                                        size = if (careMode) 44.dp else 38.dp,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "车标与语音包",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${settings.vehicleIconStyle.label} · ${settings.voicePack.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "进入车标与语音包设置",
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(if (careMode) 26.dp else 22.dp),
                                )
                            }
                        }

                        // Sub-menu 2: Voice Broadcast Rules, Density & Speed/Pitch
                        val voiceSummary = buildString {
                            append(settings.broadcastDensity.label)
                            append(" · 间隔 ")
                            append(settings.minBroadcastIntervalSec)
                            append("秒 · ")
                            append(settings.persona.label)
                            if (settings.isMuted) append(" · 已静音")
                        }
                        SettingsSubMenuEntryRow(
                            icon = Icons.Rounded.Tune,
                            iconTint = NavPrimaryBlue,
                            title = "语音播报与播报密度",
                            subtitle = voiceSummary,
                            careMode = careMode,
                            tag = "open_voice_studio_submenu",
                            onClick = { onOpenSubPage(SettingsSubPage.VOICE_STUDIO) },
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )

                        // Wake word "阿斯拉达" toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (careMode) 42.dp else 36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NavPrimaryBlue.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = NavPrimaryBlue,
                                        modifier = Modifier.size(iconSize),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "语音唤醒“阿斯拉达”",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!careMode) {
                                        Text(
                                            text = "随时喊“阿斯拉达”语音搜索目的地、标记停车或静音",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.enableWakeWord,
                                onCheckedChange = onToggleWakeWord,
                                modifier = Modifier.testTag("toggle_wake_word"),
                            )
                        }
                    }
                }
            }

            // CATEGORY 3: 地图与导航偏好
            item {
                SettingsGroupHeader(
                    title = "地图与车机",
                    icon = Icons.Rounded.Map,
                    careMode = careMode,
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "底图图层",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MapStyleOption.entries.forEach { style ->
                                    FilterChip(
                                        selected = settings.mapStyle == style,
                                        onClick = { onSelectMapStyle(style) },
                                        label = { Text(style.label) },
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = SignalGreen,
                                    modifier = Modifier.size(iconSize),
                                )
                                Column {
                                    Text("路线拥堵着色", style = MaterialTheme.typography.titleSmall)
                                    if (!careMode) {
                                        Text(
                                            "按畅通/缓行/拥堵渲染导航路线颜色",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.showTrafficOverlay,
                                onCheckedChange = onToggleTrafficOverlay,
                                modifier = Modifier.testTag("toggle_traffic_overlay"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(iconSize),
                                )
                                Column {
                                    Text("导航自动切换车机横屏", style = MaterialTheme.typography.titleSmall)
                                    if (!careMode) {
                                        Text(
                                            "开始导航后自动横屏展示驾驶舱，退出恢复竖屏",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.enableAutoCarLandscape,
                                onCheckedChange = onToggleAutoCarLandscape,
                                modifier = Modifier.testTag("toggle_auto_car_landscape"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalParking,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(iconSize),
                                )
                                Column {
                                    Text("停车自动标记定位", style = MaterialTheme.typography.titleSmall)
                                    if (!careMode) {
                                        Text(
                                            text = if (parkingSpot != null) {
                                                "当前已记录：${parkingSpot.addressLabel}"
                                            } else {
                                                "到达终点、结束导航或驻车停稳时自动保存车位定位"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.enableAutoParkingMark,
                                onCheckedChange = onToggleAutoParkingMark,
                                modifier = Modifier.testTag("toggle_auto_parking_mark"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sell,
                                    contentDescription = null,
                                    tint = SignalAmber,
                                    modifier = Modifier.size(iconSize),
                                )
                                Column {
                                    Text("顶部快捷地址推荐", style = MaterialTheme.typography.titleSmall)
                                    if (!careMode) {
                                        Text(
                                            text = "显示搜索框下方的常去地点快捷标签栏",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.showQuickDestinationChips,
                                onCheckedChange = onToggleQuickDestChips,
                                modifier = Modifier.testTag("toggle_quick_dest_chips"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Route,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(iconSize),
                                )
                                Column {
                                    Text("底部详细地址推荐卡片", style = MaterialTheme.typography.titleSmall)
                                    if (!careMode) {
                                        Text(
                                            text = "在地图底部显示推荐路线耗时、距离与红绿灯卡片",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.showRoutePreviewCards,
                                onCheckedChange = onToggleRoutePreviewCards,
                                modifier = Modifier.testTag("toggle_route_preview_cards"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = SignalRed,
                                    modifier = Modifier.size(iconSize),
                                )
                                Column {
                                    Text("地图指南针提示", style = MaterialTheme.typography.titleSmall)
                                    if (!careMode) {
                                        Text(
                                            text = "显示实时方向与方位角，轻点指南针可一键回正北",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = settings.showMapCompass,
                                onCheckedChange = onToggleMapCompass,
                                modifier = Modifier.testTag("toggle_map_compass"),
                            )
                        }
                    }
                }
            }

            // CATEGORY 4: 播报记录与服务状态
            if (!careMode || logs.isNotEmpty()) {
                item {
                    SettingsGroupHeader(
                        title = "记录与服务",
                        icon = Icons.Rounded.History,
                        careMode = careMode,
                    )
                }

                item {
                    val configured = MapsConfig.isGoogleMapsConfigured
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SettingsSubMenuEntryRow(
                                icon = Icons.Rounded.History,
                                iconTint = SignalAmber,
                                title = "播报历史记录",
                                subtitle = if (logs.isEmpty()) "暂无播报记录" else "共 ${logs.size} 条，点击查看或重播",
                                careMode = careMode,
                                tag = "open_voice_logs_submenu",
                                onClick = { onOpenSubPage(SettingsSubPage.VOICE_LOGS) },
                            )

                            if (!careMode) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (configured) SignalGreen else NavPrimaryBlue),
                                    )
                                    Text(
                                        text = if (configured) {
                                            "Google Maps 实时底图与路况已连接"
                                        } else {
                                            "当前使用内置高清矢量导航底图"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun SettingsGroupHeader(
    title: String,
    icon: ImageVector,
    careMode: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun SettingsSubMenuEntryRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    careMode: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (careMode) 14.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (careMode) 44.dp else 38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "进入$title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(if (careMode) 26.dp else 22.dp),
            )
        }
    }
}

@Composable
private fun VoiceLogsSubScreen(
    logs: List<VoiceLogEntry>,
    onReplayLog: (VoiceLogEntry) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("voice_logs_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回设置",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = "播报历史（${logs.size}）",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.content_desc_clear_logs),
                            modifier = Modifier.size(18.dp),
                        )
                        Text("清空")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (logs.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(38.dp),
                                )
                                Text(
                                    text = "暂无语音播报记录",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "启动导航或试听语音后，播报记录会保存在这里并支持一键重播。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { entry ->
                        VoiceLogItemCard(entry = entry, onReplay = { onReplayLog(entry) })
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceLogItemCard(
    entry: VoiceLogEntry,
    onReplay: () -> Unit,
) {
    val badgeColor = when (entry.category) {
        VoiceCategory.TRAFFIC_LIGHT -> SignalRed
        VoiceCategory.GREEN_GO -> SignalGreen
        VoiceCategory.LANE_CHANGE -> NavPrimaryBlue
        VoiceCategory.CAMERA -> SignalAmber
        VoiceCategory.TURN -> Color(0xFF06B6D4)
        VoiceCategory.SYSTEM -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = entry.category.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = entry.timestampText,
                        style = TabularNumericStyle.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            IconButton(
                onClick = onReplay,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .testTag("replay_log_${entry.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.content_desc_replay),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
