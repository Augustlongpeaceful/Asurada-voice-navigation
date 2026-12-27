package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ResolvedPlace
import com.example.model.AppTab
import com.example.model.GeoPoint
import com.example.model.ParkingMarkSource
import com.example.model.ThemeMode
import com.example.ui.screens.LogsAndSettingsScreen
import com.example.ui.screens.MapNavigationScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.theme.VoiceNavTheme
import com.example.viewmodel.MapPickTarget
import com.example.viewmodel.NavigationViewModel
import com.example.viewmodel.SettingsSubPage
import com.example.voice.VoiceCommandController
import com.example.voice.VoiceInputUiState
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Skip Android 12+ icon splash exit animation so cold start opens directly onto the map
            splashScreen.setOnExitAnimationListener { splashView ->
                splashView.remove()
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoiceNavRootApp()
        }
    }
}

@Composable
fun VoiceNavRootApp(
    viewModel: NavigationViewModel = viewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedPlaces by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val parkingSpot by viewModel.parkingSpot.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val settingsSubPage by viewModel.settingsSubPage.collectAsStateWithLifecycle()
    val selectedRoute by viewModel.selectedRoute.collectAsStateWithLifecycle()
    val plannedRoute by viewModel.plannedRoute.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeNav by viewModel.activeNav.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsStatus.collectAsStateWithLifecycle()
    val voiceLogs by viewModel.voiceLogs.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val userLocationLabel by viewModel.userLocationLabel.collectAsStateWithLifecycle()
    val isOriginCalibrated by viewModel.isOriginCalibrated.collectAsStateWithLifecycle()
    val isLocating by viewModel.isLocating.collectAsStateWithLifecycle()
    val isPlanningRoute by viewModel.isPlanningRoute.collectAsStateWithLifecycle()
    val routePlanStatus by viewModel.routePlanStatus.collectAsStateWithLifecycle()
    val routePlanIsError by viewModel.routePlanIsError.collectAsStateWithLifecycle()
    val hasLocationPermission by viewModel.hasLocationPermission.collectAsStateWithLifecycle()
    val showCarPreviewFrame by viewModel.showCarPreviewFrame.collectAsStateWithLifecycle()
    val isAddressBarAtBottom by viewModel.isAddressBarAtBottom.collectAsStateWithLifecycle()
    val mapPickTarget by viewModel.mapPickTarget.collectAsStateWithLifecycle()
    val pickedDestination by viewModel.pickedDestination.collectAsStateWithLifecycle()
    val placeSuggestions by viewModel.placeSuggestions.collectAsStateWithLifecycle()
    val isSearchingSuggestions by viewModel.isSearchingSuggestions.collectAsStateWithLifecycle()
    val liveHeadingDegrees by viewModel.liveHeadingDegrees.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val isRefiningParkingLocation by viewModel.isRefiningParkingLocation.collectAsStateWithLifecycle()

    // Automatically rotate to car head-unit landscape when navigation starts,
    // and keep screen awake during active driving navigation.
    val isNavigating = activeNav != null
    val wantCarLandscape = isNavigating && settings.enableAutoCarLandscape
    DisposableEffect(context, isNavigating, wantCarLandscape) {
        val activity = context.findActivity()
        if (isNavigating) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        activity?.requestedOrientation = if (wantCarLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            if (isNavigating) {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            if (wantCarLandscape) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val settingsClient = remember { LocationServices.getSettingsClient(context) }

    val highAccuracyRequest = remember {
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2_000L)
            .setMinUpdateIntervalMillis(1_000L)
            .setMinUpdateDistanceMeters(2f)
            .setGranularity(Granularity.GRANULARITY_FINE)
            .setWaitForAccurateLocation(true)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun fallbackToSystemLocationManager() {
        runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            )
            val best = providers
                .mapNotNull { provider -> runCatching { lm?.getLastKnownLocation(provider) }.getOrNull() }
                .minByOrNull { loc ->
                    val ageSec = ((System.currentTimeMillis() - loc.time).coerceAtLeast(0L) / 1000f)
                    loc.accuracy + ageSec * 0.5f
                }
            if (best != null) {
                viewModel.updateUserLocation(GeoPoint(best.latitude, best.longitude), best.accuracy)
            } else {
                viewModel.onLocationFailed("等待 Google 定位信号中，请确认系统定位已开启")
            }
        }.onFailure {
            viewModel.onLocationFailed("定位服务暂不可用，请重试")
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation() {
        viewModel.setLocating(true)
        fun fallbackToLastKnown() {
            runCatching {
                fusedClient.lastLocation
                    .addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            viewModel.updateUserLocation(GeoPoint(lastLoc.latitude, lastLoc.longitude), lastLoc.accuracy)
                        } else {
                            fallbackToSystemLocationManager()
                        }
                    }
                    .addOnFailureListener {
                        fallbackToSystemLocationManager()
                    }
            }.onFailure {
                fallbackToSystemLocationManager()
            }
        }

        runCatching {
            val tokenSource = CancellationTokenSource()
            val currentReq = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setGranularity(Granularity.GRANULARITY_FINE)
                .setMaxUpdateAgeMillis(5_000L)
                .build()
            fusedClient.getCurrentLocation(currentReq, tokenSource.token)
                .addOnSuccessListener { freshLoc ->
                    if (freshLoc != null) {
                        viewModel.updateUserLocation(GeoPoint(freshLoc.latitude, freshLoc.longitude), freshLoc.accuracy)
                    } else {
                        fallbackToLastKnown()
                    }
                }
                .addOnFailureListener {
                    fallbackToLastKnown()
                }
        }.onFailure {
            fallbackToLastKnown()
        }
    }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) {
        fetchCurrentLocation()
    }

    fun ensureGoogleHighAccuracyEnabled() {
        runCatching {
            val settingsReq = LocationSettingsRequest.Builder()
                .addLocationRequest(highAccuracyRequest)
                .setAlwaysShow(true)
                .build()
            settingsClient.checkLocationSettings(settingsReq)
                .addOnFailureListener { ex ->
                    if (ex is ResolvableApiException) {
                        runCatching {
                            locationSettingsLauncher.launch(
                                IntentSenderRequest.Builder(ex.resolution).build()
                            )
                        }
                    }
                }
        }
    }

    // Continuous real-time Google Play Services high-accuracy location stream (same engine as Google Maps)
    @SuppressLint("MissingPermission")
    DisposableEffect(hasLocationPermission, fusedClient) {
        if (!hasLocationPermission) {
            onDispose { }
        } else {
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val bestLoc = result.locations
                        .minByOrNull { it.accuracy }
                        ?: result.lastLocation
                        ?: return
                    viewModel.updateUserLocation(
                        point = GeoPoint(bestLoc.latitude, bestLoc.longitude),
                        accuracyMeters = bestLoc.accuracy,
                        speedMps = if (bestLoc.hasSpeed()) bestLoc.speed else null,
                        bearingDegrees = if (bestLoc.hasBearing()) bestLoc.bearing else null,
                    )
                }
            }
            runCatching {
                fusedClient.requestLocationUpdates(highAccuracyRequest, callback, Looper.getMainLooper())
            }
            onDispose {
                runCatching { fusedClient.removeLocationUpdates(callback) }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val fine = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val granted = fine || coarse
        viewModel.updateLocationPermission(granted = granted, isPrecise = fine)
        if (granted) {
            ensureGoogleHighAccuracyEnabled()
            fetchCurrentLocation()
        }
    }

    // Step 1 on launch: automatically request precise foreground location & check Google Location Accuracy
    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val granted = fine || coarse
        viewModel.updateLocationPermission(granted = granted, isPrecise = fine)
        if (granted) {
            ensureGoogleHighAccuracyEnabled()
            fetchCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            )
        }
    }

    val requestLocation: () -> Unit = {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (fine) {
            viewModel.updateLocationPermission(granted = true, isPrecise = true)
            ensureGoogleHighAccuracyEnabled()
            fetchCurrentLocation()
        } else if (coarse) {
            viewModel.updateLocationPermission(granted = true, isPrecise = false)
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            )
            fetchCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            )
        }
    }

    // High-precision burst GNSS fix for parking pushpin (targets <= 20m accuracy, max 5.5s)
    @SuppressLint("MissingPermission")
    fun requestPrecisionParkingFix() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted) {
            viewModel.markParkingHereManually()
            return
        }

        viewModel.setRefiningParkingLocation(true)
        val mainHandler = Handler(Looper.getMainLooper())
        var bestLocation: Location? = null
        var finished = false

        val burstRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 500L)
            .setMinUpdateIntervalMillis(350L)
            .setGranularity(Granularity.GRANULARITY_FINE)
            .setWaitForAccurateLocation(true)
            .setMaxUpdates(12)
            .build()

        lateinit var burstCallback: LocationCallback
        fun finishBurst() {
            if (finished) return
            finished = true
            runCatching { fusedClient.removeLocationUpdates(burstCallback) }
            val chosen = bestLocation
            if (chosen != null) {
                viewModel.markParkingWithPrecisionFix(
                    point = GeoPoint(chosen.latitude, chosen.longitude),
                    accuracyMeters = chosen.accuracy,
                    source = ParkingMarkSource.MANUAL,
                )
            } else {
                viewModel.setRefiningParkingLocation(false)
                viewModel.markParkingHereManually()
            }
        }

        val timeoutRunnable = Runnable { finishBurst() }
        burstCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (finished) return
                val candidate = result.locations.minByOrNull { it.accuracy } ?: result.lastLocation ?: return
                val currentBest = bestLocation
                if (currentBest == null || candidate.accuracy < currentBest.accuracy) {
                    bestLocation = candidate
                }
                if (candidate.accuracy <= 20f) {
                    mainHandler.removeCallbacks(timeoutRunnable)
                    finishBurst()
                }
            }
        }

        runCatching {
            fusedClient.requestLocationUpdates(burstRequest, burstCallback, Looper.getMainLooper())
            mainHandler.postDelayed(timeoutRunnable, 5_500L)
        }.onFailure {
            viewModel.setRefiningParkingLocation(false)
            viewModel.markParkingHereManually()
        }
    }

    // Voice input & wake-word ("阿斯拉达") controller with runtime RECORD_AUDIO permission handling
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingAudioAction by remember { mutableStateOf<String?>(null) }

    val voiceController = remember(context) {
        VoiceCommandController(
            context = context.applicationContext,
            onWakeWordOnly = { viewModel.onWakeWordTriggered() },
            onCommandRecognized = { text, fromWake ->
                viewModel.handleVoiceUtterance(
                    rawText = text,
                    fromWakeWord = fromWake,
                    onRequestPrecisionParking = { requestPrecisionParkingFix() },
                )
            },
        )
    }
    val voiceInputState by voiceController.state.collectAsStateWithLifecycle()

    DisposableEffect(voiceController) {
        onDispose { voiceController.destroy() }
    }
    LaunchedEffect(hasAudioPermission) {
        voiceController.setAudioPermissionGranted(hasAudioPermission)
    }
    LaunchedEffect(settings.enableWakeWord, hasAudioPermission) {
        voiceController.setWakeWordEnabled(settings.enableWakeWord && hasAudioPermission)
    }
    LaunchedEffect(ttsStatus.isSpeaking) {
        voiceController.setTtsSpeaking(ttsStatus.isSpeaking)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        voiceController.setAudioPermissionGranted(granted)
        val action = pendingAudioAction
        pendingAudioAction = null
        if (granted) {
            when (action) {
                "mic" -> voiceController.startOneShotListening()
                "wake" -> viewModel.setEnableWakeWord(true)
            }
        } else if (action == "wake") {
            viewModel.setEnableWakeWord(false)
        }
    }

    val onVoiceMicClick: () -> Unit = {
        if (voiceInputState.isListening) {
            voiceController.stopActiveListening()
        } else if (hasAudioPermission) {
            voiceController.startOneShotListening()
        } else {
            pendingAudioAction = "mic"
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val onToggleWakeWord: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.setEnableWakeWord(false)
        } else if (hasAudioPermission) {
            viewModel.setEnableWakeWord(true)
        } else {
            pendingAudioAction = "wake"
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val availableRoutes = remember(plannedRoute, viewModel.routes) {
        viewModel.allAvailableRoutes()
    }

    if (activeNav == null && selectedTab != AppTab.MAP && (selectedTab != AppTab.SETTINGS || settingsSubPage == SettingsSubPage.MAIN)) {
        BackHandler { viewModel.selectTab(AppTab.MAP) }
    }

    VoiceNavTheme(darkTheme = darkTheme, careMode = settings.enableCareMode) {
        val showChrome = activeNav == null

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showChrome) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { TabIcon(tab, selected, settings.enableCareMode) },
                                    label = { Text(tabLabel(tab)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    ScreenHost(
                        selectedTab = selectedTab,
                        settingsSubPage = settingsSubPage,
                        availableRoutes = availableRoutes,
                        selectedRoute = selectedRoute,
                        savedPlaces = savedPlaces,
                        searchQuery = searchQuery,
                        activeNav = activeNav,
                        settings = settings,
                        ttsStatus = ttsStatus,
                        voiceLogs = voiceLogs,
                        userLocation = userLocation,
                        userLocationLabel = userLocationLabel,
                        isOriginCalibrated = isOriginCalibrated,
                        isLocating = isLocating,
                        isPlanningRoute = isPlanningRoute,
                        routePlanStatus = routePlanStatus,
                        routePlanIsError = routePlanIsError,
                        hasPlannedRoute = plannedRoute != null,
                        hasLocationPermission = hasLocationPermission,
                        showCarPreviewFrame = showCarPreviewFrame,
                        isAddressBarAtBottom = isAddressBarAtBottom,
                        mapPickTarget = mapPickTarget,
                        pickedDestination = pickedDestination,
                        placeSuggestions = placeSuggestions,
                        isSearchingSuggestions = isSearchingSuggestions,
                        liveHeadingDegrees = liveHeadingDegrees,
                        parkingSpot = parkingSpot,
                        isRefiningParkingLocation = isRefiningParkingLocation,
                        voiceInputState = voiceInputState,
                        visionState = visionState,
                        darkTheme = darkTheme,
                        viewModel = viewModel,
                        requestLocation = requestLocation,
                        requestPrecisionParkingFix = { requestPrecisionParkingFix() },
                        onVoiceMicClick = onVoiceMicClick,
                        onToggleWakeWord = onToggleWakeWord,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (showChrome) {
                            CompactBottomNavBar(
                                selectedTab = selectedTab,
                                careMode = settings.enableCareMode,
                                onSelectTab = viewModel::selectTab,
                            )
                        }
                    },
                ) { innerPadding ->
                    ScreenHost(
                        selectedTab = selectedTab,
                        settingsSubPage = settingsSubPage,
                        availableRoutes = availableRoutes,
                        selectedRoute = selectedRoute,
                        savedPlaces = savedPlaces,
                        searchQuery = searchQuery,
                        activeNav = activeNav,
                        settings = settings,
                        ttsStatus = ttsStatus,
                        voiceLogs = voiceLogs,
                        userLocation = userLocation,
                        userLocationLabel = userLocationLabel,
                        isOriginCalibrated = isOriginCalibrated,
                        isLocating = isLocating,
                        isPlanningRoute = isPlanningRoute,
                        routePlanStatus = routePlanStatus,
                        routePlanIsError = routePlanIsError,
                        hasPlannedRoute = plannedRoute != null,
                        hasLocationPermission = hasLocationPermission,
                        showCarPreviewFrame = showCarPreviewFrame,
                        isAddressBarAtBottom = isAddressBarAtBottom,
                        mapPickTarget = mapPickTarget,
                        pickedDestination = pickedDestination,
                        placeSuggestions = placeSuggestions,
                        isSearchingSuggestions = isSearchingSuggestions,
                        liveHeadingDegrees = liveHeadingDegrees,
                        parkingSpot = parkingSpot,
                        isRefiningParkingLocation = isRefiningParkingLocation,
                        voiceInputState = voiceInputState,
                        visionState = visionState,
                        darkTheme = darkTheme,
                        viewModel = viewModel,
                        requestLocation = requestLocation,
                        requestPrecisionParkingFix = { requestPrecisionParkingFix() },
                        onVoiceMicClick = onVoiceMicClick,
                        onToggleWakeWord = onToggleWakeWord,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenHost(
    selectedTab: AppTab,
    settingsSubPage: SettingsSubPage,
    availableRoutes: List<com.example.model.DemoRoute>,
    selectedRoute: com.example.model.DemoRoute,
    savedPlaces: List<com.example.model.SavedPlace>,
    searchQuery: String,
    activeNav: com.example.model.ActiveNavState?,
    settings: com.example.model.VoiceSettings,
    ttsStatus: com.example.model.TtsStatus,
    voiceLogs: List<com.example.model.VoiceLogEntry>,
    userLocation: GeoPoint?,
    userLocationLabel: String,
    isOriginCalibrated: Boolean,
    isLocating: Boolean,
    isPlanningRoute: Boolean,
    routePlanStatus: String?,
    routePlanIsError: Boolean,
    hasPlannedRoute: Boolean,
    hasLocationPermission: Boolean,
    showCarPreviewFrame: Boolean,
    isAddressBarAtBottom: Boolean,
    mapPickTarget: MapPickTarget,
    pickedDestination: ResolvedPlace?,
    placeSuggestions: List<com.example.data.PlaceSuggestion>,
    isSearchingSuggestions: Boolean,
    liveHeadingDegrees: Float?,
    parkingSpot: com.example.model.ParkingSpot?,
    isRefiningParkingLocation: Boolean,
    voiceInputState: VoiceInputUiState,
    visionState: com.example.model.VisionState,
    darkTheme: Boolean,
    viewModel: NavigationViewModel,
    requestLocation: () -> Unit,
    requestPrecisionParkingFix: () -> Unit,
    onVoiceMicClick: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        when (selectedTab) {
            AppTab.MAP -> MapNavigationScreen(
                routes = availableRoutes,
                selectedRoute = selectedRoute,
                savedPlaces = savedPlaces,
                searchQuery = searchQuery,
                activeNav = activeNav,
                settings = settings,
                ttsStatus = ttsStatus,
                userLocation = userLocation,
                userLocationLabel = userLocationLabel,
                isOriginCalibrated = isOriginCalibrated,
                isLocating = isLocating,
                isPlanningRoute = isPlanningRoute,
                routePlanStatus = routePlanStatus,
                routePlanIsError = routePlanIsError,
                hasPlannedRoute = hasPlannedRoute,
                hasLocationPermission = hasLocationPermission,
                isDarkTheme = darkTheme,
                showCarPreviewFrame = showCarPreviewFrame,
                isAddressBarAtBottom = isAddressBarAtBottom,
                mapPickTarget = mapPickTarget,
                pickedDestination = pickedDestination,
                parkingSpot = parkingSpot,
                onToggleCarPreviewFrame = viewModel::toggleCarPreviewFrame,
                onToggleAddressBarPosition = viewModel::toggleAddressBarPosition,
                onSetMapPickTarget = viewModel::setMapPickTarget,
                onMapTapPicked = viewModel::onMapTapPicked,
                onSearchChange = viewModel::updateSearchQuery,
                onPlanDestination = { query -> viewModel.planRouteToDestination(query) },
                onDismissPlanStatus = viewModel::clearRoutePlanStatus,
                onTogglePinSavedPlace = viewModel::togglePinSavedPlace,
                onRemoveSavedPlace = viewModel::removeSavedPlace,
                onClearHistoryPlaces = viewModel::clearHistoryPlaces,
                onCalibrateOriginAddress = viewModel::calibrateOriginByAddress,
                onCalibrateOriginPoint = { point -> viewModel.calibrateOriginByPoint(point) },
                onRestoreLiveGps = viewModel::restoreLiveGpsOrigin,
                onSelectRoute = viewModel::selectRoute,
                onStartNav = viewModel::startNavigationFromBar,
                onToggleNavMode = viewModel::toggleActiveNavMode,
                onExitNav = viewModel::exitNavigation,
                onTogglePlayPause = viewModel::togglePlayPause,
                onCycleSpeed = viewModel::cyclePlaybackSpeed,
                onSkipNext = viewModel::skipToNextIntersection,
                onToggleMute = viewModel::toggleMute,
                onCycleTheme = viewModel::cycleThemeMode,
                onRequestLocation = requestLocation,
                onMapLocationDetected = viewModel::updateUserLocation,
                onOpenVoiceStudio = { viewModel.openSettingsSubPage(SettingsSubPage.VOICE_STUDIO) },
                onMarkParkingHere = requestPrecisionParkingFix,
                onUpdateParkingNote = viewModel::updateParkingNote,
                onClearParkingSpot = viewModel::clearParkingSpot,
                onNavigateToParking = viewModel::navigateToParkingSpot,
                isRefiningParkingLocation = isRefiningParkingLocation,
                onRefineParkingLocation = requestPrecisionParkingFix,
                voiceInputState = voiceInputState,
                onVoiceMicClick = onVoiceMicClick,
                onToggleWakeWord = onToggleWakeWord,
                placeSuggestions = placeSuggestions,
                isSearchingSuggestions = isSearchingSuggestions,
                onSelectPlaceSuggestion = viewModel::selectPlaceSuggestion,
                liveHeadingDegrees = liveHeadingDegrees,
            )

            AppTab.VISION -> VisionScreen(
                visionState = visionState,
                onLightDetected = viewModel::onCameraLightResult,
                onSignsDetected = viewModel::onCameraSignsDetected,
                onApplyCorrection = { sign -> viewModel.applyRoadSignCorrection(sign, announce = true) },
                onToggleAutoApply = viewModel::setAutoApplyCorrection,
                onToggleCameraVoice = viewModel::setCameraVoiceAlerts,
                onClearCorrections = viewModel::clearAppliedCorrections,
                onSpeakSign = viewModel::speakPreview,
            )

            AppTab.SETTINGS -> LogsAndSettingsScreen(
                settings = settings,
                ttsStatus = ttsStatus,
                logs = voiceLogs,
                activeSubPage = settingsSubPage,
                onOpenSubPage = viewModel::openSettingsSubPage,
                onToggleCareMode = viewModel::setCareMode,
                onSelectTheme = viewModel::setThemeMode,
                onSelectMapStyle = viewModel::setMapStyle,
                onSelectVehicleIcon = viewModel::setVehicleIconStyle,
                onSelectVoicePack = viewModel::setVoicePack,
                onPreviewVoicePack = viewModel::previewVoicePack,
                onToggleTrafficOverlay = viewModel::setShowTrafficOverlay,
                onToggleAutoCarLandscape = viewModel::setAutoCarLandscape,
                parkingSpot = parkingSpot,
                onToggleAutoParkingMark = viewModel::setAutoParkingMark,
                onToggleQuickDestChips = viewModel::setShowQuickDestinationChips,
                onToggleRoutePreviewCards = viewModel::setShowRoutePreviewCards,
                onToggleMapCompass = viewModel::setShowMapCompass,
                onToggleWakeWord = onToggleWakeWord,
                onSelectBroadcastDensity = viewModel::setBroadcastDensity,
                onSelectMinBroadcastInterval = viewModel::setMinBroadcastIntervalSec,
                onSelectPersona = viewModel::setPersona,
                onSpeechRateChange = viewModel::setSpeechRate,
                onSpeechPitchChange = viewModel::setSpeechPitch,
                onToggleTrafficLightVoice = viewModel::setTrafficLightVoice,
                onSelectWarnSeconds = viewModel::setTrafficLightWarnSeconds,
                onToggleGreenGo = viewModel::setGreenGoAlert,
                onToggleLaneVoice = viewModel::setLaneGuidanceVoice,
                onToggleAdvancePreview = viewModel::setAdvancePreview,
                onSelectAdvanceDistance = viewModel::setAdvanceDistance,
                onToggleCameraAlert = viewModel::setCameraAlert,
                onToggleChime = viewModel::setChimeTone,
                onPreviewSpeech = viewModel::speakPreview,
                onReplayLog = viewModel::replayLog,
                onClearLogs = viewModel::clearLogs,
            )
        }
    }
}

@Composable
private fun CompactBottomNavBar(
    selectedTab: AppTab,
    careMode: Boolean,
    onSelectTab: (AppTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (careMode) 60.dp else 52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 3.dp)
                            .testTag("nav_tab_${tab.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (careMode) 56.dp else 48.dp)
                                .height(if (careMode) 30.dp else 26.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        Color.Transparent
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            TabIcon(
                                tab = tab,
                                selected = selected,
                                careMode = careMode,
                                tint = contentColor,
                            )
                        }
                        Text(
                            text = tabLabel(tab),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (careMode) 12.sp else 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(
    tab: AppTab,
    selected: Boolean,
    careMode: Boolean,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
) {
    val icon = when (tab) {
        AppTab.MAP -> if (selected) Icons.Rounded.Map else Icons.Outlined.Map
        AppTab.VISION -> if (selected) Icons.Rounded.CameraAlt else Icons.Outlined.CameraAlt
        AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
    Icon(
        imageVector = icon,
        contentDescription = tabLabel(tab),
        tint = tint,
        modifier = Modifier.size(if (careMode) 24.dp else 20.dp),
    )
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.MAP -> stringResource(R.string.tab_map)
    AppTab.VISION -> stringResource(R.string.tab_vision)
    AppTab.SETTINGS -> stringResource(R.string.tab_settings)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
