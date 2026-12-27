package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DemoRoutesCatalog
import com.example.model.ActiveNavState
import com.example.model.DemoRoute
import com.example.model.GeoPoint
import com.example.model.MapStyleOption
import com.example.model.NavMode
import com.example.model.TrafficLightPhase
import com.example.model.TtsStatus
import com.example.model.VehicleIconStyle
import com.example.model.VoiceCategory
import com.example.model.VoiceSettings
import com.example.ui.theme.HudBannerBgDark
import com.example.ui.theme.HudBannerBgLight
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TabularNumericStyle
import com.example.ui.theme.VoiceNavTheme

private enum class CarHudCardId(val displayName: String) {
    MANEUVER("转向与车道引导"),
    TRAFFIC_LIGHT("红绿灯提示"),
    TRIP_SUMMARY("行程与控制栏"),
}

/**
 * Full-bleed widescreen Car Head-Unit (车机横屏) HUD:
 * - The map fills 100% of the entire screen edge-to-edge.
 * - Floating LEFT scrollable overlay deck: maneuver card, dynamic lane diagram, traffic light card, ETA & controls.
 *   Supports vertical scrolling for shorter car displays and long-press deletion with automatic reflow.
 * - Floating TOP-RIGHT corner: red-ring speed limit sign + live speedometer (+ camera alert).
 * - Floating BOTTOM-RIGHT: voice subtitle banner + minimalist circular white two-state compass.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CarLandscapeCockpitHud(
    nav: ActiveNavState,
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    isDarkTheme: Boolean,
    mapContent: @Composable () -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleMute: () -> Unit,
    onExitNav: () -> Unit,
    onToggleNavMode: () -> Unit = {},
    isNorthUpMode: Boolean = false,
    onToggleCompass: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val careMode = settings.enableCareMode
    val bannerBg = if (isDarkTheme) HudBannerBgDark.copy(alpha = 0.94f) else HudBannerBgLight.copy(alpha = 0.95f)
    val haptic = LocalHapticFeedback.current
    val leftScrollState = rememberScrollState()

    var hiddenCards by remember { mutableStateOf(setOf<CarHudCardId>()) }
    var pendingDeleteCard by remember { mutableStateOf<CarHudCardId?>(null) }

    pendingDeleteCard?.let { cardToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCard = null },
            title = {
                Text(
                    text = "删除「${cardToDelete.displayName}」？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "确认后将隐藏此信息方块，下方方块会自动上移补位；您随时可在左侧底部恢复显示。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        hiddenCards = hiddenCards + cardToDelete
                        pendingDeleteCard = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalRed,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("confirm_delete_car_card_button"),
                ) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteCard = null },
                    modifier = Modifier.testTag("cancel_delete_car_card_button"),
                ) {
                    Text("取消")
                }
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. FULL-BLEED MAP LAYER (occupies 100% of screen behind all overlays)
        Box(modifier = Modifier.fillMaxSize()) {
            mapContent()
        }

        // 2. FLOATING HUD OVERLAY LAYER (respects safe cutouts/bars)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp),
        ) {
            // LEFT FLOATING SCROLLABLE COLUMN: adapts cleanly to short car screens, long-press any card to delete & reflow
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .width(296.dp)
                    .fillMaxHeight()
                    .verticalScroll(leftScrollState)
                    .testTag("car_left_scrollable_deck"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Card 1: Maneuver + Dynamic Lane Diagram Card
                AnimatedVisibility(
                    visible = CarHudCardId.MANEUVER !in hiddenCards,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bannerBg,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    pendingDeleteCard = CarHudCardId.MANEUVER
                                },
                            )
                            .testTag("car_card_maneuver"),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (careMode) 56.dp else 46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TurnArrowIcon(turnType = nav.currentStep.turnType, size = if (careMode) 40.dp else 32.dp)
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (nav.arrived) "到达" else "${nav.distanceToNextManeuverMeters}",
                                            style = TabularNumericStyle.copy(fontSize = if (careMode) 34.sp else 26.sp),
                                            color = Color.White,
                                        )
                                        if (!nav.arrived) {
                                            Text(
                                                text = "米",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.padding(bottom = 3.dp),
                                            )
                                        }
                                        Text(
                                            text = nav.currentStep.turnType.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color(0xFF6EE7B7),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(bottom = 3.dp),
                                        )
                                    }
                                    Text(
                                        text = "进入 ${nav.currentStep.nextRoadName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            nav.currentStep.laneGuidance?.let { guidance ->
                                LaneGuidanceBar(guidance = guidance)
                            }
                        }
                    }
                }

                // Card 2: Floating Traffic Light Card
                AnimatedVisibility(
                    visible = nav.upcomingTrafficLight != null && CarHudCardId.TRAFFIC_LIGHT !in hiddenCards,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    nav.upcomingTrafficLight?.let { light ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        pendingDeleteCard = CarHudCardId.TRAFFIC_LIGHT
                                    },
                                )
                                .testTag("car_card_traffic_light"),
                        ) {
                            TrafficLightCountdownCard(
                                light = light,
                                distanceMeters = nav.distanceToTrafficLightMeters,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Card 3: Floating ETA & Playback Deck (auto-slides up cleanly if upper cards are deleted)
                AnimatedVisibility(
                    visible = CarHudCardId.TRIP_SUMMARY !in hiddenCards,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.93f),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    pendingDeleteCard = CarHudCardId.TRIP_SUMMARY
                                },
                            )
                            .testTag("car_card_trip_summary"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (nav.arrived) "已到达终点" else "剩 ${nav.remainingMinutes} 分钟 · ${String.format("%.1f", nav.remainingDistanceKm)} km",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!careMode) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Traffic,
                                                contentDescription = null,
                                                tint = SignalGreen,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = "余 ${nav.remainingLightsCount} 灯 · ${nav.route.destName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = onExitNav,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SignalRed,
                                        contentColor = Color.White,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("car_exit_nav_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.exit_nav),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (nav.navMode == NavMode.LIVE_GPS) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (nav.isOffRouteRerouting) {
                                                SignalAmber.copy(alpha = 0.2f)
                                            } else {
                                                SignalGreen.copy(alpha = 0.16f)
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onToggleNavMode() }
                                                .testTag("car_nav_mode_badge"),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            ) {
                                                Text(
                                                    text = if (nav.isOffRouteRerouting) "偏航重算中..." else "实景 GPS · 点此切模拟",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (nav.isOffRouteRerouting) SignalAmber else SignalGreen,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = onTogglePlayPause,
                                            modifier = Modifier.testTag("car_play_pause_button"),
                                        ) {
                                            Icon(
                                                imageVector = if (nav.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.content_desc_play_pause),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        if (!careMode) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onCycleSpeed() }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                                    .testTag("car_speed_button"),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.FastForward,
                                                        contentDescription = "倍速",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = "${nav.playbackSpeed}x",
                                                        style = TabularNumericStyle.copy(fontSize = 12.sp),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = onSkipNext,
                                                modifier = Modifier.testTag("car_next_intersection_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SkipNext,
                                                    contentDescription = stringResource(R.string.content_desc_next_event),
                                                )
                                            }
                                        }
                                    }
                                }

                                FilledTonalIconButton(
                                    onClick = onToggleMute,
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = if (settings.isMuted) {
                                            SignalRed.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                    ),
                                    modifier = Modifier.testTag("car_mute_button"),
                                ) {
                                    Icon(
                                        imageVector = if (settings.isMuted) {
                                            Icons.AutoMirrored.Rounded.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = stringResource(R.string.content_desc_voice),
                                        tint = if (settings.isMuted) SignalRed else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Restore button shown only when the user has deleted one or more left-side info blocks
                if (hiddenCards.isNotEmpty()) {
                    Surface(
                        onClick = { hiddenCards = emptySet() },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("restore_car_cards_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = NavPrimaryBlue,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "恢复已删除方块（${hiddenCards.size}）",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NavPrimaryBlue,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // TOP-RIGHT FLOATING SPEEDOMETER & SPEED LIMIT SIGN (+ Camera Alert)
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xE80F172A),
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(
                        1.dp,
                        Color.White.copy(alpha = 0.16f),
                        RoundedCornerShape(24.dp),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Live Speedometer
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${nav.currentSpeedKmh}",
                                style = TabularNumericStyle.copy(fontSize = if (careMode) 30.sp else 24.sp),
                                color = if (nav.isWaitingAtRedLight) SignalRed else Color.White,
                            )
                            Text(
                                text = if (nav.isWaitingAtRedLight) "等待" else "km/h",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = if (careMode) 12.sp else 10.sp,
                            )
                        }

                        // Circular Speed Limit Sign (prefers camera-corrected limit from road sign OCR!)
                        val effectiveLimit = nav.correctedSpeedLimitKmh
                            ?: nav.activeCameraAlert?.speedLimitKmh
                            ?: nav.currentStep.speedLimitKmh
                        val limitBorderColor = if (nav.correctedSpeedLimitKmh != null) SignalGreen else SignalRed

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(if (careMode) 56.dp else 48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(4.dp, limitBorderColor, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$effectiveLimit",
                                    style = TabularNumericStyle.copy(fontSize = if (careMode) 22.sp else 18.sp),
                                    color = Color(0xFF0F172A),
                                )
                            }
                            if (nav.correctedSpeedLimitKmh != null && !careMode) {
                                Text(
                                    text = "已矫正",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalGreen,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Compact Camera Alert Pill below speed/limit
                nav.activeCameraAlert?.let { cam ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalAmber,
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "电子眼提醒",
                                tint = Color(0xFF1E293B),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${cam.title} ${cam.speedLimitKmh}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF1E293B),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // BOTTOM-RIGHT: Voice Subtitle Banner + Minimalist Circular White Compass (tap North-Up <-> Heading-Up)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = 308.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VoiceSubtitleBanner(
                    visible = true,
                    subtitle = ttsStatus.currentSubtitle,
                    category = ttsStatus.currentCategory,
                    isSpeaking = ttsStatus.isSpeaking,
                    modifier = Modifier.widthIn(max = 420.dp),
                )

                if (settings.showMapCompass) {
                    MapCompassBadge(
                        isNorthUpMode = isNorthUpMode,
                        onToggleCompass = onToggleCompass,
                        careMode = careMode,
                        fallbackBearingDegrees = nav.bearingDegrees,
                    )
                }
            }
        }
    }
}

/**
 * Interactive 16:9 widescreen Car Head-Unit preview frame inside phone portrait mode.
 * Mirrors the exact full-bleed map + left floating overlay stack + top-right speed/limit sign layout.
 */
