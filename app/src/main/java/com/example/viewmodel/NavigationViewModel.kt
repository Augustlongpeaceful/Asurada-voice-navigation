package com.example.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DemoRoutesCatalog
import com.example.data.PlaceSuggestion
import com.example.data.ResolvedPlace
import com.example.data.RoutePlanResult
import com.example.data.RoutePlannerService
import com.example.data.VoiceSettingsRepository
import com.example.model.ActiveNavState
import com.example.model.AppTab
import com.example.model.BroadcastDensity
import com.example.model.CameraAlert
import com.example.model.DemoRoute
import com.example.model.DetectedLightState
import com.example.model.DetectedRoadSign
import com.example.model.GeoPoint
import com.example.model.LightDetectionResult
import com.example.model.MapStyleOption
import com.example.model.NavMode
import com.example.model.NavStep
import com.example.model.ParkingMarkSource
import com.example.model.ParkingSpot
import com.example.model.RoadSignKind
import com.example.model.SavedPlace
import com.example.model.ThemeMode
import com.example.model.TrafficLightNode
import com.example.model.TrafficLightPhase
import com.example.model.TtsStatus
import com.example.model.TurnType
import com.example.model.VehicleIconStyle
import com.example.model.VisionState
import com.example.model.VoiceCategory
import com.example.model.VoiceLogEntry
import com.example.model.VoicePack
import com.example.model.VoicePersona
import com.example.model.VoicePriority
import com.example.model.VoiceSettings
import com.example.tts.VoiceNavigationEngine
import com.example.tts.VoicePromptFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NavigationViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = VoiceSettingsRepository(application)
    private val voiceEngine = VoiceNavigationEngine(application)

    val routes: List<DemoRoute> = DemoRoutesCatalog.allRoutes

    val settings: StateFlow<VoiceSettings> = settingsRepo.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VoiceSettings(),
        )

    val savedPlaces: StateFlow<List<SavedPlace>> = settingsRepo.savedPlacesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VoiceSettingsRepository.DEFAULT_FREQUENT_PLACES,
        )

    val parkingSpot: StateFlow<ParkingSpot?> = settingsRepo.parkingSpotFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val ttsStatus: StateFlow<TtsStatus> = voiceEngine.status
    val voiceLogs: StateFlow<List<VoiceLogEntry>> = voiceEngine.logs

    private val _selectedTab = MutableStateFlow(AppTab.MAP)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _settingsSubPage = MutableStateFlow(SettingsSubPage.MAIN)
    val settingsSubPage: StateFlow<SettingsSubPage> = _settingsSubPage.asStateFlow()

    private val _selectedRoute = MutableStateFlow(routes.first())
    val selectedRoute: StateFlow<DemoRoute> = _selectedRoute.asStateFlow()

    private val _plannedRoute = MutableStateFlow<DemoRoute?>(null)
    val plannedRoute: StateFlow<DemoRoute?> = _plannedRoute.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Origin defaults to the live real-time location reported by the map / GPS,
    // and can be customized at any time via address entry or tapping on the map.
    private val _userLocation = MutableStateFlow<GeoPoint?>(null)
    val userLocation: StateFlow<GeoPoint?> = _userLocation.asStateFlow()

    private val _userLocationLabel = MutableStateFlow("正在获取地图实时位置...")
    val userLocationLabel: StateFlow<String> = _userLocationLabel.asStateFlow()

    private val _isOriginCalibrated = MutableStateFlow(false)
    val isOriginCalibrated: StateFlow<Boolean> = _isOriginCalibrated.asStateFlow()

    private val _isLocating = MutableStateFlow(true)
    val isLocating: StateFlow<Boolean> = _isLocating.asStateFlow()

    private val _mapPickTarget = MutableStateFlow(MapPickTarget.NONE)
    val mapPickTarget: StateFlow<MapPickTarget> = _mapPickTarget.asStateFlow()

    private val _pickedDestination = MutableStateFlow<ResolvedPlace?>(null)
    val pickedDestination: StateFlow<ResolvedPlace?> = _pickedDestination.asStateFlow()

    private val _placeSuggestions = MutableStateFlow<List<PlaceSuggestion>>(emptyList())
    val placeSuggestions: StateFlow<List<PlaceSuggestion>> = _placeSuggestions.asStateFlow()

    private val _isSearchingSuggestions = MutableStateFlow(false)
    val isSearchingSuggestions: StateFlow<Boolean> = _isSearchingSuggestions.asStateFlow()

    private val _liveHeadingDegrees = MutableStateFlow<Float?>(null)
    val liveHeadingDegrees: StateFlow<Float?> = _liveHeadingDegrees.asStateFlow()

    private var searchSuggestionsJob: Job? = null
    private var lastReverseGeocodedPoint: GeoPoint? = null
    private var lastRawGpsLocation: GeoPoint? = null
    private var lastRawGpsAccuracyMeters: Float? = null
    private var lastRawGpsSpeedKmh: Int = 0
    private var lastRawGpsBearing: Float? = null
    private var lastGoodAccuracyMeters: Float = Float.MAX_VALUE
    private var lastGoodLocationMs: Long = 0L
    private var consecutiveOffRouteCount: Int = 0
    private var lastRerouteMs: Long = 0L
    private var lastNavBroadcastMs: Long = 0L

    // Auto-parking motion detector state (driving -> stationary dwell detection)
    private var drivingDetectedSinceMs: Long = 0L
    private var wasDrivingRecently: Boolean = false
    private var stationaryAnchorPoint: GeoPoint? = null
    private var stationarySinceMs: Long = 0L
    private var lastAutoParkEpochMs: Long = 0L
    private var navStartPosition: GeoPoint? = null

    private val _isRefiningParkingLocation = MutableStateFlow(false)
    val isRefiningParkingLocation: StateFlow<Boolean> = _isRefiningParkingLocation.asStateFlow()

    private val _isPlanningRoute = MutableStateFlow(false)
    val isPlanningRoute: StateFlow<Boolean> = _isPlanningRoute.asStateFlow()

    private val _routePlanStatus = MutableStateFlow<String?>(null)
    val routePlanStatus: StateFlow<String?> = _routePlanStatus.asStateFlow()

    private val _routePlanIsError = MutableStateFlow(false)
    val routePlanIsError: StateFlow<Boolean> = _routePlanIsError.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private val _activeNav = MutableStateFlow<ActiveNavState?>(null)
    val activeNav: StateFlow<ActiveNavState?> = _activeNav.asStateFlow()

    private val _showCarPreviewFrame = MutableStateFlow(false)
    val showCarPreviewFrame: StateFlow<Boolean> = _showCarPreviewFrame.asStateFlow()

    private val _isAddressBarAtBottom = MutableStateFlow(false)
    val isAddressBarAtBottom: StateFlow<Boolean> = _isAddressBarAtBottom.asStateFlow()

    private val _visionState = MutableStateFlow(VisionState())
    val visionState: StateFlow<VisionState> = _visionState.asStateFlow()

    private var lastCameraLightSpoken: DetectedLightState = DetectedLightState.UNKNOWN
    private var lastCameraLightSpokenMs: Long = 0L
    private var lastSignSpokenKey: String = ""
    private var lastSignSpokenMs: Long = 0L

    private var simulationJob: Job? = null
    private var simClockSeconds: Float = 0f
    private val triggeredKeys = mutableSetOf<String>()
    private val previousLightPhases = mutableMapOf<String, TrafficLightPhase>()
    private var lastLightWarnSecond = mutableMapOf<String, Int>()

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
        if (tab != AppTab.SETTINGS) {
            _settingsSubPage.value = SettingsSubPage.MAIN
        }
    }

    fun openSettingsSubPage(page: SettingsSubPage) {
        _selectedTab.value = AppTab.SETTINGS
        _settingsSubPage.value = page
    }

    fun selectRoute(route: DemoRoute) {
        _selectedRoute.value = route
    }

    fun setMapPickTarget(target: MapPickTarget) {
        _mapPickTarget.value = target
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (_pickedDestination.value?.displayName != query) {
            _pickedDestination.value = null
        }
        val trimmed = query.trim()
        searchSuggestionsJob?.cancel()
        if (trimmed.length < 2) {
            _placeSuggestions.value = emptyList()
            _isSearchingSuggestions.value = false
            return
        }
        _isSearchingSuggestions.value = true
        val bias = _userLocation.value ?: lastRawGpsLocation
        searchSuggestionsJob = viewModelScope.launch {
            delay(260L)
            val hits = RoutePlannerService.searchPlaceSuggestions(trimmed, bias)
            if (_searchQuery.value.trim() == trimmed) {
                _placeSuggestions.value = hits
                _isSearchingSuggestions.value = false
            }
        }
    }

    /** Handles selecting a live autocomplete POI suggestion (e.g., nearby UPS drop-off). */
    fun selectPlaceSuggestion(suggestion: PlaceSuggestion) {
        searchSuggestionsJob?.cancel()
        _placeSuggestions.value = emptyList()
        _isSearchingSuggestions.value = false
        _mapPickTarget.value = MapPickTarget.NONE
        _searchQuery.value = suggestion.name

        val directPoint = suggestion.point
        if (directPoint != null) {
            _pickedDestination.value = ResolvedPlace(displayName = suggestion.name, point = directPoint)
            planRouteToDestination(suggestion.name)
            return
        }

        val googleId = suggestion.googlePlaceId
        if (!googleId.isNullOrBlank()) {
            viewModelScope.launch {
                _isPlanningRoute.value = true
                _routePlanIsError.value = false
                _routePlanStatus.value = "正在定位「${suggestion.name}」并规划路线..."
                val resolved = RoutePlannerService.resolveGooglePlaceDetails(googleId, suggestion.name)
                if (resolved != null) {
                    _pickedDestination.value = resolved
                    _searchQuery.value = resolved.displayName
                    planRouteToDestination(resolved.displayName)
                } else {
                    _isPlanningRoute.value = false
                    planRouteToDestination("${suggestion.name}, ${suggestion.address}")
                }
            }
        } else {
            planRouteToDestination("${suggestion.name}, ${suggestion.address}")
        }
    }

    fun updateLocationPermission(granted: Boolean, isPrecise: Boolean = granted) {
        _hasLocationPermission.value = granted
        if (!granted && _userLocation.value == null && !_isOriginCalibrated.value) {
            _isLocating.value = false
            _userLocationLabel.value = "未授权定位，请点击定位或自定义出发点"
        } else if (granted && !isPrecise && !_isOriginCalibrated.value) {
            _routePlanIsError.value = false
            _routePlanStatus.value = "当前仅开启「大致位置」，可能偏差1~3公里，建议在系统权限中开启「精确位置」"
        }
    }

    fun setLocating(locating: Boolean) {
        if (_isOriginCalibrated.value) return
        _isLocating.value = locating
        if (locating && _userLocation.value == null) {
            _userLocationLabel.value = "正在获取高精度实时位置..."
        }
    }

    fun onLocationFailed(reason: String) {
        _isLocating.value = false
        if (_userLocation.value == null && !_isOriginCalibrated.value) {
            _userLocationLabel.value = reason
        }
    }

    fun updateUserLocation(
        point: GeoPoint,
        accuracyMeters: Float? = null,
        speedMps: Float? = null,
        bearingDegrees: Float? = null,
    ) {
        val nowMs = SystemClock.elapsedRealtime()
        val acc = accuracyMeters ?: 25f
        // Reject sudden low-accuracy cell/IP jumps if we recently had a crisp GPS/Wi-Fi lock
        val hasRecentAccurateLock = lastRawGpsLocation != null &&
            lastGoodAccuracyMeters <= 40f &&
            (nowMs - lastGoodLocationMs) < 20_000L
        if (hasRecentAccurateLock && acc > 120f) {
            return
        }
        if (acc <= lastGoodAccuracyMeters || (nowMs - lastGoodLocationMs) >= 15_000L) {
            lastGoodAccuracyMeters = acc
            lastGoodLocationMs = nowMs
        }
        lastRawGpsLocation = point
        lastRawGpsAccuracyMeters = accuracyMeters
        speedMps?.let { lastRawGpsSpeedKmh = (it * 3.6f).toInt().coerceIn(0, 220) }
        if (bearingDegrees != null && (speedMps == null || speedMps >= 1.2f)) {
            lastRawGpsBearing = bearingDegrees
            _liveHeadingDegrees.value = bearingDegrees
        }

        // Silently tighten a recently marked parking spot into <= 20m accuracy as GNSS converges
        val existingSpot = parkingSpot.value
        if (existingSpot != null && accuracyMeters != null && accuracyMeters <= 20f) {
            val ageMs = System.currentTimeMillis() - existingSpot.timestampEpochMs
            val existingAcc = existingSpot.accuracyMeters ?: Float.MAX_VALUE
            val distFromSpot = DemoRoutesCatalog.haversineMeters(existingSpot.position, point)
            if (ageMs in 0..15_000L && existingAcc > 20f && accuracyMeters < existingAcc && distFromSpot <= 35.0) {
                viewModelScope.launch {
                    settingsRepo.saveParkingSpot(
                        existingSpot.copy(
                            position = point,
                            accuracyMeters = accuracyMeters,
                        )
                    )
                }
            }
        }

        // Feed live GPS straight into active real-world navigation when running in LIVE_GPS mode
        if (_activeNav.value?.navMode == NavMode.LIVE_GPS) {
            handleLiveGpsNavigationTick(point, speedMps, bearingDegrees)
        }

        // Automatically detect driving -> parked transition from live GPS motion
        evaluateAutoParkingFromMotion(point, speedMps, nowMs)

        // Keep the user's manually chosen custom origin locked until they choose "使用实时位置"
        if (_isOriginCalibrated.value) {
            _isLocating.value = false
            return
        }
        applyLiveGpsPoint(point)
    }

    private fun applyLiveGpsPoint(point: GeoPoint) {
        _userLocation.value = point
        _isLocating.value = false
        if (_routePlanIsError.value && _routePlanStatus.value?.contains("当前位置") == true) {
            _routePlanStatus.value = null
            _routePlanIsError.value = false
        }
        val coordFallback = String.format(java.util.Locale.US, "%.4f, %.4f", point.lat, point.lng)
        if (_userLocationLabel.value.startsWith("正在") || _userLocationLabel.value.startsWith("未")) {
            _userLocationLabel.value = "我的位置 ($coordFallback)"
        }

        val prev = lastReverseGeocodedPoint
        val shouldReverseGeocode = if (prev == null) {
            true
        } else {
            val out = FloatArray(1)
            android.location.Location.distanceBetween(prev.lat, prev.lng, point.lat, point.lng, out)
            out[0] >= 35f
        }

        if (shouldReverseGeocode) {
            lastReverseGeocodedPoint = point
            viewModelScope.launch {
                val resolved = RoutePlannerService.reverseGeocode(getApplication(), point)
                if (!_isOriginCalibrated.value) {
                    _userLocationLabel.value = "我的位置 · $resolved"
                }
            }
        }
    }

    /** Sets a custom starting point by entering a street address or landmark. */
    fun calibrateOriginByAddress(rawAddress: String) {
        val trimmed = rawAddress.trim()
        if (trimmed.isBlank()) {
            _routePlanIsError.value = true
            _routePlanStatus.value = "请输入自定义出发点地址"
            return
        }
        viewModelScope.launch {
            _isLocating.value = true
            _routePlanIsError.value = false
            _routePlanStatus.value = "正在设置出发点为「$trimmed」..."
            val resolved = RoutePlannerService.geocodeDestination(getApplication(), trimmed)
            _isLocating.value = false
            if (resolved == null) {
                _routePlanIsError.value = true
                _routePlanStatus.value = "未找到出发点「$trimmed」，请补充城市名后重试"
                return@launch
            }
            val friendlyName = if (trimmed.lowercase(java.util.Locale.ROOT).contains("ruiterstede 12")) {
                DEFAULT_CALIBRATED_LABEL
            } else {
                resolved.displayName
            }
            _isOriginCalibrated.value = true
            _mapPickTarget.value = MapPickTarget.NONE
            _userLocation.value = resolved.point
            lastReverseGeocodedPoint = resolved.point
            _userLocationLabel.value = friendlyName
            _routePlanIsError.value = false
            _routePlanStatus.value = "已设置自定义出发点：$friendlyName"
            voiceEngine.speak(
                text = "出发点已设置为$friendlyName。",
                settings = settings.value,
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.NORMAL,
            )
        }
    }

    /** Sets a custom starting point directly from a tapped or long-pressed map point/POI. */
    fun calibrateOriginByPoint(point: GeoPoint, poiName: String? = null) {
        _isOriginCalibrated.value = true
        _mapPickTarget.value = MapPickTarget.NONE
        _userLocation.value = point
        lastReverseGeocodedPoint = point
        _isLocating.value = false
        val cleanPoi = poiName?.trim()?.takeIf { it.isNotBlank() }
        if (cleanPoi != null) {
            _userLocationLabel.value = cleanPoi
            _routePlanIsError.value = false
            _routePlanStatus.value = "已设置自定义出发点：$cleanPoi"
            return
        }
        val coordText = String.format(java.util.Locale.US, "%.4f, %.4f", point.lat, point.lng)
        _userLocationLabel.value = "自定义起点 ($coordText)"
        _routePlanIsError.value = false
        _routePlanStatus.value = "已选取地图出发点，正在解析地址..."
        viewModelScope.launch {
            val resolved = RoutePlannerService.reverseGeocode(getApplication(), point)
            if (_isOriginCalibrated.value && _userLocation.value == point) {
                _userLocationLabel.value = resolved
                _routePlanStatus.value = "已设置自定义出发点：$resolved"
            }
        }
    }

    /**
     * Handles single taps on the map (or Google Maps POIs) when the user is picking either
     * a custom origin or a destination (triggered automatically after tapping the destination bar).
     */
    fun onMapTapPicked(point: GeoPoint, poiName: String? = null) {
        when (_mapPickTarget.value) {
            MapPickTarget.ORIGIN -> {
                calibrateOriginByPoint(point, poiName)
            }
            MapPickTarget.DESTINATION -> {
                fillDestinationFromMapPoint(point, poiName)
            }
            MapPickTarget.NONE -> Unit
        }
    }

    /** Auto-fills the destination address bar from a tapped point or POI on the map. */
    fun fillDestinationFromMapPoint(point: GeoPoint, poiName: String? = null) {
        _mapPickTarget.value = MapPickTarget.NONE
        val cleanPoi = poiName?.trim()?.takeIf { it.isNotBlank() }
        if (cleanPoi != null) {
            _pickedDestination.value = ResolvedPlace(displayName = cleanPoi, point = point)
            _searchQuery.value = cleanPoi
            _routePlanIsError.value = false
            _routePlanStatus.value = "已填入目的地：$cleanPoi，点击「开始导航」即可出发"
            return
        }
        val coordFallback = String.format(java.util.Locale.US, "%.4f, %.4f", point.lat, point.lng)
        _pickedDestination.value = ResolvedPlace(displayName = coordFallback, point = point)
        _searchQuery.value = "正在解析地图位置..."
        _routePlanIsError.value = false
        _routePlanStatus.value = "正在获取地图点击位置的地址..."
        viewModelScope.launch {
            val resolvedName = RoutePlannerService.reverseGeocode(getApplication(), point)
            if (_pickedDestination.value?.point == point) {
                _pickedDestination.value = ResolvedPlace(displayName = resolvedName, point = point)
                _searchQuery.value = resolvedName
                _routePlanStatus.value = "已填入目的地：$resolvedName，点击「开始导航」即可出发"
            }
        }
    }

    /** Restores live GPS tracking from Google Play Services FusedLocationProviderClient / Map. */
    fun restoreLiveGpsOrigin() {
        _isOriginCalibrated.value = false
        _mapPickTarget.value = MapPickTarget.NONE
        lastReverseGeocodedPoint = null
        val cachedGps = lastRawGpsLocation
        if (cachedGps != null) {
            _userLocationLabel.value = "正在同步地图实时位置..."
            applyLiveGpsPoint(cachedGps)
            _routePlanIsError.value = false
            _routePlanStatus.value = "已切换回地图实时位置作为出发点"
        } else {
            _userLocation.value = null
            _userLocationLabel.value = "正在获取地图实时位置..."
            _isLocating.value = true
            _routePlanIsError.value = false
            _routePlanStatus.value = "正在获取地图实时位置..."
        }
    }

    fun clearRoutePlanStatus() {
        _routePlanStatus.value = null
        _routePlanIsError.value = false
    }

    /**
     * Geocodes the user's entered destination (or uses the exact map-tapped coordinate)
     * and plans a real driving route from the active origin (live GPS or custom origin).
     */
    fun planRouteToDestination(
        queryOverride: String? = null,
        autoStartNav: Boolean = false,
    ) {
        _mapPickTarget.value = MapPickTarget.NONE
        val raw = (queryOverride ?: _searchQuery.value).trim()
        if (queryOverride != null) {
            _searchQuery.value = queryOverride
            if (_pickedDestination.value?.displayName != queryOverride) {
                _pickedDestination.value = null
            }
        }
        if (raw.isBlank()) {
            _routePlanIsError.value = true
            _routePlanStatus.value = "请先输入目的地，或点击地址栏后直接点选地图位置"
            return
        }

        val origin = _userLocation.value
        if (origin == null) {
            _routePlanIsError.value = true
            _routePlanStatus.value = "尚未获取到地图实时位置，请点击右侧定位或点出发点栏自定义起点"
            return
        }

        val originLabel = _userLocationLabel.value
            .removePrefix("我的位置 · ")
            .ifBlank { "我的位置" }

        val exactPicked = _pickedDestination.value?.takeIf {
            queryOverride == null || it.displayName.equals(raw, ignoreCase = true)
        }

        viewModelScope.launch {
            _isPlanningRoute.value = true
            _routePlanIsError.value = false
            _routePlanStatus.value = "正在搜索「$raw」并规划路线..."

            val resolved = exactPicked ?: RoutePlannerService.geocodeDestination(getApplication(), raw)
            if (resolved == null) {
                _isPlanningRoute.value = false
                _routePlanIsError.value = true
                _routePlanStatus.value = "未找到目的地「$raw」，请尝试输入更完整的名称或在地图上直接点选"
                return@launch
            }

            when (val result = RoutePlannerService.planDrivingRoute(origin, originLabel, resolved)) {
                is RoutePlanResult.Success -> {
                    _plannedRoute.value = result.route
                    _selectedRoute.value = result.route
                    _isPlanningRoute.value = false
                    _routePlanIsError.value = false
                    val distStr = String.format(java.util.Locale.US, "%.1f", result.route.distanceKm)
                    _routePlanStatus.value = "已规划（${result.providerLabel}）：$originLabel → ${resolved.displayName} · ${distStr}km · 约${result.route.durationMinutes}分钟"
                    settingsRepo.recordDestinationVisit(
                        name = resolved.displayName,
                        subtitle = if (raw.equals(resolved.displayName, ignoreCase = true)) {
                            "${distStr} km · 约 ${result.route.durationMinutes} 分钟"
                        } else {
                            raw
                        },
                        point = resolved.point,
                    )
                    if (autoStartNav) {
                        startNavigation(result.route)
                    } else {
                        voiceEngine.speak(
                            text = "已为您规划前往${resolved.displayName}的路线，全程${distStr}公里，预计${result.route.durationMinutes}分钟。",
                            settings = settings.value,
                            category = VoiceCategory.TURN,
                            priority = VoicePriority.NORMAL,
                        )
                    }
                }

                is RoutePlanResult.Failure -> {
                    _isPlanningRoute.value = false
                    _routePlanIsError.value = true
                    _routePlanStatus.value = result.message
                }
            }
        }
    }

    /**
     * When the user taps "开始导航" directly after typing or map-tapping a destination,
     * automatically plan from the current active origin (live GPS or custom) and launch navigation.
     */
    fun startNavigationFromBar(fallbackRoute: DemoRoute = _selectedRoute.value) {
        _mapPickTarget.value = MapPickTarget.NONE
        val typed = _searchQuery.value.trim()
        val planned = _plannedRoute.value
        val currentOrigin = _userLocation.value
        val originChanged = planned != null && currentOrigin != null && planned.waypoints.firstOrNull()?.let { startPt ->
            DemoRoutesCatalog.haversineMeters(startPt, currentOrigin) > 80.0
        } == true
        val pickedChanged = _pickedDestination.value != null && (
            planned == null || planned.waypoints.lastOrNull()?.let { endPt ->
                DemoRoutesCatalog.haversineMeters(endPt, _pickedDestination.value!!.point) > 60.0
            } == true
            )
        val needsPlan = typed.isNotBlank() && (
            planned == null ||
                fallbackRoute.id != planned.id ||
                originChanged ||
                pickedChanged ||
                (!planned.destName.contains(typed, ignoreCase = true) && !typed.contains(planned.destName, ignoreCase = true))
            )
        if (needsPlan) {
            planRouteToDestination(queryOverride = null, autoStartNav = true)
        } else {
            startNavigation(fallbackRoute)
        }
    }

    fun toggleCarPreviewFrame() {
        _showCarPreviewFrame.update { !it }
    }

    fun toggleAddressBarPosition() {
        _isAddressBarAtBottom.update { !it }
    }

    fun togglePinSavedPlace(name: String) {
        viewModelScope.launch {
            settingsRepo.togglePinSavedPlace(name)
        }
    }

    fun removeSavedPlace(name: String) {
        viewModelScope.launch {
            settingsRepo.removeSavedPlace(name)
        }
    }

    fun clearHistoryPlaces() {
        viewModelScope.launch {
            settingsRepo.clearNonPinnedHistory()
        }
    }

    // ---- Automatic & Manual Parking Location Marking ----

    private fun evaluateAutoParkingFromMotion(
        point: GeoPoint,
        speedMps: Float?,
        nowElapsedMs: Long,
    ) {
        if (!settings.value.enableAutoParkingMark) {
            wasDrivingRecently = false
            drivingDetectedSinceMs = 0L
            stationaryAnchorPoint = null
            stationarySinceMs = 0L
            return
        }
        val speedKmh = (speedMps ?: return) * 3.6f
        if (speedKmh >= 18f) {
            if (drivingDetectedSinceMs == 0L) {
                drivingDetectedSinceMs = nowElapsedMs
            } else if (nowElapsedMs - drivingDetectedSinceMs >= 5_000L) {
                wasDrivingRecently = true
            }
            stationaryAnchorPoint = null
            stationarySinceMs = 0L
        } else if (speedKmh < 3.5f && wasDrivingRecently) {
            val anchor = stationaryAnchorPoint
            if (anchor == null || DemoRoutesCatalog.haversineMeters(anchor, point) > 20.0) {
                stationaryAnchorPoint = point
                stationarySinceMs = nowElapsedMs
            } else if (nowElapsedMs - stationarySinceMs >= 25_000L) {
                val nowEpoch = System.currentTimeMillis()
                if (nowEpoch - lastAutoParkEpochMs >= 90_000L) {
                    markParkingSpotInternal(
                        point = point,
                        preferredLabel = null,
                        source = ParkingMarkSource.AUTO_STOP,
                        speak = true,
                        accuracyMeters = lastRawGpsAccuracyMeters,
                    )
                }
                wasDrivingRecently = false
                drivingDetectedSinceMs = 0L
                stationaryAnchorPoint = null
                stationarySinceMs = 0L
            }
        }
    }

    fun setRefiningParkingLocation(refining: Boolean) {
        _isRefiningParkingLocation.value = refining
        if (refining) {
            _routePlanIsError.value = false
            _routePlanStatus.value = "正在高精度定位停车图钉（目标精度 ≤ 20m）..."
        }
    }

    fun markParkingWithPrecisionFix(
        point: GeoPoint,
        accuracyMeters: Float?,
        source: ParkingMarkSource = ParkingMarkSource.MANUAL,
    ) {
        _isRefiningParkingLocation.value = false
        lastRawGpsLocation = point
        lastRawGpsAccuracyMeters = accuracyMeters
        markParkingSpotInternal(
            point = point,
            preferredLabel = null,
            source = source,
            speak = true,
            accuracyMeters = accuracyMeters,
        )
    }

    fun markParkingHereManually() {
        val pos = _activeNav.value?.currentPosition
            ?: lastRawGpsLocation
            ?: _userLocation.value
        if (pos == null) {
            _routePlanIsError.value = true
            _routePlanStatus.value = "尚未获取到当前位置，请稍候或点击定位后再标记车位"
            return
        }
        val currentLabel = _userLocationLabel.value
            .removePrefix("我的位置 · ")
            .takeIf { !it.startsWith("正在") && !it.startsWith("未") && !it.startsWith("我的位置 (") }
        markParkingSpotInternal(
            point = pos,
            preferredLabel = currentLabel,
            source = ParkingMarkSource.MANUAL,
            speak = true,
            accuracyMeters = lastRawGpsAccuracyMeters,
        )
    }

    private fun markParkingSpotInternal(
        point: GeoPoint,
        preferredLabel: String?,
        source: ParkingMarkSource,
        speak: Boolean,
        accuracyMeters: Float? = lastRawGpsAccuracyMeters,
    ) {
        val nowEpoch = System.currentTimeMillis()
        if (source != ParkingMarkSource.MANUAL) {
            lastAutoParkEpochMs = nowEpoch
        }
        val coordFallback = String.format(java.util.Locale.US, "%.5f, %.5f", point.lat, point.lng)
        val initialLabel = preferredLabel?.trim()?.takeIf { it.isNotBlank() } ?: "停车位置 ($coordFallback)"
        val accText = accuracyMeters?.let { "（精度 ±${it.toInt().coerceAtLeast(1)}m）" } ?: ""
        val spot = ParkingSpot(
            position = point,
            addressLabel = initialLabel,
            floorOrNote = "",
            timestampEpochMs = nowEpoch,
            source = source,
            accuracyMeters = accuracyMeters,
        )
        viewModelScope.launch {
            settingsRepo.saveParkingSpot(spot)
            _routePlanIsError.value = false
            _routePlanStatus.value = "${source.label}：$initialLabel$accText"
            if (speak) {
                val speech = when (source) {
                    ParkingMarkSource.AUTO_STOP -> "检测到车辆已停稳，已自动标记停车图钉。"
                    ParkingMarkSource.AUTO_ARRIVAL -> "已为您自动标记停车图钉。"
                    ParkingMarkSource.MANUAL -> {
                        if (accuracyMeters != null && accuracyMeters <= 20f) {
                            "已为您精准标记停车图钉，精度约${accuracyMeters.toInt().coerceAtLeast(1)}米。"
                        } else {
                            "已为您标记停车图钉，可随时一键寻车。"
                        }
                    }
                }
                voiceEngine.speak(
                    text = speech,
                    settings = settings.value,
                    category = VoiceCategory.SYSTEM,
                    priority = VoicePriority.NORMAL,
                )
            }
            // Enrich with accurate reverse-geocoded street/POI address asynchronously
            if (preferredLabel.isNullOrBlank()) {
                val resolved = RoutePlannerService.reverseGeocode(getApplication(), point)
                val latest = parkingSpot.value
                if (resolved.isNotBlank() && latest?.timestampEpochMs == nowEpoch) {
                    settingsRepo.saveParkingSpot(
                        latest.copy(addressLabel = resolved)
                    )
                    if (_routePlanStatus.value?.contains(coordFallback) == true) {
                        val latestAccText = latest.accuracyMeters?.let { "（精度 ±${it.toInt().coerceAtLeast(1)}m）" } ?: ""
                        _routePlanStatus.value = "${source.label}：$resolved$latestAccText"
                    }
                }
            }
        }
    }

    fun updateParkingNote(note: String) {
        viewModelScope.launch {
            settingsRepo.updateParkingNote(note)
        }
    }

    fun clearParkingSpot() {
        viewModelScope.launch {
            settingsRepo.clearParkingSpot()
            _routePlanIsError.value = false
            _routePlanStatus.value = "已清除停车位标记"
        }
    }

    fun navigateToParkingSpot() {
        val spot = parkingSpot.value ?: return
        val origin = _userLocation.value ?: lastRawGpsLocation
        if (origin != null) {
            val distMeters = DemoRoutesCatalog.haversineMeters(origin, spot.position)
            if (distMeters <= 25.0) {
                val distInt = distMeters.toInt().coerceAtLeast(1)
                _routePlanIsError.value = false
                _routePlanStatus.value = "您就在爱车附近（约 ${distInt} 米），${spot.addressLabel}"
                voiceEngine.speak(
                    text = "您就在停车位附近，距爱车约${distInt}米。",
                    settings = settings.value,
                    category = VoiceCategory.TURN,
                    priority = VoicePriority.HIGH,
                )
                return
            }
        }
        val destTitle = if (spot.floorOrNote.isNotBlank()) {
            "停车位 · ${spot.addressLabel} (${spot.floorOrNote})"
        } else {
            "停车位 · ${spot.addressLabel}"
        }
        _pickedDestination.value = ResolvedPlace(displayName = destTitle, point = spot.position)
        _searchQuery.value = destTitle
        planRouteToDestination(queryOverride = destTitle, autoStartNav = true)
    }

    // ---- Camera Traffic Light (No Countdown) & Road Sign Correction ----

    fun onCameraLightResult(result: LightDetectionResult) {
        _visionState.update { it.copy(lightResult = result) }

        val currentVision = _visionState.value
        if (!currentVision.enableCameraVoiceAlerts) return
        if (result.state == DetectedLightState.UNKNOWN || result.stableFramesCount < 3) return

        val nowMs = SystemClock.elapsedRealtime()
        val stateChanged = result.state != lastCameraLightSpoken
        val cooldownPassed = nowMs - lastCameraLightSpokenMs >= 4500L

        if (stateChanged && cooldownPassed) {
            val prev = lastCameraLightSpoken
            lastCameraLightSpoken = result.state
            lastCameraLightSpokenMs = nowMs

            val msg = when {
                prev == DetectedLightState.RED && result.state == DetectedLightState.GREEN ->
                    "摄像头识别绿灯亮了，请注意安全起步"
                result.state == DetectedLightState.RED ->
                    "摄像头识别前方红灯，请注意减速停车"
                result.state == DetectedLightState.YELLOW ->
                    "摄像头识别前方黄灯，请减速准备停车"
                result.state == DetectedLightState.GREEN ->
                    "摄像头识别前方绿灯，可以正常通行"
                else -> return
            }
            val category = if (result.state == DetectedLightState.GREEN && prev == DetectedLightState.RED) {
                VoiceCategory.GREEN_GO
            } else {
                VoiceCategory.TRAFFIC_LIGHT
            }
            voiceEngine.speak(msg, settings.value, category, VoicePriority.HIGH)
        }
    }

    fun onCameraSignsDetected(signs: List<DetectedRoadSign>, analysisMs: Long) {
        _visionState.update { current ->
            val merged = (signs + current.recentSigns)
                .distinctBy { "${it.kind.name}_${it.correctedText}" }
                .take(15)
            current.copy(
                activeSigns = signs,
                recentSigns = merged,
                lastAnalysisMs = analysisMs,
            )
        }

        if (signs.isEmpty()) return
        val currentVision = _visionState.value
        val bestSign = signs.maxByOrNull { it.confidence } ?: return

        if (currentVision.autoApplyCorrection) {
            applyRoadSignCorrection(bestSign, announce = true)
        }
    }

    fun applyRoadSignCorrection(sign: DetectedRoadSign, announce: Boolean = true) {
        when (sign.kind) {
            RoadSignKind.SPEED_LIMIT -> {
                val limit = sign.speedLimitKmh ?: return
                _visionState.update { it.copy(appliedSpeedLimitKmh = limit) }
                _activeNav.update { it?.copy(correctedSpeedLimitKmh = limit) }
            }
            RoadSignKind.STREET_NAME, RoadSignKind.DIRECTION_INFO -> {
                _visionState.update { it.copy(appliedRoadName = sign.correctedText) }
                _activeNav.update { it?.copy(correctedRoadName = sign.correctedText) }
            }
        }

        if (announce && _visionState.value.enableCameraVoiceAlerts) {
            val nowMs = SystemClock.elapsedRealtime()
            val key = "${sign.kind.name}_${sign.correctedText}"
            if (key != lastSignSpokenKey || nowMs - lastSignSpokenMs >= 8000L) {
                lastSignSpokenKey = key
                lastSignSpokenMs = nowMs
                val msg = when (sign.kind) {
                    RoadSignKind.SPEED_LIMIT -> "路牌矫正，当前路段限速${sign.speedLimitKmh}公里"
                    RoadSignKind.STREET_NAME -> "已矫正前方路牌，${sign.correctedText}"
                    RoadSignKind.DIRECTION_INFO -> "识别到路牌，${sign.correctedText}"
                }
                voiceEngine.speak(msg, settings.value, VoiceCategory.CAMERA, VoicePriority.NORMAL)
            }
        }
    }

    fun setAutoApplyCorrection(enabled: Boolean) {
        _visionState.update { it.copy(autoApplyCorrection = enabled) }
    }

    fun setCameraVoiceAlerts(enabled: Boolean) {
        _visionState.update { it.copy(enableCameraVoiceAlerts = enabled) }
    }

    fun clearAppliedCorrections() {
        _visionState.update { it.copy(appliedSpeedLimitKmh = null, appliedRoadName = null) }
        _activeNav.update { it?.copy(correctedSpeedLimitKmh = null, correctedRoadName = null) }
    }

    fun allAvailableRoutes(): List<DemoRoute> {
        val planned = _plannedRoute.value
        return if (planned != null) listOf(planned) + routes else routes
    }

    // ---- Navigation Control (Real Live GPS + Optional Simulation Preview) ----

    fun startNavigation(
        route: DemoRoute = _selectedRoute.value,
        modeOverride: NavMode? = null,
    ) {
        _selectedRoute.value = route
        _selectedTab.value = AppTab.MAP
        val destPoint = route.waypoints.lastOrNull()
        viewModelScope.launch {
            settingsRepo.recordDestinationVisit(
                name = route.destName,
                subtitle = "${String.format(java.util.Locale.US, "%.1f", route.distanceKm)} km · ${route.subtitle}",
                point = destPoint,
            )
        }
        simulationJob?.cancel()
        simulationJob = null
        triggeredKeys.clear()
        previousLightPhases.clear()
        lastLightWarnSecond.clear()
        consecutiveOffRouteCount = 0
        simClockSeconds = 0f

        val gpsPoint = lastRawGpsLocation
        val routeStart = route.waypoints.firstOrNull()
        val isNearRouteStart = gpsPoint != null && routeStart != null &&
            DemoRoutesCatalog.haversineMeters(gpsPoint, routeStart) <= 600.0

        // Planned real routes always start in LIVE_GPS navigation mode;
        // built-in preset routes also use LIVE_GPS if you're nearby, or SIMULATION if far away.
        val isPlannedRealRoute = route.id.startsWith("live_") ||
            route.id.startsWith("osrm_") ||
            route.id.startsWith("planned_")
        val effectiveMode = modeOverride ?: when {
            isPlannedRealRoute -> NavMode.LIVE_GPS
            isNearRouteStart -> NavMode.LIVE_GPS
            else -> NavMode.SIMULATION
        }

        val (startPos, startBearing) = if (effectiveMode == NavMode.LIVE_GPS && gpsPoint != null) {
            val proj = DemoRoutesCatalog.projectPointOnPolyline(gpsPoint, route.waypoints)
            val snappedOrRaw = if (proj.distanceFromRouteMeters <= 30.0) proj.snappedPoint else gpsPoint
            snappedOrRaw to (lastRawGpsBearing ?: proj.segmentBearing)
        } else {
            DemoRoutesCatalog.interpolate(route.waypoints, 0f)
        }
        navStartPosition = startPos
        lastNavBroadcastMs = 0L
        val firstStep = route.steps.first()
        val updatedLights = if (effectiveMode == NavMode.SIMULATION) {
            computeLights(route.trafficLights, simClockSeconds)
        } else {
            route.trafficLights.map { it.copy(hasLiveCountdown = false) }
        }
        val upcomingLight = updatedLights.firstOrNull()

        _activeNav.value = ActiveNavState(
            route = route,
            navMode = effectiveMode,
            isPlaying = true,
            playbackSpeed = 1,
            progress = 0f,
            currentPosition = startPos,
            bearingDegrees = startBearing,
            currentSpeedKmh = if (effectiveMode == NavMode.LIVE_GPS) lastRawGpsSpeedKmh else 42,
            currentStep = firstStep,
            distanceToNextManeuverMeters = firstStep.distanceMeters,
            upcomingTrafficLight = upcomingLight,
            distanceToTrafficLightMeters = upcomingLight?.let {
                ((it.routeProgress) * route.distanceKm * 1000f).toInt()
            } ?: 0,
            remainingLightsCount = updatedLights.size,
            remainingDistanceKm = route.distanceKm,
            remainingMinutes = route.durationMinutes,
        )

        val currentSettings = settings.value
        val distText = String.format(java.util.Locale.US, "%.1f", route.distanceKm)
        val welcomeMsg = buildString {
            if (effectiveMode == NavMode.LIVE_GPS) {
                append("开始实时导航，前往${route.destName}，全程${distText}公里，预计${route.durationMinutes}分钟。")
            } else {
                append("开始模拟导航，全程${distText}公里，约${route.durationMinutes}分钟，途经${route.trafficLightCount}个红绿灯。")
            }
            firstStep.laneGuidance?.let {
                if (currentSettings.enableLaneGuidanceVoice) {
                    append("前方准备${it.actionSummary}，请提前${it.spokenActionPhrase}。")
                }
            }
        }
        voiceEngine.speak(welcomeMsg, currentSettings, VoiceCategory.TURN, VoicePriority.NORMAL)
        lastNavBroadcastMs = SystemClock.elapsedRealtime()

        if (effectiveMode == NavMode.SIMULATION) {
            launchSimulationLoop()
        } else if (gpsPoint != null) {
            handleLiveGpsNavigationTick(gpsPoint, lastRawGpsSpeedKmh / 3.6f, lastRawGpsBearing)
        }
    }

    /** Seamlessly toggles between real Live GPS Navigation and Simulation Preview while navigating. */
    fun toggleActiveNavMode() {
        val current = _activeNav.value ?: return
        val nextMode = if (current.navMode == NavMode.LIVE_GPS) NavMode.SIMULATION else NavMode.LIVE_GPS
        startNavigation(route = current.route, modeOverride = nextMode)
    }

    private fun handleLiveGpsNavigationTick(
        gpsPoint: GeoPoint,
        speedMps: Float?,
        gpsBearing: Float?,
    ) {
        val state = _activeNav.value ?: return
        if (state.navMode != NavMode.LIVE_GPS || state.arrived) return

        val route = state.route
        val projection = DemoRoutesCatalog.projectPointOnPolyline(gpsPoint, route.waypoints)
        val totalMeters = (route.distanceKm * 1000f).coerceAtLeast(100f)
        val destPoint = route.waypoints.lastOrNull() ?: gpsPoint
        val distToDestMeters = DemoRoutesCatalog.haversineMeters(gpsPoint, destPoint)

        val arrived = distToDestMeters <= 35.0 || projection.progress >= 0.992f
        val speedKmh = ((speedMps ?: 0f) * 3.6f).toInt().coerceIn(0, 220)
        val displayPos = if (projection.distanceFromRouteMeters <= 28.0) projection.snappedPoint else gpsPoint
        val displayBearing = if (speedKmh >= 5 && gpsBearing != null) gpsBearing else projection.segmentBearing

        val currentStepIdx = route.steps.indexOfLast { projection.progress >= it.startProgress }.coerceAtLeast(0)
        val currentStep = route.steps[currentStepIdx]
        val nextStep = route.steps.getOrNull(currentStepIdx + 1)
        val distToStepEnd = (((currentStep.endProgress - projection.progress).coerceAtLeast(0f)) * totalMeters).toInt()
        val remainingKm = (route.distanceKm * (1f - projection.progress)).coerceAtLeast(0f)
        val effectiveSpeedKmh = if (speedKmh >= 12) speedKmh.toFloat() else 36f
        val remainingMin = if (arrived) 0 else ((remainingKm / effectiveSpeedKmh) * 60f).toInt().coerceAtLeast(1)

        // Real map traffic lights along the route (no fake countdown in live GPS mode)
        val upcomingLight = route.trafficLights
            .firstOrNull { it.routeProgress >= projection.progress - 0.004f }
            ?.copy(hasLiveCountdown = false)
        val distToLight = upcomingLight?.let {
            (((it.routeProgress - projection.progress).coerceAtLeast(0f)) * totalMeters).toInt()
        } ?: 0
        val remainingLights = route.trafficLights.count { it.routeProgress >= projection.progress - 0.004f }

        val activeCamera = route.cameras.firstOrNull {
            val d = (it.routeProgress - projection.progress) * totalMeters
            d in 0f..320f
        }

        _activeNav.value = state.copy(
            progress = projection.progress,
            currentPosition = displayPos,
            bearingDegrees = displayBearing,
            currentSpeedKmh = speedKmh,
            currentStep = currentStep,
            distanceToNextManeuverMeters = distToStepEnd,
            upcomingTrafficLight = upcomingLight,
            distanceToTrafficLightMeters = distToLight,
            remainingLightsCount = remainingLights,
            remainingDistanceKm = remainingKm,
            remainingMinutes = remainingMin,
            activeCameraAlert = activeCamera,
            isWaitingAtRedLight = false,
            arrived = arrived,
        )

        // Fire real turn-by-turn, >=10s lane-guidance, real traffic-light observe, camera, and arrival voice prompts
        evaluateVoiceTriggers(
            currentStep = currentStep,
            nextStep = nextStep,
            distToStepEnd = distToStepEnd,
            currentSpeedKmh = speedKmh,
            navMode = NavMode.LIVE_GPS,
            upcomingLight = upcomingLight,
            distToLight = distToLight,
            isWaitingAtRed = false,
            activeCamera = activeCamera,
            arrived = arrived,
            currentSettings = settings.value,
        )

        // Real automatic off-route detection & live re-routing (>75m off route for 2 consecutive GPS ticks)
        if (!arrived && projection.distanceFromRouteMeters > 75.0) {
            consecutiveOffRouteCount++
            val nowMs = SystemClock.elapsedRealtime()
            if (consecutiveOffRouteCount >= 2 &&
                (nowMs - lastRerouteMs) >= 12_000L &&
                !state.isOffRouteRerouting
            ) {
                consecutiveOffRouteCount = 0
                lastRerouteMs = nowMs
                triggerLiveOffRouteReroute(gpsPoint, route.destName, destPoint)
            }
        } else {
            consecutiveOffRouteCount = 0
        }
    }

    private fun triggerLiveOffRouteReroute(
        currentGps: GeoPoint,
        destName: String,
        destPoint: GeoPoint,
    ) {
        _activeNav.update { it?.copy(isOffRouteRerouting = true) }
        voiceEngine.speak(
            text = "您已偏航，正在为您重新规划路线。",
            settings = settings.value,
            category = VoiceCategory.TURN,
            priority = VoicePriority.HIGH,
        )
        viewModelScope.launch {
            val result = RoutePlannerService.planDrivingRoute(
                origin = currentGps,
                originName = "当前位置",
                destination = ResolvedPlace(displayName = destName, point = destPoint),
            )
            when (result) {
                is RoutePlanResult.Success -> {
                    val active = _activeNav.value ?: return@launch
                    if (active.navMode != NavMode.LIVE_GPS) return@launch
                    val newRoute = result.route
                    _plannedRoute.value = newRoute
                    _selectedRoute.value = newRoute
                    triggeredKeys.clear()
                    val firstStep = newRoute.steps.first()
                    _activeNav.value = active.copy(
                        route = newRoute,
                        progress = 0f,
                        currentPosition = currentGps,
                        currentStep = firstStep,
                        distanceToNextManeuverMeters = firstStep.distanceMeters,
                        remainingDistanceKm = newRoute.distanceKm,
                        remainingMinutes = newRoute.durationMinutes,
                        isOffRouteRerouting = false,
                    )
                    val distText = String.format(java.util.Locale.US, "%.1f", newRoute.distanceKm)
                    voiceEngine.speak(
                        text = "新路线已规划完成，剩余${distText}公里，约${newRoute.durationMinutes}分钟。",
                        settings = settings.value,
                        category = VoiceCategory.TURN,
                        priority = VoicePriority.HIGH,
                    )
                }
                is RoutePlanResult.Failure -> {
                    _activeNav.update { it?.copy(isOffRouteRerouting = false) }
                }
            }
        }
    }

    fun exitNavigation() {
        val active = _activeNav.value
        simulationJob?.cancel()
        simulationJob = null
        consecutiveOffRouteCount = 0
        voiceEngine.stopSpeaking()
        _activeNav.value = null

        // Auto-mark parking position when finishing/exiting a real driving trip
        if (active != null && settings.value.enableAutoParkingMark && !active.arrived) {
            val startPos = navStartPosition
            val movedMeters = if (startPos != null) {
                DemoRoutesCatalog.haversineMeters(startPos, active.currentPosition)
            } else {
                0.0
            }
            val shouldAutoMark = (active.navMode == NavMode.LIVE_GPS && (movedMeters >= 80.0 || wasDrivingRecently)) ||
                (active.navMode == NavMode.SIMULATION && active.progress >= 0.85f)
            if (shouldAutoMark && (System.currentTimeMillis() - lastAutoParkEpochMs) >= 60_000L) {
                markParkingSpotInternal(
                    point = active.currentPosition,
                    preferredLabel = null,
                    source = ParkingMarkSource.AUTO_STOP,
                    speak = true,
                )
            }
        }
        navStartPosition = null
    }

    fun togglePlayPause() {
        _activeNav.update { state ->
            state?.copy(isPlaying = !state.isPlaying)
        }
    }

    fun cyclePlaybackSpeed() {
        _activeNav.update { state ->
            state ?: return@update null
            val next = when (state.playbackSpeed) {
                1 -> 2
                2 -> 3
                else -> 1
            }
            state.copy(playbackSpeed = next)
        }
    }

    /** Jumps directly to the approach zone of the next traffic light / intersection so users can test quickly. */
    fun skipToNextIntersection() {
        val state = _activeNav.value ?: return
        val route = state.route
        val nextLight = route.trafficLights.firstOrNull { it.routeProgress > state.progress + 0.04f }
        val targetProgress = when {
            nextLight != null -> (nextLight.routeProgress - 0.06f).coerceIn(0f, 0.96f)
            state.progress < 0.90f -> 0.94f
            else -> 0.02f
        }
        if (targetProgress < state.progress) {
            triggeredKeys.clear()
            lastLightWarnSecond.clear()
        }
        advanceSimulationTo(targetProgress)
    }

    private fun launchSimulationLoop() {
        simulationJob = viewModelScope.launch {
            var lastTickMs = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(120L)
                val nowMs = SystemClock.elapsedRealtime()
                val dtReal = ((nowMs - lastTickMs) / 1000f).coerceIn(0.05f, 0.4f)
                lastTickMs = nowMs

                val state = _activeNav.value ?: break
                if (!state.isPlaying || state.arrived) continue

                val speedFactor = state.playbackSpeed.toFloat()
                simClockSeconds += dtReal * speedFactor

                val route = state.route
                val updatedLights = computeLights(route.trafficLights, simClockSeconds)

                // Find next unpassed light ahead
                val nextLight = updatedLights.firstOrNull { it.routeProgress >= state.progress - 0.008f }
                val distToLightMeters = if (nextLight != null) {
                    (((nextLight.routeProgress - state.progress).coerceAtLeast(0f)) * route.distanceKm * 1000f).toInt()
                } else {
                    0
                }

                // Wait smoothly if right at a red light stop line
                val shouldWaitAtRed = nextLight != null &&
                    distToLightMeters <= 22 &&
                    nextLight.currentPhase == TrafficLightPhase.RED

                val baseProgressPerSec = 0.0115f // ~85 sec full demo at 1x speed
                val nextProgress = if (shouldWaitAtRed) {
                    state.progress
                } else {
                    (state.progress + dtReal * speedFactor * baseProgressPerSec).coerceAtMost(1f)
                }

                applyNavigationUpdate(
                    route = route,
                    progress = nextProgress,
                    updatedLights = updatedLights,
                    isWaitingAtRed = shouldWaitAtRed,
                )
            }
        }
    }

    private fun advanceSimulationTo(targetProgress: Float) {
        val state = _activeNav.value ?: return
        val updatedLights = computeLights(state.route.trafficLights, simClockSeconds)
        applyNavigationUpdate(
            route = state.route,
            progress = targetProgress.coerceIn(0f, 1f),
            updatedLights = updatedLights,
            isWaitingAtRed = false,
        )
    }

    private fun applyNavigationUpdate(
        route: DemoRoute,
        progress: Float,
        updatedLights: List<TrafficLightNode>,
        isWaitingAtRed: Boolean,
    ) {
        val currentSettings = settings.value
        val (pos, bearing) = DemoRoutesCatalog.interpolate(route.waypoints, progress)
        val totalMeters = route.distanceKm * 1000f

        val currentStepIdx = route.steps.indexOfLast { progress >= it.startProgress }.coerceAtLeast(0)
        val currentStep = route.steps[currentStepIdx]
        val nextStep = route.steps.getOrNull(currentStepIdx + 1)
        val distToStepEnd = (((currentStep.endProgress - progress).coerceAtLeast(0f)) * totalMeters).toInt()

        val upcomingLight = updatedLights.firstOrNull { it.routeProgress >= progress - 0.01f }
        val distToLight = upcomingLight?.let {
            (((it.routeProgress - progress).coerceAtLeast(0f)) * totalMeters).toInt()
        } ?: 0

        val remainingLights = updatedLights.count { it.routeProgress >= progress - 0.005f }
        val activeCamera = route.cameras.firstOrNull {
            val d = (it.routeProgress - progress) * totalMeters
            d in 0f..320f
        }

        val targetSpeed = when {
            progress >= 0.995f -> 0
            isWaitingAtRed -> 0
            upcomingLight != null && distToLight < 90 && upcomingLight.hasLiveCountdown && upcomingLight.currentPhase != TrafficLightPhase.GREEN -> 18
            activeCamera != null -> (activeCamera.speedLimitKmh - 6).coerceAtLeast(28)
            distToStepEnd < 120 -> 26
            else -> (currentStep.speedLimitKmh - 12).coerceIn(32, 68)
        }

        val arrived = progress >= 0.998f
        val remainingKm = (route.distanceKm * (1f - progress)).coerceAtLeast(0f)
        val remainingMin = (route.durationMinutes * (1f - progress)).toInt().coerceAtLeast(if (arrived) 0 else 1)

        _activeNav.value = _activeNav.value?.copy(
            progress = progress,
            currentPosition = pos,
            bearingDegrees = bearing,
            currentSpeedKmh = targetSpeed,
            currentStep = currentStep,
            distanceToNextManeuverMeters = distToStepEnd,
            upcomingTrafficLight = upcomingLight,
            distanceToTrafficLightMeters = distToLight,
            remainingLightsCount = remainingLights,
            remainingDistanceKm = remainingKm,
            remainingMinutes = remainingMin,
            activeCameraAlert = activeCamera,
            isWaitingAtRedLight = isWaitingAtRed,
            arrived = arrived,
        )

        // Fire context-aware Amap-style voice announcements
        evaluateVoiceTriggers(
            currentStep = currentStep,
            nextStep = nextStep,
            distToStepEnd = distToStepEnd,
            currentSpeedKmh = targetSpeed,
            navMode = NavMode.SIMULATION,
            upcomingLight = upcomingLight,
            distToLight = distToLight,
            isWaitingAtRed = isWaitingAtRed,
            activeCamera = activeCamera,
            arrived = arrived,
            currentSettings = currentSettings,
        )
    }

    /**
     * Respects user's BroadcastDensity & minBroadcastIntervalSec while never suppressing
     * safety-critical urgent turns, lane changes, green-go, or arrival notices.
     */
    private fun speakNavThrottled(
        text: String,
        settings: VoiceSettings,
        category: VoiceCategory,
        priority: VoicePriority,
        bypassInterval: Boolean = false,
    ): Boolean {
        val nowMs = SystemClock.elapsedRealtime()
        val isCritical = priority == VoicePriority.CRITICAL || bypassInterval

        if (!isCritical) {
            if (settings.broadcastDensity == BroadcastDensity.QUIET &&
                category == VoiceCategory.TRAFFIC_LIGHT
            ) {
                return false
            }
            val minGapMs = settings.minBroadcastIntervalSec.coerceIn(0, 120) * 1000L
            if (minGapMs > 0L && (nowMs - lastNavBroadcastMs) < minGapMs) {
                return false
            }
        }

        lastNavBroadcastMs = nowMs
        voiceEngine.speak(text, settings, category, priority)
        return true
    }

    private fun evaluateVoiceTriggers(
        currentStep: NavStep,
        nextStep: NavStep?,
        distToStepEnd: Int,
        currentSpeedKmh: Int,
        navMode: NavMode,
        upcomingLight: TrafficLightNode?,
        distToLight: Int,
        isWaitingAtRed: Boolean,
        activeCamera: CameraAlert?,
        arrived: Boolean,
        currentSettings: VoiceSettings,
    ) {
        if (arrived) {
            val key = "arrive"
            if (triggeredKeys.add(key)) {
                val active = _activeNav.value
                val autoPark = currentSettings.enableAutoParkingMark && active != null
                if (autoPark && active != null) {
                    markParkingSpotInternal(
                        point = active.currentPosition,
                        preferredLabel = active.route.destName,
                        source = ParkingMarkSource.AUTO_ARRIVAL,
                        speak = false,
                        accuracyMeters = lastRawGpsAccuracyMeters,
                    )
                }
                val endPhrase = if (active?.navMode == NavMode.LIVE_GPS) "本次导航结束" else "本次模拟演示结束"
                val parkPhrase = if (autoPark) "，已为您自动标记停车图钉" else ""
                speakNavThrottled(
                    text = "已到达${active?.route?.destName ?: "目的地"}，$endPhrase$parkPhrase。",
                    settings = currentSettings,
                    category = VoiceCategory.TURN,
                    priority = VoicePriority.CRITICAL,
                    bypassInterval = true,
                )
            }
            return
        }

        // Dynamic speed-aware lead distance ensuring >= 13-15 seconds advance notice before lane changes!
        val effectiveSpeedMps = maxOf(currentSpeedKmh / 3.6f, 11.1f) // >= 40 km/h baseline
        val dynamicLeadMeters = (effectiveSpeedMps * 14f).toInt()
        val lanePreviewTriggerMeters = maxOf(
            dynamicLeadMeters,
            currentSettings.advanceDistanceMeters.coerceAtLeast(350),
        ).coerceAtMost(1200)

        // 1. Early lane-change & maneuver preview (guaranteed >= 10s ahead based on live speed)
        val previewStep = if (currentStep.turnType == TurnType.STRAIGHT &&
            nextStep != null &&
            nextStep.turnType != TurnType.STRAIGHT
        ) {
            nextStep
        } else {
            currentStep
        }
        val previewDistMeters = if (previewStep === nextStep && nextStep != null) {
            distToStepEnd + nextStep.distanceMeters
        } else {
            distToStepEnd
        }
        val previewKey = "step_preview_${previewStep.index}"
        if (currentSettings.enableAdvancePreview &&
            previewStep.turnType != TurnType.STRAIGHT &&
            previewDistMeters in 140..lanePreviewTriggerMeters &&
            triggeredKeys.add(previewKey)
        ) {
            val etaSec = (previewDistMeters / effectiveSpeedMps).toInt().coerceAtLeast(10)
            val msg = VoicePromptFormatter.formatLanePreview(
                step = previewStep,
                distanceMeters = previewDistMeters,
                settings = currentSettings,
                etaSeconds = etaSec,
            )
            // Lane-change early warning is high safety value -> bypass general interval cooldown
            speakNavThrottled(
                text = msg,
                settings = currentSettings,
                category = VoiceCategory.LANE_CHANGE,
                priority = VoicePriority.HIGH,
                bypassInterval = true,
            )
        }

        // 2. Urgent maneuver & exact lane reminder near intersection (still >= 5-8s ahead at city speeds)
        val urgentDistanceMax = maxOf((effectiveSpeedMps * 6f).toInt(), 135).coerceAtMost(240)
        val urgentKey = "step_urgent_${currentStep.index}"
        if (distToStepEnd in 30..urgentDistanceMax && triggeredKeys.add(urgentKey)) {
            val msg = VoicePromptFormatter.formatUrgentManeuver(currentStep, distToStepEnd, currentSettings)
            speakNavThrottled(
                text = msg,
                settings = currentSettings,
                category = VoiceCategory.LANE_CHANGE,
                priority = VoicePriority.CRITICAL,
                bypassInterval = true,
            )
        }

        // 3. Real map speed camera alert
        if (currentSettings.enableCameraAlert && activeCamera != null) {
            val camKey = "cam_${activeCamera.id}"
            if (triggeredKeys.add(camKey)) {
                val msg = VoicePromptFormatter.formatCameraAlert(activeCamera, currentSettings)
                speakNavThrottled(
                    text = msg,
                    settings = currentSettings,
                    category = VoiceCategory.CAMERA,
                    priority = VoicePriority.HIGH,
                    bypassInterval = currentSettings.broadcastDensity != BroadcastDensity.QUIET,
                )
            }
        }

        // 4. Traffic light alerts:
        //    - Real map lights without live countdown (or LIVE_GPS mode): announce "前方有红绿灯，请注意观察" once.
        //    - Simulation lights with live countdown: keep full countdown & green-go behavior.
        if (upcomingLight != null) {
            val supportsCountdown = upcomingLight.hasLiveCountdown && navMode == NavMode.SIMULATION
            if (!supportsCountdown) {
                if (currentSettings.enableTrafficLightVoice) {
                    val observeKey = "tl_observe_${upcomingLight.id}"
                    if (distToLight in 70..260 && !triggeredKeys.contains(observeKey)) {
                        val msg = VoicePromptFormatter.formatTrafficLightObserveAlert(
                            light = upcomingLight,
                            distanceMeters = distToLight,
                            laneGuidance = currentStep.laneGuidance,
                            settings = currentSettings,
                        )
                        if (speakNavThrottled(msg, currentSettings, VoiceCategory.TRAFFIC_LIGHT, VoicePriority.NORMAL)) {
                            triggeredKeys.add(observeKey)
                        }
                    }
                }
            } else {
                val prevPhase = previousLightPhases[upcomingLight.id]
                previousLightPhases[upcomingLight.id] = upcomingLight.currentPhase

                // Red -> Green "请起步" trigger
                if (currentSettings.enableGreenGoAlert &&
                    prevPhase == TrafficLightPhase.RED &&
                    upcomingLight.currentPhase == TrafficLightPhase.GREEN &&
                    distToLight <= 110
                ) {
                    val msg = VoicePromptFormatter.formatGreenGoAlert(upcomingLight, currentSettings.persona)
                    speakNavThrottled(
                        text = msg,
                        settings = currentSettings,
                        category = VoiceCategory.GREEN_GO,
                        priority = VoicePriority.CRITICAL,
                        bypassInterval = true,
                    )
                }

                if (currentSettings.enableTrafficLightVoice) {
                    val lightApproachKey = "tl_approach_${upcomingLight.id}"
                    if (distToLight in 130..290 && !triggeredKeys.contains(lightApproachKey)) {
                        val msg = VoicePromptFormatter.formatTrafficLightApproach(
                            light = upcomingLight,
                            distanceMeters = distToLight,
                            laneGuidance = currentStep.laneGuidance,
                            settings = currentSettings,
                        )
                        if (speakNavThrottled(msg, currentSettings, VoiceCategory.TRAFFIC_LIGHT, VoicePriority.HIGH)) {
                            triggeredKeys.add(lightApproachKey)
                        }
                    }

                    // Only emit live countdown ticks in DETAILED mode (or waiting at red in BALANCED)
                    if (currentSettings.broadcastDensity != BroadcastDensity.QUIET) {
                        val warnSec = currentSettings.trafficLightWarnSeconds
                        val rem = upcomingLight.remainingSeconds
                        val lastWarned = lastLightWarnSecond[upcomingLight.id]
                        val shouldTick = (isWaitingAtRed && (rem == warnSec || rem == 5 || rem == 3)) ||
                            (currentSettings.broadcastDensity == BroadcastDensity.DETAILED &&
                                distToLight in 20..120 && upcomingLight.currentPhase == TrafficLightPhase.GREEN && rem == 5) ||
                            (currentSettings.broadcastDensity == BroadcastDensity.DETAILED &&
                                distToLight in 20..120 && upcomingLight.currentPhase == TrafficLightPhase.RED && rem == warnSec)

                        if (shouldTick && lastWarned != rem) {
                            lastLightWarnSecond[upcomingLight.id] = rem
                            val msg = VoicePromptFormatter.formatTrafficLightTickAlert(upcomingLight, currentSettings)
                            speakNavThrottled(msg, currentSettings, VoiceCategory.TRAFFIC_LIGHT, VoicePriority.NORMAL)
                        }
                    }
                }
            }
        }
    }

    private fun computeLights(
        nodes: List<TrafficLightNode>,
        clockSeconds: Float,
    ): List<TrafficLightNode> {
        return nodes.map { node ->
            val cycle = node.redSeconds + node.greenSeconds + node.yellowSeconds
            val posInCycle = ((clockSeconds.toInt() + node.offsetSeconds) % cycle + cycle) % cycle
            val (phase, remaining, total) = when {
                posInCycle < node.redSeconds -> Triple(
                    TrafficLightPhase.RED,
                    node.redSeconds - posInCycle,
                    node.redSeconds,
                )
                posInCycle < node.redSeconds + node.greenSeconds -> Triple(
                    TrafficLightPhase.GREEN,
                    (node.redSeconds + node.greenSeconds) - posInCycle,
                    node.greenSeconds,
                )
                else -> Triple(
                    TrafficLightPhase.YELLOW,
                    cycle - posInCycle,
                    node.yellowSeconds,
                )
            }
            node.copy(
                currentPhase = phase,
                remainingSeconds = remaining.coerceAtLeast(1),
                totalPhaseSeconds = total,
            )
        }
    }

    // ---- Voice Studio & Settings Actions ----

    fun speakPreview(text: String, category: VoiceCategory = VoiceCategory.SYSTEM) {
        voiceEngine.speak(
            text = text,
            settings = settings.value,
            category = category,
            priority = VoicePriority.HIGH,
            ignoreMute = true,
        )
    }

    fun replayLog(entry: VoiceLogEntry) {
        voiceEngine.speak(
            text = entry.message,
            settings = settings.value,
            category = entry.category,
            priority = VoicePriority.HIGH,
            ignoreMute = true,
        )
    }

    fun clearLogs() {
        voiceEngine.clearLogs()
    }

    fun toggleMute() {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(isMuted = !it.isMuted) }
            if (settings.value.isMuted.not()) {
                voiceEngine.stopSpeaking()
            }
        }
    }

    fun setPersona(persona: VoicePersona) {
        viewModelScope.launch {
            settingsRepo.updateSettings {
                it.copy(
                    persona = persona,
                    speechRate = persona.defaultRate,
                    speechPitch = persona.defaultPitch,
                )
            }
            val sample = when (persona) {
                VoicePersona.AMAP_DETAILED -> "已切换为贴心领航模式。前方300米红灯还剩12秒，请靠右侧第3、4车道排队等待。"
                VoicePersona.STANDARD -> "已切换为标准专业模式。前方300米右转，请走右侧第3、4车道。"
                VoicePersona.CONCISE -> "已切换为极简模式。前方右转，靠右3、4车道。"
            }
            voiceEngine.speak(sample, settings.value.copy(persona = persona, speechRate = persona.defaultRate, speechPitch = persona.defaultPitch), VoiceCategory.SYSTEM, VoicePriority.HIGH, ignoreMute = true)
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(speechRate = rate) } }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(speechPitch = pitch) } }
    }

    fun setTrafficLightVoice(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableTrafficLightVoice = enabled) } }
    }

    fun setTrafficLightWarnSeconds(sec: Int) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(trafficLightWarnSeconds = sec) } }
    }

    fun setGreenGoAlert(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableGreenGoAlert = enabled) } }
    }

    fun setLaneGuidanceVoice(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableLaneGuidanceVoice = enabled) } }
    }

    fun setAdvancePreview(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableAdvancePreview = enabled) } }
    }

    fun setAdvanceDistance(meters: Int) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(advanceDistanceMeters = meters) } }
    }

    fun setCameraAlert(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableCameraAlert = enabled) } }
    }

    fun setChimeTone(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableChimeTone = enabled) } }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(themeMode = mode) } }
    }

    fun cycleThemeMode() {
        val next = when (settings.value.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun setMapStyle(style: MapStyleOption) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(mapStyle = style) } }
    }

    fun setShowTrafficOverlay(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(showTrafficOverlay = enabled) } }
    }

    fun setAutoCarLandscape(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(enableAutoCarLandscape = enabled) } }
    }

    fun setVehicleIconStyle(style: VehicleIconStyle) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(vehicleIconStyle = style) }
            voiceEngine.speak(
                text = style.voiceAnnouncement,
                settings = settings.value,
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.NORMAL,
            )
        }
    }

    fun setVoicePack(pack: VoicePack) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(voicePack = pack) }
            voiceEngine.speak(
                text = pack.sampleQuote,
                settings = settings.value.copy(voicePack = pack),
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.HIGH,
                ignoreMute = true,
            )
        }
    }

    fun previewVoicePack(pack: VoicePack) {
        voiceEngine.speak(
            text = pack.sampleQuote,
            settings = settings.value.copy(voicePack = pack),
            category = VoiceCategory.SYSTEM,
            priority = VoicePriority.HIGH,
            ignoreMute = true,
        )
    }

    fun setCareMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(enableCareMode = enabled) }
            voiceEngine.speak(
                text = if (enabled) {
                    "已开启关怀模式，字体和图标已放大，界面已精简。"
                } else {
                    "已恢复标准显示模式。"
                },
                settings = settings.value.copy(enableCareMode = enabled),
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.NORMAL,
            )
        }
    }

    fun setAutoParkingMark(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(enableAutoParkingMark = enabled) }
            voiceEngine.speak(
                text = if (enabled) {
                    "已开启停车自动标记定位，到达目的地或驻车停稳时将自动记录车位。"
                } else {
                    "已关闭停车自动标记，您仍可随时手动标记车位。"
                },
                settings = settings.value.copy(enableAutoParkingMark = enabled),
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.NORMAL,
            )
        }
    }

    fun setShowQuickDestinationChips(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(showQuickDestinationChips = enabled) }
        }
    }

    fun setShowRoutePreviewCards(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(showRoutePreviewCards = enabled) }
        }
    }

    fun setBroadcastDensity(density: BroadcastDensity) {
        viewModelScope.launch {
            settingsRepo.updateSettings {
                it.copy(
                    broadcastDensity = density,
                    minBroadcastIntervalSec = density.defaultIntervalSec,
                )
            }
            voiceEngine.speak(
                text = "已切换为${density.label}，最小提醒间隔${density.defaultIntervalSec}秒。",
                settings = settings.value.copy(broadcastDensity = density),
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.NORMAL,
            )
        }
    }

    fun setMinBroadcastIntervalSec(seconds: Int) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(minBroadcastIntervalSec = seconds.coerceIn(0, 120)) }
        }
    }

    fun setShowMapCompass(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(showMapCompass = enabled) }
        }
    }

    fun setEnableWakeWord(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(enableWakeWord = enabled) }
            voiceEngine.speak(
                text = if (enabled) {
                    "已开启语音唤醒，随时喊阿斯拉达即可说出目的地。"
                } else {
                    "已关闭语音唤醒，您仍可点击地址栏麦克风进行语音输入。"
                },
                settings = settings.value.copy(enableWakeWord = enabled),
                category = VoiceCategory.SYSTEM,
                priority = VoicePriority.NORMAL,
            )
        }
    }

    fun onWakeWordTriggered() {
        _routePlanIsError.value = false
        _routePlanStatus.value = "阿斯拉达已唤醒，请说出目的地或语音指令..."
        voiceEngine.speak(
            text = "在呢，请说出目的地。",
            settings = settings.value,
            category = VoiceCategory.SYSTEM,
            priority = VoicePriority.CRITICAL,
            ignoreMute = true,
        )
    }

    /**
     * Handles recognized speech from the search-bar microphone or wake word "阿斯拉达".
     * Supports navigation commands ("导航到XX", "去XX") and cockpit shortcuts ("标记停车", "退出导航", "静音").
     */
    fun handleVoiceUtterance(
        rawText: String,
        fromWakeWord: Boolean = false,
        onRequestPrecisionParking: (() -> Unit)? = null,
    ) {
        val cleaned = rawText.trim()
            .replace(Regex("^(你好|嗨|嘿)?[，,\\s]*(阿斯拉达|阿斯拉|阿斯兰达|阿斯达|asurada)[，,。！!\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimEnd('。', '，', '.', '!', '！', '?')

        if (cleaned.isBlank()) return

        when {
            cleaned.contains("标记停车") || cleaned.contains("记停车") || cleaned.contains("记录车位") || cleaned.contains("停车标记") -> {
                if (onRequestPrecisionParking != null) {
                    onRequestPrecisionParking()
                } else {
                    markParkingHereManually()
                }
                return
            }

            cleaned.contains("退出导航") || cleaned.contains("停止导航") || cleaned.contains("结束导航") -> {
                if (_activeNav.value != null) {
                    exitNavigation()
                    voiceEngine.speak("已结束当前导航。", settings.value, VoiceCategory.SYSTEM, VoicePriority.HIGH)
                }
                return
            }

            cleaned.contains("取消静音") || cleaned.contains("打开语音") || cleaned.contains("开启语音") -> {
                if (settings.value.isMuted) toggleMute()
                voiceEngine.speak("已恢复语音播报。", settings.value.copy(isMuted = false), VoiceCategory.SYSTEM, VoicePriority.HIGH, ignoreMute = true)
                return
            }

            cleaned.contains("静音") || cleaned.contains("关闭语音") -> {
                if (!settings.value.isMuted) toggleMute()
                _routePlanIsError.value = false
                _routePlanStatus.value = "已通过语音设为静音播报"
                return
            }

            cleaned.contains("寻车") || cleaned.contains("找车") || cleaned.contains("导航到车位") -> {
                if (parkingSpot.value != null) {
                    navigateToParkingSpot()
                } else {
                    voiceEngine.speak("当前还没有保存停车位记录。", settings.value, VoiceCategory.SYSTEM, VoicePriority.NORMAL)
                }
                return
            }
        }

        val wantsAutoStart = cleaned.contains("导航") || cleaned.startsWith("带我去") || cleaned.startsWith("我要去") || fromWakeWord
        val destination = cleaned
            .replace(Regex("^(请|帮我|给我)?(开始)?(导航去|导航到|带我去|带我到|我要去|我想去|去|到)"), "")
            .trim()
            .ifBlank { cleaned }

        _selectedTab.value = AppTab.MAP
        _searchQuery.value = destination
        _pickedDestination.value = null
        _routePlanIsError.value = false
        _routePlanStatus.value = "语音识别目的地：「$destination」"
        planRouteToDestination(queryOverride = destination, autoStartNav = wantsAutoStart)
    }

    override fun onCleared() {
        super.onCleared()
        simulationJob?.cancel()
        voiceEngine.release()
    }

    companion object {
        val DEFAULT_CALIBRATED_ORIGIN = GeoPoint(52.0372, 5.0830)
        const val DEFAULT_CALIBRATED_LABEL = "Ruiterstede 12, Nieuwegein"
    }
}

enum class SettingsSubPage {
    MAIN,
    COCKPIT_STYLE,
    VOICE_STUDIO,
    VOICE_LOGS,
}

enum class MapPickTarget {
    NONE,
    ORIGIN,
    DESTINATION,
}
