package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.example.R
import com.example.data.PlaceSuggestion
import com.example.data.ResolvedPlace
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.model.ActiveNavState
import com.example.model.DemoRoute
import com.example.model.GeoPoint
import com.example.model.NavMode
import com.example.model.ParkingSpot
import com.example.model.SavedPlace
import com.example.model.TtsStatus
import com.example.model.VoiceSettings
import com.example.viewmodel.MapPickTarget
import com.example.ui.components.CarHeadUnitPreviewFrame
import com.example.ui.components.CarLandscapeCockpitHud
import com.example.ui.components.CollapsibleRightMapControls
import com.example.ui.components.DestinationSuggestionsPanel
import com.example.ui.components.LaneGuidanceBar
import com.example.ui.components.MapCompassBadge
import com.example.ui.components.NavigationMapSurface
import com.example.ui.components.ParkingSpotCard
import com.example.ui.components.TrafficLightCountdownCard
import com.example.ui.components.TurnArrowIcon
import com.example.ui.components.VoiceSubtitleBanner
import com.example.ui.theme.HudBannerBgDark
import com.example.ui.theme.HudBannerBgLight
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TabularNumericStyle
import com.example.util.MapsConfig
import com.example.voice.VoiceInputUiState

@Composable
fun MapNavigationScreen(
    routes: List<DemoRoute>,
    selectedRoute: DemoRoute,
    savedPlaces: List<SavedPlace>,
    searchQuery: String,
    activeNav: ActiveNavState?,
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    userLocation: GeoPoint?,
    userLocationLabel: String,
    isOriginCalibrated: Boolean,
    isLocating: Boolean,
    isPlanningRoute: Boolean,
    routePlanStatus: String?,
    routePlanIsError: Boolean,
    hasPlannedRoute: Boolean,
    hasLocationPermission: Boolean,
    isDarkTheme: Boolean,
    showCarPreviewFrame: Boolean,
    isAddressBarAtBottom: Boolean,
    mapPickTarget: MapPickTarget,
    pickedDestination: ResolvedPlace?,
    parkingSpot: ParkingSpot? = null,
    onToggleCarPreviewFrame: () -> Unit,
    onToggleAddressBarPosition: () -> Unit,
    onSetMapPickTarget: (MapPickTarget) -> Unit,
    onMapTapPicked: (GeoPoint, String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onPlanDestination: (String?) -> Unit,
    onDismissPlanStatus: () -> Unit,
    onTogglePinSavedPlace: (String) -> Unit,
    onRemoveSavedPlace: (String) -> Unit,
    onClearHistoryPlaces: () -> Unit,
    onCalibrateOriginAddress: (String) -> Unit,
    onCalibrateOriginPoint: (GeoPoint) -> Unit,
    onRestoreLiveGps: () -> Unit,
    onSelectRoute: (DemoRoute) -> Unit,
    onStartNav: (DemoRoute) -> Unit,
    onExitNav: () -> Unit,
    onToggleNavMode: () -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleMute: () -> Unit,
    onCycleTheme: () -> Unit,
    onRequestLocation: () -> Unit,
    onMapLocationDetected: (GeoPoint) -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onMarkParkingHere: () -> Unit = {},
    onUpdateParkingNote: (String) -> Unit = {},
    onClearParkingSpot: () -> Unit = {},
    onNavigateToParking: () -> Unit = {},
    isRefiningParkingLocation: Boolean = false,
    onRefineParkingLocation: () -> Unit = {},
    voiceInputState: VoiceInputUiState = VoiceInputUiState(),
    onVoiceMicClick: () -> Unit = {},
    onToggleWakeWord: (Boolean) -> Unit = {},
    placeSuggestions: List<PlaceSuggestion> = emptyList(),
    isSearchingSuggestions: Boolean = false,
    onSelectPlaceSuggestion: (PlaceSuggestion) -> Unit = {},
    liveHeadingDegrees: Float? = null,
    modifier: Modifier = Modifier,
) {
    var focusTrigger by remember { mutableIntStateOf(0) }
    var focusParkingTrigger by remember { mutableIntStateOf(0) }
    var isNorthUpMode by remember { mutableStateOf(false) }
    var compassToggleSeq by remember { mutableIntStateOf(0) }
    var lastCompassHeading by remember { mutableFloatStateOf(0f) }
    var showSuggestions by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val onToggleCompass: (Float) -> Unit = { currentAzimuth ->
        lastCompassHeading = activeNav?.bearingDegrees ?: liveHeadingDegrees ?: currentAzimuth
        isNorthUpMode = !isNorthUpMode
        compassToggleSeq++
    }

    if (activeNav != null) {
        BackHandler { onExitNav() }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCarLandscape = activeNav != null && maxWidth > maxHeight && maxWidth >= 540.dp

        if (isCarLandscape) {
            // Auto-adapted widescreen Car Head-Unit (车机横屏) split cockpit HUD
            val nav = activeNav!!
            CarLandscapeCockpitHud(
                nav = nav,
                settings = settings,
                ttsStatus = ttsStatus,
                isDarkTheme = isDarkTheme,
                mapContent = {
                    NavigationMapSurface(
                        route = nav.route,
                        activeNav = nav,
                        userLocation = userLocation,
                        hasLocationPermission = hasLocationPermission,
                        isDarkTheme = isDarkTheme,
                        mapStyle = settings.mapStyle,
                        showTrafficOverlay = settings.showTrafficOverlay,
                        focusTrigger = focusTrigger,
                        isCarSplitLayout = true,
                        hasPlannedRoute = hasPlannedRoute,
                        isOriginCalibrated = isOriginCalibrated,
                        isAddressBarAtBottom = isAddressBarAtBottom,
                        pickedDestination = null,
                        parkingSpot = parkingSpot,
                        isNorthUpMode = isNorthUpMode,
                        compassToggleSeq = compassToggleSeq,
                        headingDegrees = nav.bearingDegrees,
                        vehicleIconStyle = settings.vehicleIconStyle,
                        onMapLocationDetected = onMapLocationDetected,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                onTogglePlayPause = onTogglePlayPause,
                onCycleSpeed = onCycleSpeed,
                onSkipNext = onSkipNext,
                onToggleMute = onToggleMute,
                onExitNav = onExitNav,
                onToggleNavMode = onToggleNavMode,
                isNorthUpMode = isNorthUpMode,
                onToggleCompass = onToggleCompass,
            )
        } else {
            // Phone-adapted full-bleed map + overlay HUD
            NavigationMapSurface(
                route = activeNav?.route ?: selectedRoute,
                activeNav = activeNav,
                userLocation = userLocation,
                hasLocationPermission = hasLocationPermission,
                isDarkTheme = isDarkTheme,
                mapStyle = settings.mapStyle,
                showTrafficOverlay = settings.showTrafficOverlay,
                focusTrigger = focusTrigger,
                isCarSplitLayout = false,
                hasPlannedRoute = hasPlannedRoute,
                isOriginCalibrated = isOriginCalibrated,
                isAddressBarAtBottom = isAddressBarAtBottom,
                pickedDestination = pickedDestination,
                parkingSpot = parkingSpot,
                focusParkingTrigger = focusParkingTrigger,
                isNorthUpMode = isNorthUpMode,
                compassToggleSeq = compassToggleSeq,
                headingDegrees = activeNav?.bearingDegrees ?: liveHeadingDegrees ?: lastCompassHeading,
                vehicleIconStyle = settings.vehicleIconStyle,
                onMapLocationDetected = onMapLocationDetected,
                onMapClick = { point ->
                    if (mapPickTarget != MapPickTarget.NONE) {
                        val wasOrigin = mapPickTarget == MapPickTarget.ORIGIN
                        showSuggestions = false
                        focusManager.clearFocus()
                        onMapTapPicked(point, null)
                        if (wasOrigin) focusTrigger++
                    }
                },
                onPoiClick = { poiName, point ->
                    if (mapPickTarget != MapPickTarget.NONE) {
                        val wasOrigin = mapPickTarget == MapPickTarget.ORIGIN
                        showSuggestions = false
                        focusManager.clearFocus()
                        onMapTapPicked(point, poiName)
                        if (wasOrigin) focusTrigger++
                    }
                },
                onMapLongClick = { point ->
                    showSuggestions = false
                    focusManager.clearFocus()
                    onCalibrateOriginPoint(point)
                    focusTrigger++
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Overlay HUD for Explore Mode (adapts smoothly to phone portrait size + IME keyboard)
            AnimatedVisibility(
                visible = activeNav == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                ExploreOverlay(
                    routes = routes,
                    selectedRoute = selectedRoute,
                    savedPlaces = savedPlaces,
                    searchQuery = searchQuery,
                    userLocation = userLocation,
                    userLocationLabel = userLocationLabel,
                    isOriginCalibrated = isOriginCalibrated,
                    isLocating = isLocating,
                    isPlanningRoute = isPlanningRoute,
                    routePlanStatus = routePlanStatus,
                    routePlanIsError = routePlanIsError,
                    hasPlannedRoute = hasPlannedRoute,
                    settings = settings,
                    ttsStatus = ttsStatus,
                    isDarkTheme = isDarkTheme,
                    showCarPreviewFrame = showCarPreviewFrame && maxHeight >= 600.dp,
                    isAddressBarAtBottom = isAddressBarAtBottom,
                    showSuggestions = showSuggestions,
                    mapPickTarget = mapPickTarget,
                    parkingSpot = parkingSpot,
                    onShowSuggestionsChange = { showSuggestions = it },
                    onSetMapPickTarget = onSetMapPickTarget,
                    onToggleCarPreviewFrame = onToggleCarPreviewFrame,
                    onToggleAddressBarPosition = onToggleAddressBarPosition,
                    onSearchChange = onSearchChange,
                    onPlanDestination = onPlanDestination,
                    onDismissPlanStatus = onDismissPlanStatus,
                    onTogglePinSavedPlace = onTogglePinSavedPlace,
                    onRemoveSavedPlace = onRemoveSavedPlace,
                    onClearHistoryPlaces = onClearHistoryPlaces,
                    onCalibrateOriginAddress = { addr ->
                        onCalibrateOriginAddress(addr)
                        focusTrigger++
                    },
                    onRestoreLiveGps = {
                        onRestoreLiveGps()
                        onRequestLocation()
                        focusTrigger++
                    },
                    onSelectRoute = onSelectRoute,
                    onStartNav = onStartNav,
                    onToggleMute = onToggleMute,
                    onCycleTheme = onCycleTheme,
                    onLocateClick = {
                        focusTrigger++
                        onRequestLocation()
                    },
                    onOpenVoiceStudio = onOpenVoiceStudio,
                    onMarkParkingHere = {
                        onMarkParkingHere()
                        focusParkingTrigger++
                    },
                    onFocusParking = { focusParkingTrigger++ },
                    onUpdateParkingNote = onUpdateParkingNote,
                    onClearParkingSpot = onClearParkingSpot,
                    onNavigateToParking = onNavigateToParking,
                    isRefiningParkingLocation = isRefiningParkingLocation,
                    onRefineParkingLocation = {
                        onRefineParkingLocation()
                        focusParkingTrigger++
                    },
                    voiceInputState = voiceInputState,
                    onVoiceMicClick = onVoiceMicClick,
                    onToggleWakeWord = onToggleWakeWord,
                    placeSuggestions = placeSuggestions,
                    isSearchingSuggestions = isSearchingSuggestions,
                    onSelectPlaceSuggestion = onSelectPlaceSuggestion,
                    liveHeadingDegrees = liveHeadingDegrees,
                    isNorthUpMode = isNorthUpMode,
                    onToggleCompass = onToggleCompass,
                )
            }

            // Fallback vertical HUD if user manually disables auto-landscape or uses split-screen
            AnimatedVisibility(
                visible = activeNav != null,
                enter = slideInVertically { -it / 4 } + fadeIn(),
                exit = slideOutVertically { -it / 4 } + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                activeNav?.let { nav ->
                    ActiveNavigationHud(
                        nav = nav,
                        settings = settings,
                        ttsStatus = ttsStatus,
                        isDarkTheme = isDarkTheme,
                        onTogglePlayPause = onTogglePlayPause,
                        onCycleSpeed = onCycleSpeed,
                        onSkipNext = onSkipNext,
                        onToggleMute = onToggleMute,
                        onExitNav = onExitNav,
                        onToggleNavMode = onToggleNavMode,
                        isNorthUpMode = isNorthUpMode,
                        onToggleCompass = onToggleCompass,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreOverlay(
    routes: List<DemoRoute>,
    selectedRoute: DemoRoute,
    savedPlaces: List<SavedPlace>,
    searchQuery: String,
    userLocation: GeoPoint?,
    userLocationLabel: String,
    isOriginCalibrated: Boolean,
    isLocating: Boolean,
    isPlanningRoute: Boolean,
    routePlanStatus: String?,
    routePlanIsError: Boolean,
    hasPlannedRoute: Boolean,
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    isDarkTheme: Boolean,
    showCarPreviewFrame: Boolean,
    isAddressBarAtBottom: Boolean,
    showSuggestions: Boolean,
    mapPickTarget: MapPickTarget,
    parkingSpot: ParkingSpot?,
    onShowSuggestionsChange: (Boolean) -> Unit,
    onSetMapPickTarget: (MapPickTarget) -> Unit,
    onToggleCarPreviewFrame: () -> Unit,
    onToggleAddressBarPosition: () -> Unit,
    onSearchChange: (String) -> Unit,
    onPlanDestination: (String?) -> Unit,
    onDismissPlanStatus: () -> Unit,
    onTogglePinSavedPlace: (String) -> Unit,
    onRemoveSavedPlace: (String) -> Unit,
    onClearHistoryPlaces: () -> Unit,
    onCalibrateOriginAddress: (String) -> Unit,
    onRestoreLiveGps: () -> Unit,
    onSelectRoute: (DemoRoute) -> Unit,
    onStartNav: (DemoRoute) -> Unit,
    onToggleMute: () -> Unit,
    onCycleTheme: () -> Unit,
    onLocateClick: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onMarkParkingHere: () -> Unit,
    onFocusParking: () -> Unit,
    onUpdateParkingNote: (String) -> Unit,
    onClearParkingSpot: () -> Unit,
    onNavigateToParking: () -> Unit,
    isRefiningParkingLocation: Boolean,
    onRefineParkingLocation: () -> Unit,
    voiceInputState: VoiceInputUiState,
    onVoiceMicClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    placeSuggestions: List<PlaceSuggestion>,
    isSearchingSuggestions: Boolean,
    onSelectPlaceSuggestion: (PlaceSuggestion) -> Unit,
    liveHeadingDegrees: Float?,
    isNorthUpMode: Boolean,
    onToggleCompass: (Float) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    var isQuickMenuExpanded by remember { mutableStateOf(false) }

    val filteredSavedPlaces = remember(savedPlaces, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            savedPlaces
        } else {
            savedPlaces.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true)
            }
        }
    }

    val quickDestinations = remember(savedPlaces) {
        savedPlaces.take(5).map { it.name }.ifEmpty {
            listOf("Utrecht Centraal", "Domtoren", "Utrecht Science Park", "Vredenburg")
        }
    }

    if (isQuickMenuExpanded) {
        BackHandler { isQuickMenuExpanded = false }
    } else if (showSuggestions || mapPickTarget != MapPickTarget.NONE) {
        BackHandler {
            onShowSuggestionsChange(false)
            onSetMapPickTarget(MapPickTarget.NONE)
            focusManager.clearFocus()
        }
    }
    var showCalibrateDialog by remember { mutableStateOf(false) }
    var calibrateInput by remember(userLocationLabel, isOriginCalibrated) {
        val clean = userLocationLabel
            .removePrefix("我的位置 · ")
            .removePrefix("已矫正 · ")
        mutableStateOf(
            if (clean.startsWith("正在") || clean.startsWith("未") || clean.startsWith("等待")) "" else clean
        )
    }

    if (showCalibrateDialog) {
        AlertDialog(
            onDismissRequest = { showCalibrateDialog = false },
            title = {
                Text(
                    text = "设置出发点",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "默认自动获取地图实时位置作为出发点；您也可以输入自定义地址，或直接点击地图选取起始点。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = calibrateInput,
                        onValueChange = { calibrateInput = it },
                        singleLine = true,
                        label = { Text("自定义出发点地址") },
                        placeholder = { Text("例如 Utrecht Centraal 或街道地址") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calibrate_address_input"),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                showCalibrateDialog = false
                                onShowSuggestionsChange(false)
                                focusManager.clearFocus()
                                onSetMapPickTarget(MapPickTarget.ORIGIN)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_origin_on_map_button"),
                        ) {
                            Text(
                                text = "地图点选起点",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                showCalibrateDialog = false
                                onRestoreLiveGps()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("restore_live_gps_button"),
                        ) {
                            Text(
                                text = "使用实时位置",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCalibrateDialog = false
                        onCalibrateOriginAddress(calibrateInput)
                    },
                    modifier = Modifier.testTag("confirm_calibrate_button"),
                ) {
                    Text("设为出发点")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalibrateDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    val isCustomPlanned = hasPlannedRoute && selectedRoute.id.startsWith("planned_")
    val careMode = settings.enableCareMode

    // Reusable unified Address Planner Card (Origin + Destination + attached Start Navigation CTA)
    val plannerCardContent: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            shadowElevation = 7.dp,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: Current Origin (Calibrated or Live GPS) + Calibrate + Dock Top/Bottom Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (careMode) 54.dp else 48.dp)
                        .clickable { showCalibrateDialog = true }
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isLocating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = SignalGreen,
                            modifier = Modifier.size(if (careMode) 16.dp else 14.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(if (careMode) 13.dp else 11.dp)
                                .clip(CircleShape)
                                .background(if (isOriginCalibrated) NavPrimaryBlue else SignalGreen)
                                .border(2.dp, Color.White, CircleShape),
                        )
                    }
                    Text(
                        text = userLocationLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("origin_location_label"),
                    )
                    if (!careMode && userLocation != null && !isLocating) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isOriginCalibrated) {
                                NavPrimaryBlue.copy(alpha = 0.14f)
                            } else {
                                SignalGreen.copy(alpha = 0.16f)
                            },
                        ) {
                            Text(
                                text = if (isOriginCalibrated) "自定义" else "实时",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOriginCalibrated) NavPrimaryBlue else SignalGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { showCalibrateDialog = true },
                        modifier = Modifier.testTag("calibrate_origin_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditLocationAlt,
                            contentDescription = "自定义出发点",
                            tint = NavPrimaryBlue,
                            modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleAddressBarPosition,
                        modifier = Modifier.testTag("toggle_planner_position_button"),
                    ) {
                        Icon(
                            imageVector = if (isAddressBarAtBottom) {
                                Icons.Rounded.VerticalAlignTop
                            } else {
                                Icons.Rounded.VerticalAlignBottom
                            },
                            contentDescription = if (isAddressBarAtBottom) "地址栏移至顶部" else "地址栏移至底部",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                // Row 2: Destination Input (tapping also activates tap-on-map auto-fill)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            onSearchChange(it)
                            onShowSuggestionsChange(true)
                            onSetMapPickTarget(MapPickTarget.DESTINATION)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        placeholder = {
                            Text(
                                text = if (careMode) "想去哪儿？输入或点地图选点" else "输入目的地，或点此后再点击地图自动填充",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "目的地",
                                tint = SignalRed,
                                modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            onSearchChange("")
                                            onShowSuggestionsChange(true)
                                            onSetMapPickTarget(MapPickTarget.DESTINATION)
                                        },
                                        modifier = Modifier.testTag("clear_search_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "清除目的地",
                                            modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onShowSuggestionsChange(false)
                                        focusManager.clearFocus()
                                        onVoiceMicClick()
                                    },
                                    modifier = Modifier.testTag("voice_search_button"),
                                ) {
                                    Icon(
                                        imageVector = if (voiceInputState.isListening) {
                                            Icons.Rounded.GraphicEq
                                        } else {
                                            Icons.Rounded.Mic
                                        },
                                        contentDescription = if (voiceInputState.isListening) {
                                            "停止语音输入"
                                        } else {
                                            "语音输入目的地（唤醒词：阿斯拉达）"
                                        },
                                        tint = when {
                                            voiceInputState.isListening -> SignalRed
                                            voiceInputState.isWakeStandby || settings.enableWakeWord -> NavPrimaryBlue
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val next = !showSuggestions
                                        onShowSuggestionsChange(next)
                                        if (next) {
                                            onSetMapPickTarget(MapPickTarget.DESTINATION)
                                        }
                                    },
                                    modifier = Modifier.testTag("toggle_suggestions_button"),
                                ) {
                                    Icon(
                                        imageVector = if (showSuggestions) {
                                            Icons.Rounded.KeyboardArrowUp
                                        } else {
                                            Icons.Rounded.History
                                        },
                                        contentDescription = if (showSuggestions) "收起地址推荐" else "展开常去与历史地址",
                                        tint = if (showSuggestions) NavPrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                onShowSuggestionsChange(false)
                                onSetMapPickTarget(MapPickTarget.NONE)
                                focusManager.clearFocus()
                                onPlanDestination(null)
                            },
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    onShowSuggestionsChange(true)
                                    onSetMapPickTarget(MapPickTarget.DESTINATION)
                                }
                            }
                            .testTag("destination_search_input"),
                    )
                }

                // Voice listening / wake word ("阿斯拉达") compact feedback strip
                val showVoiceBar = voiceInputState.isListening ||
                    voiceInputState.isWakeStandby ||
                    settings.enableWakeWord ||
                    voiceInputState.partialText.isNotBlank() ||
                    !voiceInputState.statusHint.isNullOrBlank()
                AnimatedVisibility(visible = showVoiceBar) {
                    val accent = if (voiceInputState.isListening) SignalRed else NavPrimaryBlue
                    val voiceBannerText = when {
                        voiceInputState.partialText.isNotBlank() -> "识别中：${voiceInputState.partialText}"
                        !voiceInputState.statusHint.isNullOrBlank() -> voiceInputState.statusHint!!
                        settings.enableWakeWord -> "喊“阿斯拉达”语音导航目的地"
                        else -> "点击麦克风语音输入"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (voiceInputState.isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = voiceBannerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_input_status_text"),
                        )
                        Surface(
                            onClick = { onToggleWakeWord(!settings.enableWakeWord) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.enableWakeWord) {
                                NavPrimaryBlue.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.testTag("quick_wake_word_pill"),
                        ) {
                            Text(
                                text = if (settings.enableWakeWord) "唤醒开" else "开启唤醒",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (settings.enableWakeWord) NavPrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // Row 3: Start Navigation CTA attached directly under the destination input bar
                val trimmedQuery = searchQuery.trim()
                val startCtaLabel = when {
                    isPlanningRoute -> "正在规划路线..."
                    careMode && trimmedQuery.isNotEmpty() -> "开始导航：$trimmedQuery"
                    careMode && isCustomPlanned -> "开始导航：${selectedRoute.destName}"
                    careMode -> stringResource(R.string.start_demo_nav)
                    trimmedQuery.isNotEmpty() && (!isCustomPlanned || !selectedRoute.destName.equals(trimmedQuery, ignoreCase = true)) ->
                        "开始导航：前往 $trimmedQuery"
                    isCustomPlanned -> "开始导航：前往 ${selectedRoute.destName}"
                    else -> "${stringResource(R.string.start_demo_nav)}（${selectedRoute.trafficLightCount}灯·${selectedRoute.laneChangeCount}变道）"
                }

                Button(
                    onClick = {
                        onShowSuggestionsChange(false)
                        onSetMapPickTarget(MapPickTarget.NONE)
                        focusManager.clearFocus()
                        onStartNav(selectedRoute)
                    },
                    enabled = !isPlanningRoute,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavPrimaryBlue),
                    contentPadding = PaddingValues(
                        vertical = if (careMode) 15.dp else 12.dp,
                        horizontal = 16.dp,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 10.dp)
                        .heightIn(min = if (careMode) 58.dp else 48.dp)
                        .testTag("start_demo_nav_button"),
                ) {
                    if (isPlanningRoute) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                            modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            modifier = Modifier.size(if (careMode) 24.dp else 18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = startCtaLabel,
                        style = if (careMode) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.titleSmall
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    val quickChipsAndStatusContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!careMode && settings.showQuickDestinationChips) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(quickDestinations.size) { index ->
                        val dest = quickDestinations[index]
                        AssistChip(
                            onClick = {
                                focusManager.clearFocus()
                                onPlanDestination(dest)
                            },
                            label = {
                                Text(
                                    text = dest,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Navigation,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("quick_dest_$index"),
                        )
                    }
                }
            }

            // Route planning feedback banner (success or error)
            AnimatedVisibility(visible = routePlanStatus != null) {
                routePlanStatus?.let { statusMsg ->
                    val bannerTint = if (routePlanIsError) {
                        SignalRed.copy(alpha = 0.14f)
                    } else {
                        SignalGreen.copy(alpha = 0.16f)
                    }
                    val borderTint = if (routePlanIsError) {
                        SignalRed.copy(alpha = 0.45f)
                    } else {
                        SignalGreen.copy(alpha = 0.45f)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                        border = BorderStroke(1.dp, borderTint),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bannerTint)
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (routePlanIsError) SignalRed else SignalGreen),
                            )
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("route_plan_status_text"),
                            )
                            IconButton(
                                onClick = onDismissPlanStatus,
                                modifier = Modifier.testTag("dismiss_plan_status_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "关闭提示",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val statusBadgesRow: @Composable () -> Unit = {
        if (!careMode) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadgeChip(
                    text = if (MapsConfig.isGoogleMapsConfigured) {
                        stringResource(R.string.mode_google_badge)
                    } else {
                        stringResource(R.string.mode_vector_badge)
                    },
                    dotColor = if (MapsConfig.isGoogleMapsConfigured) SignalGreen else NavPrimaryBlue,
                )
                if (ttsStatus.isReady) {
                    StatusBadgeChip(
                        text = if (settings.isMuted) "语音已静音" else "语音就绪",
                        dotColor = if (settings.isMuted) SignalRed else SignalGreen,
                    )
                }
            }
        }
    }

    val routePreviewDeck: @Composable () -> Unit = {
        if (!careMode) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnimatedVisibility(visible = showCarPreviewFrame) {
                    CarHeadUnitPreviewFrame(
                        route = selectedRoute,
                        isDarkTheme = isDarkTheme,
                        onLaunchAutoplay = { onStartNav(selectedRoute) },
                        vehicleIconStyle = settings.vehicleIconStyle,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (settings.showRoutePreviewCards && routes.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(routes, key = { it.id }) { route ->
                            RoutePreviewCard(
                                route = route,
                                selected = route.id == selectedRoute.id,
                                onClick = { onSelectRoute(route) },
                            )
                        }
                    }
                }
            }
        }
    }

    val mapPickHintBanner: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = mapPickTarget != MapPickTarget.NONE && !showSuggestions,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val isOriginMode = mapPickTarget == MapPickTarget.ORIGIN
            val accent = if (isOriginMode) NavPrimaryBlue else SignalRed
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_pick_hint_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(accent.copy(alpha = 0.12f))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(if (careMode) 22.dp else 18.dp),
                    )
                    Text(
                        text = if (isOriginMode) {
                            "点击地图任意位置设为自定义出发点"
                        } else {
                            "点击地图任意位置即可自动填充目的地"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onSetMapPickTarget(MapPickTarget.NONE) },
                        modifier = Modifier.testTag("cancel_map_pick_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "退出地图选点",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    val suggestionsDropdownContent: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = showSuggestions,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            DestinationSuggestionsPanel(
                searchQuery = searchQuery,
                places = filteredSavedPlaces,
                onSelectPlace = { place ->
                    onShowSuggestionsChange(false)
                    onSetMapPickTarget(MapPickTarget.NONE)
                    focusManager.clearFocus()
                    onPlanDestination(place.name)
                },
                onSearchRawQuery = { raw ->
                    onShowSuggestionsChange(false)
                    onSetMapPickTarget(MapPickTarget.NONE)
                    focusManager.clearFocus()
                    onPlanDestination(raw)
                },
                onTogglePin = onTogglePinSavedPlace,
                onRemovePlace = onRemoveSavedPlace,
                onClearHistory = onClearHistoryPlaces,
                onDismiss = {
                    onShowSuggestionsChange(false)
                    focusManager.clearFocus()
                },
                remoteSuggestions = placeSuggestions,
                isSearchingSuggestions = isSearchingSuggestions,
                onSelectRemoteSuggestion = { suggestion ->
                    onShowSuggestionsChange(false)
                    onSetMapPickTarget(MapPickTarget.NONE)
                    focusManager.clearFocus()
                    onSelectPlaceSuggestion(suggestion)
                },
                onPickFromMap = {
                    onShowSuggestionsChange(false)
                    focusManager.clearFocus()
                    onSetMapPickTarget(MapPickTarget.DESTINATION)
                },
                careMode = careMode,
            )
        }
    }

    var compassOffset by remember { mutableStateOf<Offset?>(null) }
    var settingsOffset by remember { mutableStateOf<Offset?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        val containerWidthPx = constraints.maxWidth.toFloat()
        val containerHeightPx = constraints.maxHeight.toFloat()
        val floatButtonSizePx = with(density) { (if (careMode) 56.dp else 48.dp).toPx() }
        val edgeMarginPx = with(density) { 14.dp.toPx() }
        val bottomInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat() + edgeMarginPx
        val minButtonX = edgeMarginPx
        val maxButtonX = (containerWidthPx - floatButtonSizePx - edgeMarginPx).coerceAtLeast(minButtonX)
        val minButtonY = edgeMarginPx
        val maxButtonY = (containerHeightPx - floatButtonSizePx - bottomInsetPx).coerceAtLeast(minButtonY)

        val rightAnchorYCenter = containerHeightPx * (if (isAddressBarAtBottom) 0.44f else 0.50f)
        val stackGapPx = with(density) { 12.dp.toPx() }
        val defaultCompassPos = Offset(
            x = maxButtonX,
            y = (rightAnchorYCenter - floatButtonSizePx - stackGapPx / 2f).coerceIn(minButtonY, maxButtonY),
        )
        val defaultSettingsPos = Offset(
            x = maxButtonX,
            y = (rightAnchorYCenter + stackGapPx / 2f).coerceIn(minButtonY, maxButtonY),
        )

        val currentCompassPos = (compassOffset ?: defaultCompassPos).let { p ->
            Offset(p.x.coerceIn(minButtonX, maxButtonX), p.y.coerceIn(minButtonY, maxButtonY))
        }
        val currentSettingsPos = (settingsOffset ?: defaultSettingsPos).let { p ->
            Offset(p.x.coerceIn(minButtonX, maxButtonX), p.y.coerceIn(minButtonY, maxButtonY))
        }
        // TOP DOCKED REGION
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!isAddressBarAtBottom) {
                // Address Planner + Dropdown Recommendations + Attached Start Nav CTA at TOP
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    plannerCardContent()
                    mapPickHintBanner()
                    suggestionsDropdownContent()
                    if (!showSuggestions) {
                        quickChipsAndStatusContent()
                        if (!isImeVisible) {
                            statusBadgesRow()
                        }
                    }
                }
            } else if (!isImeVisible && !showSuggestions) {
                // When Address Bar is docked at BOTTOM, show compact status + route deck at TOP (hidden during typing/suggestions)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    statusBadgesRow()
                }
                routePreviewDeck()
            }
        }

        // BOTTOM DOCKED REGION — automatically lifts above IME keyboard height via WindowInsets.ime
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isAddressBarAtBottom) {
                // Address Planner + Upward Pop-out Recommendations at BOTTOM (lifts seamlessly above IME keyboard!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isImeVisible && !showSuggestions && parkingSpot != null) {
                        ParkingSpotCard(
                            spot = parkingSpot,
                            userLocation = userLocation,
                            careMode = careMode,
                            onFocusParking = onFocusParking,
                            onNavigateToParking = onNavigateToParking,
                            onEditNote = onUpdateParkingNote,
                            onClearParking = onClearParkingSpot,
                            isRefiningLocation = isRefiningParkingLocation,
                            onRefineParkingLocation = onRefineParkingLocation,
                        )
                    }
                    suggestionsDropdownContent()
                    mapPickHintBanner()
                    if (!showSuggestions) {
                        quickChipsAndStatusContent()
                    }
                    plannerCardContent()
                }
            } else if (!isImeVisible && !showSuggestions) {
                // When Address Bar is docked at TOP, show Parking Card (if saved) + route deck at BOTTOM
                if (parkingSpot != null) {
                    ParkingSpotCard(
                        spot = parkingSpot,
                        userLocation = userLocation,
                        careMode = careMode,
                        onFocusParking = onFocusParking,
                        onNavigateToParking = onNavigateToParking,
                        onEditNote = onUpdateParkingNote,
                        onClearParking = onClearParkingSpot,
                        isRefiningLocation = isRefiningParkingLocation,
                        onRefineParkingLocation = onRefineParkingLocation,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                routePreviewDeck()
            }
        }

        // Right-side minimalist circular white Compass button (tap to reset North-Up, drag to move freely)
        AnimatedVisibility(
            visible = settings.showMapCompass && !isImeVisible && !showSuggestions && !isQuickMenuExpanded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(45f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                MapCompassBadge(
                    isNorthUpMode = isNorthUpMode,
                    onToggleCompass = onToggleCompass,
                    careMode = careMode,
                    fallbackBearingDegrees = liveHeadingDegrees,
                    onDragDelta = { delta ->
                        val base = compassOffset ?: currentCompassPos
                        compassOffset = Offset(
                            x = (base.x + delta.x).coerceIn(minButtonX, maxButtonX),
                            y = (base.y + delta.y).coerceIn(minButtonY, maxButtonY),
                        )
                    },
                    modifier = Modifier.offset {
                        IntOffset(
                            currentCompassPos.x.roundToInt(),
                            currentCompassPos.y.roundToInt(),
                        )
                    },
                )
            }
        }

        // Anti-mistouch backdrop scrim when the umbrella quick menu is expanded:
        // blocks taps on map / address bar / cards underneath and cleanly closes the menu.
        AnimatedVisibility(
            visible = isQuickMenuExpanded && !isImeVisible && !showSuggestions,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(49f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        isQuickMenuExpanded = false
                    }
                    .testTag("quick_menu_backdrop_scrim"),
            )
        }

        // Topmost Draggable Circular Settings Button + Smart Umbrella Fan (always rendered above all cards & bars)
        AnimatedVisibility(
            visible = !isImeVisible && !showSuggestions,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(50f),
        ) {
            CollapsibleRightMapControls(
                expanded = isQuickMenuExpanded,
                onToggleExpanded = { isQuickMenuExpanded = !isQuickMenuExpanded },
                showCarPreviewFrame = showCarPreviewFrame,
                isMuted = settings.isMuted,
                onToggleCarPreviewFrame = onToggleCarPreviewFrame,
                onToggleMute = onToggleMute,
                onMarkParkingClick = onMarkParkingHere,
                onLocateClick = onLocateClick,
                anchorX = currentSettingsPos.x,
                anchorY = currentSettingsPos.y,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                onDragStart = {
                    if (isQuickMenuExpanded) {
                        isQuickMenuExpanded = false
                    }
                },
                onDragDelta = { delta ->
                    val base = settingsOffset ?: currentSettingsPos
                    settingsOffset = Offset(
                        x = (base.x + delta.x).coerceIn(minButtonX, maxButtonX),
                        y = (base.y + delta.y).coerceIn(minButtonY, maxButtonY),
                    )
                },
                hasParkingSpot = parkingSpot != null,
                careMode = careMode,
            )
        }
    }
}

@Composable
private fun ActiveNavigationHud(
    nav: ActiveNavState,
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    isDarkTheme: Boolean,
    onTogglePlayPause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleMute: () -> Unit,
    onExitNav: () -> Unit,
    onToggleNavMode: () -> Unit = {},
    isNorthUpMode: Boolean = false,
    onToggleCompass: (Float) -> Unit = {},
) {
    val bannerBg = if (isDarkTheme) HudBannerBgDark else HudBannerBgLight
    val careMode = settings.enableCareMode
    val density = LocalDensity.current
    var navCompassOffset by remember { mutableStateOf<Offset?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val navContainerW = constraints.maxWidth.toFloat()
        val navContainerH = constraints.maxHeight.toFloat()
        val navBtnSizePx = with(density) { (if (careMode) 56.dp else 48.dp).toPx() }
        val navEdgeMarginPx = with(density) { 14.dp.toPx() }
        val navTopInsetPx = WindowInsets.statusBars.getTop(density).toFloat() + navEdgeMarginPx
        val navBottomInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat() + navEdgeMarginPx
        val navMinX = navEdgeMarginPx
        val navMaxX = (navContainerW - navBtnSizePx - navEdgeMarginPx).coerceAtLeast(navMinX)
        val navMinY = navTopInsetPx
        val navMaxY = (navContainerH - navBtnSizePx - navBottomInsetPx).coerceAtLeast(navMinY)
        val defaultNavCompassPos = Offset(
            x = navMaxX,
            y = (navContainerH * 0.48f).coerceIn(navMinY, navMaxY),
        )
        val currentNavCompassPos = (navCompassOffset ?: defaultNavCompassPos).let { p ->
            Offset(p.x.coerceIn(navMinX, navMaxX), p.y.coerceIn(navMinY, navMaxY))
        }
        // TOP: Maneuver Banner + Lane Guidance Bar + Subtitle Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 10.dp,
                color = bannerBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = if (careMode) 18.dp else 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (careMode) 70.dp else 58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            TurnArrowIcon(
                                turnType = nav.currentStep.turnType,
                                size = if (careMode) 48.dp else 40.dp,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (nav.arrived) "到达" else "${nav.distanceToNextManeuverMeters}",
                                    style = TabularNumericStyle.copy(fontSize = if (careMode) 42.sp else 34.sp),
                                    color = Color.White,
                                )
                                if (!nav.arrived) {
                                    Text(
                                        text = "米",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(bottom = 5.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = nav.currentStep.turnType.label,
                                    style = if (careMode) {
                                        MaterialTheme.typography.titleLarge
                                    } else {
                                        MaterialTheme.typography.titleMedium
                                    },
                                    color = Color(0xFF6EE7B7),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 5.dp),
                                )
                            }
                            Text(
                                text = "进入 ${nav.currentStep.nextRoadName}",
                                style = if (careMode) {
                                    MaterialTheme.typography.titleMedium
                                } else {
                                    MaterialTheme.typography.titleSmall
                                },
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Mode Badge: Live GPS vs Rerouting vs Simulation (tap to toggle)
                        if (!careMode || nav.isOffRouteRerouting) {
                            val isLive = nav.navMode == NavMode.LIVE_GPS
                            val badgeColor = when {
                                nav.isOffRouteRerouting -> SignalAmber
                                isLive -> SignalGreen
                                else -> SignalAmber
                            }
                            val badgeText = when {
                                nav.isOffRouteRerouting -> "重算中"
                                isLive -> "实景 GPS"
                                else -> "模拟"
                            }
                            val badgeTextColor = when {
                                nav.isOffRouteRerouting -> Color(0xFFFDE68A)
                                isLive -> Color(0xFF86EFAC)
                                else -> Color(0xFFFDE68A)
                            }
                            Surface(
                                color = badgeColor.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        1.dp,
                                        badgeColor.copy(alpha = 0.65f),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable { onToggleNavMode() }
                                    .testTag("nav_mode_badge"),
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = badgeTextColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Amap-style Lane Diagram Strip
                    nav.currentStep.laneGuidance?.let { guidance ->
                        LaneGuidanceBar(guidance = guidance)
                    }
                }
            }

            // Floating Traffic Light Countdown + Camera Alert Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                nav.upcomingTrafficLight?.let { light ->
                    TrafficLightCountdownCard(
                        light = light,
                        distanceMeters = nav.distanceToTrafficLightMeters,
                    )
                }

                nav.activeCameraAlert?.let { cam ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalAmber,
                        shadowElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "电子眼提醒",
                                tint = Color(0xFF1E293B),
                                modifier = Modifier.size(16.dp),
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

            // Live Voice Subtitle Bar
            VoiceSubtitleBanner(
                visible = true,
                subtitle = ttsStatus.currentSubtitle,
                category = ttsStatus.currentCategory,
                isSpeaking = ttsStatus.isSpeaking,
            )
        }

        // Right-side minimalist circular white Compass button in Active Navigation (freely draggable, North-Up <-> Heading-Up)
        if (settings.showMapCompass) {
            MapCompassBadge(
                isNorthUpMode = isNorthUpMode,
                onToggleCompass = onToggleCompass,
                careMode = careMode,
                fallbackBearingDegrees = nav.bearingDegrees,
                onDragDelta = { delta ->
                    val base = navCompassOffset ?: currentNavCompassPos
                    navCompassOffset = Offset(
                        x = (base.x + delta.x).coerceIn(navMinX, navMaxX),
                        y = (base.y + delta.y).coerceIn(navMinY, navMaxY),
                    )
                },
                modifier = Modifier
                    .zIndex(45f)
                    .offset {
                        IntOffset(
                            currentNavCompassPos.x.roundToInt(),
                            currentNavCompassPos.y.roundToInt(),
                        )
                    },
            )
        }

        // BOTTOM: Speedometer, Demo Controls, Trip Summary Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                // Speed Limit + Live Speedometer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Red-ring speed limit sign
                    Box(
                        modifier = Modifier
                            .size(if (careMode) 58.dp else 48.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(4.dp, SignalRed, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${nav.activeCameraAlert?.speedLimitKmh ?: nav.currentStep.speedLimitKmh}",
                            style = TabularNumericStyle.copy(fontSize = if (careMode) 22.sp else 18.sp),
                            color = Color(0xFF0F172A),
                        )
                    }
                    // Speed badge
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xE60F172A),
                        shadowElevation = 6.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = if (careMode) 16.dp else 12.dp,
                                vertical = if (careMode) 8.dp else 6.dp,
                            ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "${nav.currentSpeedKmh}",
                                style = TabularNumericStyle.copy(fontSize = if (careMode) 28.sp else 22.sp),
                                color = if (nav.isWaitingAtRedLight) SignalRed else Color.White,
                            )
                            Text(
                                text = if (nav.isWaitingAtRedLight) "等待红灯" else "km/h",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    }
                }

                // Right-side controls: playback tools in Simulation mode, or quick switch button in Live GPS
                if (nav.navMode == NavMode.SIMULATION) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier.testTag("sim_play_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (nav.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.content_desc_play_pause),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(if (careMode) 28.dp else 24.dp),
                                )
                            }
                            if (!careMode) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onCycleSpeed() }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("sim_speed_button"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FastForward,
                                            contentDescription = "倍速",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${nav.playbackSpeed}x",
                                            style = TabularNumericStyle.copy(fontSize = 13.sp),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onSkipNext,
                                    modifier = Modifier.testTag("sim_next_intersection_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.content_desc_next_event),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                } else if (!careMode) {
                    Surface(
                        onClick = onToggleNavMode,
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("switch_to_sim_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "切换模拟预览",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "模拟预览",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Bottom ETA & Exit Strip
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = if (careMode) 14.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (nav.arrived) "已到达" else "剩余 ${nav.remainingMinutes} 分钟",
                                style = if (careMode) {
                                    MaterialTheme.typography.titleLarge
                                } else {
                                    MaterialTheme.typography.titleMedium
                                },
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${String.format("%.1f", nav.remainingDistanceKm)} 公里",
                                style = if (careMode) {
                                    MaterialTheme.typography.titleSmall
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!careMode) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Traffic,
                                    contentDescription = null,
                                    tint = SignalGreen,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "前方剩余 ${nav.remainingLightsCount} 个红绿灯 · ${nav.route.destName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(
                            onClick = onToggleMute,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (settings.isMuted) {
                                    SignalRed.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                            ),
                            modifier = Modifier.testTag("nav_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (settings.isMuted) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = stringResource(R.string.content_desc_voice),
                                tint = if (settings.isMuted) SignalRed else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(if (careMode) 26.dp else 22.dp),
                            )
                        }

                        Button(
                            onClick = onExitNav,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalRed,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(
                                horizontal = if (careMode) 20.dp else 16.dp,
                                vertical = if (careMode) 12.dp else 10.dp,
                            ),
                            modifier = Modifier
                                .heightIn(min = if (careMode) 54.dp else 48.dp)
                                .testTag("exit_nav_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.exit_nav),
                                style = if (careMode) {
                                    MaterialTheme.typography.titleSmall
                                } else {
                                    MaterialTheme.typography.labelLarge
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutePreviewCard(
    route: DemoRoute,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 6.dp else 3.dp,
        modifier = Modifier
            .width(244.dp)
            .testTag("route_card_${route.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = route.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = route.congestionTag,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${route.durationMinutes}分钟 · ${String.format("%.1f", route.distanceKm)}km",
                    style = TabularNumericStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${route.trafficLightCount}红绿灯",
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalRed,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${route.laneChangeCount}次变道",
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalGreen,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun StatusBadgeChip(
    text: String,
    dotColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun QuickMapActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    onClick: () -> Unit,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 5.dp,
        modifier = Modifier
            .size(48.dp)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