@Composable
fun CarHeadUnitPreviewFrame(
    route: DemoRoute,
    isDarkTheme: Boolean,
    onLaunchAutoplay: () -> Unit,
    modifier: Modifier = Modifier,
    vehicleIconStyle: VehicleIconStyle = VehicleIconStyle.ASURADA,
) {
    val firstStep = route.steps.first()
    val firstLight = route.trafficLights.firstOrNull()?.copy(
        currentPhase = TrafficLightPhase.RED,
        remainingSeconds = 12,
        totalPhaseSeconds = 18,
    )

    Surface(
        onClick = onLaunchAutoplay,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A111D),
        border = BorderStroke(2.dp, Color(0xFF334155)),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("car_head_unit_preview_frame"),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = Color(0xFF22D3EE),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "车机预览 · Utrecht · 1280×720 (16:9)",
                        style = TabularNumericStyle.copy(fontSize = 10.sp),
                        color = Color(0xFFCBD5E1),
                    )
                }
                Text(
                    text = "点击全屏横屏",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF38BDF8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // True 16:9 Full-Bleed Map + Floating Overlay Layout Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                // Full-bleed background map
                NavigationMapSurface(
                    route = route,
                    activeNav = null,
                    userLocation = null,
                    hasLocationPermission = false,
                    isDarkTheme = isDarkTheme,
                    mapStyle = MapStyleOption.STANDARD,
                    showTrafficOverlay = true,
                    focusTrigger = 0,
                    isCarSplitLayout = true,
                    useLightweightPreview = true,
                    vehicleIconStyle = vehicleIconStyle,
                    modifier = Modifier.fillMaxSize(),
                )

                // Left Floating Overlay Stack
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.42f)
                        .fillMaxHeight()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = HudBannerBgLight.copy(alpha = 0.94f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TurnArrowIcon(turnType = firstStep.turnType, size = 18.dp)
                                Column {
                                    Text(
                                        text = "${firstStep.distanceMeters}m ${firstStep.turnType.label}",
                                        style = TabularNumericStyle.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = firstStep.nextRoadName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            firstStep.laneGuidance?.let { g ->
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = Color(0xFF0A2E20),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "车道：${g.fullHint}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF6EE7B7),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }

                    firstLight?.let { tl ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xE80B1526),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(SignalRed),
                                    )
                                    Text(
                                        text = "红灯 ${tl.remainingSeconds}s",
                                        style = TabularNumericStyle.copy(fontSize = 9.sp),
                                        color = SignalRed,
                                    )
                                }
                                Text(
                                    text = "${route.trafficLightCount}灯",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 8.sp,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = NavPrimaryBlue.copy(alpha = 0.95f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = "横屏 Autoplay",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Top-Right Floating Speedometer & Speed Limit Sign
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE80F172A),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "42",
                            style = TabularNumericStyle.copy(fontSize = 11.sp),
                            color = Color.White,
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(2.dp, SignalRed, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${firstStep.speedLimitKmh}",
                                style = TabularNumericStyle.copy(fontSize = 9.sp),
                                color = Color(0xFF0F172A),
                            )
                        }
                    }
                }

                // Bottom-Right Mini Voice Subtitle Pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xDD0B1526),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = "“红灯12秒，${firstStep.laneGuidance?.spokenActionPhrase ?: "走右侧车道"}”",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Preview(
    name = "车机横屏 Utrecht 1280x720",
    device = "spec:width=1280dp,height=720dp,dpi=160,orientation=landscape",
    showBackground = true,
)
@Composable
private fun CarHeadUnitLandscapePreview() {
    val route = DemoRoutesCatalog.allRoutes.first()
    val step = route.steps.first()
    val sampleNav = ActiveNavState(
        route = route,
        isPlaying = true,
        playbackSpeed = 1,
        progress = 0.14f,
        currentPosition = GeoPoint(52.0906, 5.1088),
        bearingDegrees = 25f,
        currentSpeedKmh = 42,
        currentStep = step,
        distanceToNextManeuverMeters = 260,
        upcomingTrafficLight = route.trafficLights.first().copy(
            currentPhase = TrafficLightPhase.RED,
            remainingSeconds = 11,
            totalPhaseSeconds = 18,
        ),
        distanceToTrafficLightMeters = 180,
        remainingLightsCount = 4,
        remainingDistanceKm = 2.1f,
        remainingMinutes = 7,
    )
    VoiceNavTheme(darkTheme = true) {
        CarLandscapeCockpitHud(
            nav = sampleNav,
            settings = VoiceSettings(),
            ttsStatus = TtsStatus(
                isReady = true,
                hasChineseVoice = true,
                isSpeaking = true,
                currentSubtitle = "前方 Vredenburg 路口红灯，还剩11秒，请靠右侧第3、4车道排队等待。",
                currentCategory = VoiceCategory.TRAFFIC_LIGHT,
            ),
            isDarkTheme = true,
            mapContent = {
                NavigationMapSurface(
                    route = route,
                    activeNav = sampleNav,
                    userLocation = null,
                    hasLocationPermission = false,
                    isDarkTheme = true,
                    mapStyle = MapStyleOption.STANDARD,
                    showTrafficOverlay = true,
                    focusTrigger = 0,
                    isCarSplitLayout = true,
                    useLightweightPreview = true,
                )
            },
            onTogglePlayPause = {},
            onCycleSpeed = {},
            onSkipNext = {},
            onToggleMute = {},
            onExitNav = {},
        )
    }
}
