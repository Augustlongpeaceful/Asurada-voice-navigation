package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.ResolvedPlace
import com.example.model.ActiveNavState
import com.example.model.DemoRoute
import com.example.model.GeoPoint
import com.example.model.MapStyleOption
import com.example.model.ParkingSpot
import com.example.model.TrafficLevel
import com.example.model.TrafficLightPhase
import com.example.model.VehicleIconStyle
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.util.MapsConfig
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import kotlin.math.roundToInt
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState

/**
 * Renders the live Google Maps SDK map when MAPS_API_KEY is configured,
 * and seamlessly falls back to a crisp, interactive automotive vector navigation map otherwise.
 */
@Composable
fun NavigationMapSurface(
    route: DemoRoute,
    activeNav: ActiveNavState?,
    userLocation: GeoPoint?,
    hasLocationPermission: Boolean,
    isDarkTheme: Boolean,
    mapStyle: MapStyleOption,
    showTrafficOverlay: Boolean,
    focusTrigger: Int,
    modifier: Modifier = Modifier,
    isCarSplitLayout: Boolean = false,
    useLightweightPreview: Boolean = false,
    hasPlannedRoute: Boolean = false,
    isOriginCalibrated: Boolean = false,
    isAddressBarAtBottom: Boolean = false,
    pickedDestination: ResolvedPlace? = null,
    parkingSpot: ParkingSpot? = null,
    focusParkingTrigger: Int = 0,
    isNorthUpMode: Boolean = false,
    compassToggleSeq: Int = 0,
    headingDegrees: Float = 0f,
    vehicleIconStyle: VehicleIconStyle = VehicleIconStyle.ASURADA,
    onMapLocationDetected: (GeoPoint) -> Unit = {},
    onMapClick: (GeoPoint) -> Unit = {},
    onPoiClick: (String, GeoPoint) -> Unit = { _, _ -> },
    onMapLongClick: (GeoPoint) -> Unit = {},
) {
    if (MapsConfig.isGoogleMapsConfigured && !useLightweightPreview) {
        RealGoogleMapView(
            route = route,
            activeNav = activeNav,
            userLocation = userLocation,
            hasLocationPermission = hasLocationPermission,
            isDarkTheme = isDarkTheme,
            mapStyle = mapStyle,
            showTrafficOverlay = showTrafficOverlay,
            focusTrigger = focusTrigger,
            isCarSplitLayout = isCarSplitLayout,
            hasPlannedRoute = hasPlannedRoute,
            isOriginCalibrated = isOriginCalibrated,
            isAddressBarAtBottom = isAddressBarAtBottom,
            pickedDestination = pickedDestination,
            parkingSpot = parkingSpot,
            focusParkingTrigger = focusParkingTrigger,
            isNorthUpMode = isNorthUpMode,
            compassToggleSeq = compassToggleSeq,
            headingDegrees = headingDegrees,
            vehicleIconStyle = vehicleIconStyle,
            onMapLocationDetected = onMapLocationDetected,
            onMapClick = onMapClick,
            onPoiClick = onPoiClick,
            onMapLongClick = onMapLongClick,
            modifier = modifier,
        )
    } else {
        VectorFallbackNavMap(
            route = route,
            activeNav = activeNav,
            userLocation = userLocation,
            isDarkTheme = isDarkTheme,
            showTrafficOverlay = showTrafficOverlay,
            pickedDestination = pickedDestination,
            parkingSpot = parkingSpot,
            vehicleIconStyle = vehicleIconStyle,
            onMapClick = onMapClick,
            modifier = modifier,
        )
    }
}

@Composable
private fun RealGoogleMapView(
    route: DemoRoute,
    activeNav: ActiveNavState?,
    userLocation: GeoPoint?,
    hasLocationPermission: Boolean,
    isDarkTheme: Boolean,
    mapStyle: MapStyleOption,
    showTrafficOverlay: Boolean,
    focusTrigger: Int,
    isCarSplitLayout: Boolean,
    hasPlannedRoute: Boolean,
    isOriginCalibrated: Boolean,
    isAddressBarAtBottom: Boolean,
    pickedDestination: ResolvedPlace?,
    parkingSpot: ParkingSpot?,
    focusParkingTrigger: Int,
    isNorthUpMode: Boolean,
    compassToggleSeq: Int,
    headingDegrees: Float,
    vehicleIconStyle: VehicleIconStyle,
    onMapLocationDetected: (GeoPoint) -> Unit,
    onMapClick: (GeoPoint) -> Unit,
    onPoiClick: (String, GeoPoint) -> Unit,
    onMapLongClick: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val startPoint = userLocation ?: route.waypoints.firstOrNull() ?: GeoPoint(52.0372, 5.0830)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(startPoint.lat, startPoint.lng), 15.0f)
    }
    var isMapLoaded by remember { mutableStateOf(false) }
    var hasCenteredOnInitialGps by remember { mutableStateOf(false) }

    val navVehicleSizePx = with(density) { 82.dp.roundToPx() }
    val idleVehicleSizePx = with(density) { 68.dp.roundToPx() }
    val parkingPinSizePx = with(density) { 46.dp.roundToPx() }

    val parkingPinIcon: BitmapDescriptor? = remember(parkingPinSizePx, isMapLoaded) {
        if (!isMapLoaded) return@remember null
        runCatching {
            BitmapDescriptorFactory.fromBitmap(createParkingPinBitmap(parkingPinSizePx))
        }.getOrNull()
    }

    val navVehicleIcon: BitmapDescriptor? = remember(vehicleIconStyle, navVehicleSizePx, isMapLoaded) {
        if (!isMapLoaded) return@remember null
        runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, vehicleIconStyle.drawableRes())
                ?: return@runCatching null
            val scaled = Bitmap.createScaledBitmap(raw, navVehicleSizePx, navVehicleSizePx, true)
            if (scaled !== raw) raw.recycle()
            BitmapDescriptorFactory.fromBitmap(scaled)
        }.getOrNull()
    }

    val idleVehicleIcon: BitmapDescriptor? = remember(vehicleIconStyle, idleVehicleSizePx, isMapLoaded) {
        if (!isMapLoaded) return@remember null
        runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, vehicleIconStyle.drawableRes())
                ?: return@runCatching null
            val scaled = Bitmap.createScaledBitmap(raw, idleVehicleSizePx, idleVehicleSizePx, true)
            if (scaled !== raw) raw.recycle()
            BitmapDescriptorFactory.fromBitmap(scaled)
        }.getOrNull()
    }

    // Smooth camera follow during active navigation (respects North-Up vs Heading-Up toggle)
    LaunchedEffect(activeNav?.currentPosition, activeNav?.bearingDegrees, isNorthUpMode, isMapLoaded) {
        if (!isMapLoaded) return@LaunchedEffect
        activeNav?.let { nav ->
            val target = CameraPosition.Builder()
                .target(LatLng(nav.currentPosition.lat, nav.currentPosition.lng))
                .zoom(17.2f)
                .tilt(if (isNorthUpMode) 0f else 52f)
                .bearing(if (isNorthUpMode) 0f else nav.bearingDegrees)
                .build()
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newCameraPosition(target),
                    durationMs = 280,
                )
            }
        }
    }

    // Center once on the user's first live GPS fix, or whenever a calibrated origin changes
    LaunchedEffect(userLocation, isOriginCalibrated, isMapLoaded) {
        val loc = userLocation
        val shouldCenter = isMapLoaded && activeNav == null && loc != null && !hasPlannedRoute &&
            (isOriginCalibrated || !hasCenteredOnInitialGps)
        if (shouldCenter) {
            hasCenteredOnInitialGps = true
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(loc.lat, loc.lng),
                        16.0f,
                    ),
                    durationMs = 450,
                )
            }
        }
    }

    // Always re-center on user's position when user explicitly taps Locate
    LaunchedEffect(focusTrigger, isMapLoaded) {
        val loc = userLocation
        if (isMapLoaded && activeNav == null && focusTrigger > 0 && loc != null) {
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(loc.lat, loc.lng),
                        16.0f,
                    ),
                    durationMs = 450,
                )
            }
        }
    }

    // Smoothly focus camera onto the saved parking spot when user taps "看车位"
    LaunchedEffect(focusParkingTrigger, isMapLoaded) {
        val spot = parkingSpot
        if (isMapLoaded && activeNav == null && focusParkingTrigger > 0 && spot != null) {
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(spot.position.lat, spot.position.lng),
                        18.0f,
                    ),
                    durationMs = 500,
                )
            }
        }
    }

    // Toggle camera orientation cleanly between North-Up (0 deg) and Heading-Up (travel direction straight up)
    LaunchedEffect(compassToggleSeq, isMapLoaded) {
        if (isMapLoaded && compassToggleSeq > 0) {
            val current = cameraPositionState.position
            val targetBearing = if (isNorthUpMode) {
                0f
            } else {
                activeNav?.bearingDegrees ?: headingDegrees
            }
            val targetTilt = when {
                isNorthUpMode -> 0f
                activeNav != null -> 52f
                else -> 32f
            }
            val targetLatLng = activeNav?.currentPosition?.let { LatLng(it.lat, it.lng) }
                ?: userLocation?.let { LatLng(it.lat, it.lng) }
                ?: current.target
            val updatedPos = CameraPosition.Builder(current)
                .target(targetLatLng)
                .bearing(targetBearing)
                .tilt(targetTilt)
                .build()
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newCameraPosition(updatedPos),
                    durationMs = 420,
                )
            }
        }
    }

    // Fit full route cleanly when a destination route is planned or switched
    LaunchedEffect(route.id, activeNav == null, hasPlannedRoute, isMapLoaded) {
        if (isMapLoaded && activeNav == null && route.waypoints.size >= 2 && (hasPlannedRoute || userLocation == null)) {
            val builder = LatLngBounds.Builder()
            route.waypoints.forEach { builder.include(LatLng(it.lat, it.lng)) }
            runCatching {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngBounds(builder.build(), 100),
                    durationMs = 450,
                )
            }
        }
    }

    GoogleMap(
        modifier = modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        mapColorScheme = if (isDarkTheme) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
        contentPadding = when {
            isCarSplitLayout -> PaddingValues(start = 312.dp, top = 76.dp, end = 24.dp, bottom = 52.dp)
            activeNav != null -> PaddingValues(top = 240.dp, bottom = 160.dp, start = 12.dp, end = 12.dp)
            isAddressBarAtBottom -> PaddingValues(top = 152.dp, bottom = 256.dp, start = 16.dp, end = 16.dp)
            else -> PaddingValues(top = 256.dp, bottom = 152.dp, start = 16.dp, end = 16.dp)
        },
        onMapLoaded = { isMapLoaded = true },
        onMyLocationClick = { loc ->
            onMapLocationDetected(GeoPoint(loc.latitude, loc.longitude))
        },
        onMapClick = { latLng ->
            if (activeNav == null) {
                onMapClick(GeoPoint(latLng.latitude, latLng.longitude))
            }
        },
        onPOIClick = { poi ->
            if (activeNav == null) {
                val cleanName = poi.name.replace("\n", " ").trim()
                onPoiClick(cleanName, GeoPoint(poi.latLng.latitude, poi.latLng.longitude))
            }
        },
        onMapLongClick = { latLng ->
            if (activeNav == null) {
                onMapLongClick(GeoPoint(latLng.latitude, latLng.longitude))
            }
        },
        properties = MapProperties(
            isMyLocationEnabled = hasLocationPermission,
            isTrafficEnabled = showTrafficOverlay,
            mapType = when (mapStyle) {
                MapStyleOption.STANDARD -> MapType.NORMAL
                MapStyleOption.SATELLITE -> MapType.HYBRID
            },
        ),
        uiSettings = MapUiSettings(
            compassEnabled = false,
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            mapToolbarEnabled = false,
        ),
    ) {
        // Show user's selected vehicle marker at their live or custom starting position when idle
        if (userLocation != null && activeNav == null) {
            Marker(
                state = rememberUpdatedMarkerState(LatLng(userLocation.lat, userLocation.lng)),
                title = if (isOriginCalibrated) "自定义出发点 · ${vehicleIconStyle.label}" else "实时位置 · ${vehicleIconStyle.label}",
                snippet = "点击上方出发点栏可自定义或恢复实时位置",
                anchor = Offset(0.5f, 0.5f),
                flat = true,
                zIndex = 8f,
                icon = idleVehicleIcon ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
            )
        }
        // Highlight tapped destination pin before starting navigation
        if (pickedDestination != null && activeNav == null) {
            Marker(
                state = rememberUpdatedMarkerState(
                    LatLng(pickedDestination.point.lat, pickedDestination.point.lng)
                ),
                title = pickedDestination.displayName,
                snippet = "已选目的地（点击「开始导航」即可出发）",
                zIndex = 9f,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
            )
        }
        // Saved automatic or manual parking spot pushpin ("图钉") + <=20m precision radius circle
        if (parkingSpot != null) {
            val parkLatLng = LatLng(parkingSpot.position.lat, parkingSpot.position.lng)
            val radiusMeters = (parkingSpot.accuracyMeters ?: 18f).coerceIn(6f, 20f).toDouble()
            Circle(
                center = parkLatLng,
                radius = radiusMeters,
                fillColor = Color(0xFF2563EB).copy(alpha = 0.16f),
                strokeColor = Color(0xFF2563EB).copy(alpha = 0.62f),
                strokeWidth = 3f,
                zIndex = 8.5f,
            )
            val snippetText = buildString {
                append(parkingSpot.source.label)
                parkingSpot.accuracyMeters?.let {
                    append(" · 精度 ±${it.toInt().coerceAtLeast(1)}m")
                }
                if (parkingSpot.floorOrNote.isNotBlank()) {
                    append(" · ")
                    append(parkingSpot.floorOrNote)
                }
            }
            Marker(
                state = rememberUpdatedMarkerState(parkLatLng),
                title = "停车图钉 · ${parkingSpot.addressLabel}",
                snippet = snippetText,
                anchor = Offset(0.5f, 0.98f),
                zIndex = 9.5f,
                icon = parkingPinIcon ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE),
            )
        }
        // Draw route segments colored by traffic congestion level
        for (i in 0 until route.waypoints.lastIndex) {
            val a = route.waypoints[i]
            val b = route.waypoints[i + 1]
            val level = route.segmentLevels.getOrNull(i) ?: TrafficLevel.SMOOTH
            val segColor = when {
                !showTrafficOverlay -> NavPrimaryBlue
                level == TrafficLevel.CONGESTED -> SignalRed
                level == TrafficLevel.SLOW -> SignalAmber
                else -> SignalGreen
            }
            Polyline(
                points = listOf(LatLng(a.lat, a.lng), LatLng(b.lat, b.lng)),
                color = segColor,
                width = 16f,
            )
        }

        // Real speed camera markers along the route
        route.cameras.forEach { cam ->
            val pos = cam.position ?: return@forEach
            Marker(
                state = rememberUpdatedMarkerState(LatLng(pos.lat, pos.lng)),
                title = cam.title,
                snippet = "${cam.description}（限速 ${cam.speedLimitKmh} km/h）",
                zIndex = 7.5f,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE),
            )
        }

        // Traffic light markers
        route.trafficLights.forEach { tl ->
            val activeUpcoming = activeNav?.upcomingTrafficLight?.takeIf { it.id == tl.id }
            val hue = when {
                activeUpcoming != null && activeUpcoming.hasLiveCountdown -> {
                    when (activeUpcoming.currentPhase) {
                        TrafficLightPhase.RED -> BitmapDescriptorFactory.HUE_RED
                        TrafficLightPhase.YELLOW -> BitmapDescriptorFactory.HUE_ORANGE
                        TrafficLightPhase.GREEN -> BitmapDescriptorFactory.HUE_GREEN
                    }
                }
                activeUpcoming != null -> BitmapDescriptorFactory.HUE_YELLOW
                else -> BitmapDescriptorFactory.HUE_AZURE
            }
            Marker(
                state = rememberUpdatedMarkerState(LatLng(tl.position.lat, tl.position.lng)),
                title = tl.name,
                snippet = if (tl.hasLiveCountdown) "红绿灯监控点" else "前方红绿灯 · 请注意观察",
                icon = BitmapDescriptorFactory.defaultMarker(hue),
            )
        }

        // Origin marker
        val origin = route.waypoints.firstOrNull()
        if (origin != null) {
            Marker(
                state = rememberUpdatedMarkerState(LatLng(origin.lat, origin.lng)),
                title = route.originName,
                snippet = "起点",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN),
            )
        }

        // Destination marker
        val dest = route.waypoints.lastOrNull()
        if (dest != null) {
            Marker(
                state = rememberUpdatedMarkerState(LatLng(dest.lat, dest.lng)),
                title = route.destName,
                snippet = "终点",
            )
        }

        // Moving rotatable top-down ego vehicle marker during active navigation
        activeNav?.let { nav ->
            Marker(
                state = rememberUpdatedMarkerState(
                    LatLng(nav.currentPosition.lat, nav.currentPosition.lng)
                ),
                title = vehicleIconStyle.label,
                anchor = Offset(0.5f, 0.5f),
                rotation = nav.bearingDegrees,
                flat = true,
                zIndex = 10f,
                icon = navVehicleIcon ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN),
            )
        }
    }
}

/**
 * High-contrast automotive vector map canvas used when MAPS_API_KEY is not configured yet.
 * Visualizes roads, city blocks, parks, congestion-colored route polyline, traffic lights,
 * camera markers, and animated rotating top-down vehicle sprite.
 */
@Composable
private fun VectorFallbackNavMap(
    route: DemoRoute,
    activeNav: ActiveNavState?,
    userLocation: GeoPoint?,
    isDarkTheme: Boolean,
    showTrafficOverlay: Boolean,
    pickedDestination: ResolvedPlace?,
    parkingSpot: ParkingSpot?,
    vehicleIconStyle: VehicleIconStyle,
    onMapClick: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vehicleBitmap: ImageBitmap? = remember(vehicleIconStyle, context) {
        runCatching {
            BitmapFactory.decodeResource(context.resources, vehicleIconStyle.drawableRes())?.asImageBitmap()
        }.getOrNull()
    }
    val infinite = rememberInfiniteTransition(label = "map_pulse")
    val pulseRadius by infinite.animateFloat(
        initialValue = 16f,
        targetValue = 36f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val dashOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -32f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "dash",
    )

    val landColor = if (isDarkTheme) Color(0xFF0D1727) else Color(0xFFEDF1F7)
    val blockColor = if (isDarkTheme) Color(0xFF142238) else Color(0xFFE1E8F2)
    val parkColor = if (isDarkTheme) Color(0xFF102A28) else Color(0xFFD6F0E3)
    val waterColor = if (isDarkTheme) Color(0xFF0B2545) else Color(0xFFCDE6FD)
    val minorRoadColor = if (isDarkTheme) Color(0xFF1E3250) else Color(0xFFFFFFFF)
    val majorRoadColor = if (isDarkTheme) Color(0xFF284166) else Color(0xFFFDFEFE)

    val tapModifier = modifier
        .fillMaxSize()
        .pointerInput(route.waypoints, activeNav, onMapClick) {
            detectTapGestures { offset ->
                if (activeNav != null) return@detectTapGestures
                val pts = route.waypoints
                if (pts.size < 2) return@detectTapGestures
                val minLat = pts.minOf { it.lat }
                val maxLat = pts.maxOf { it.lat }
                val minLng = pts.minOf { it.lng }
                val maxLng = pts.maxOf { it.lng }
                val latSpan = (maxLat - minLat).coerceAtLeast(0.004)
                val lngSpan = (maxLng - minLng).coerceAtLeast(0.004)
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val padX = w * 0.14f
                val topPad = h * 0.19f
                val bottomPad = h * 0.29f
                val drawW = (w - padX * 2f).coerceAtLeast(80f)
                val drawH = (h - topPad - bottomPad).coerceAtLeast(120f)
                val nx = ((offset.x - padX) / drawW).toDouble()
                val ny = ((offset.y - topPad) / drawH).toDouble()
                val lng = minLng + nx * lngSpan
                val lat = minLat + (1.0 - ny) * latSpan
                onMapClick(GeoPoint(lat, lng))
            }
        }

    Canvas(modifier = tapModifier) {
        val w = size.width
        val h = size.height

        // Base land
        drawRect(color = landColor)

        // Subtle urban city grid & decorative blocks
        val gridCols = 6
        val gridRows = 10
        val cellW = w / gridCols
        val cellH = h / gridRows

        // Decorative river diagonal
        val riverPath = Path().apply {
            moveTo(-w * 0.1f, h * 0.78f)
            cubicTo(w * 0.25f, h * 0.72f, w * 0.65f, h * 0.88f, w * 1.1f, h * 0.68f)
        }
        drawPath(riverPath, color = waterColor, style = Stroke(width = 48.dp.toPx(), cap = StrokeCap.Round))

        for (r in 0 until gridRows) {
            for (c in 0 until gridCols) {
                val isPark = (r == 1 && c == 4) || (r == 6 && c == 1) || (r == 3 && c == 0)
                val fill = if (isPark) parkColor else blockColor
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(c * cellW + 10.dp.toPx(), r * cellH + 10.dp.toPx()),
                    size = Size(cellW - 20.dp.toPx(), cellH - 20.dp.toPx()),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                )
            }
        }

        // Minor road grid lines
        for (c in 0..gridCols) {
            val x = c * cellW
            drawLine(minorRoadColor, Offset(x, 0f), Offset(x, h), strokeWidth = 5.dp.toPx())
        }
        for (r in 0..gridRows) {
            val y = r * cellH
            drawLine(minorRoadColor, Offset(0f, y), Offset(w, y), strokeWidth = 5.dp.toPx())
        }

        // Two major arterial roads
        drawLine(majorRoadColor, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 12.dp.toPx())
        drawLine(majorRoadColor, Offset(0f, h * 0.52f), Offset(w, h * 0.52f), strokeWidth = 12.dp.toPx())

        // Project route waypoints nicely inside the viewport with generous safe margins
        val pts = route.waypoints
        if (pts.size < 2) return@Canvas

        val minLat = pts.minOf { it.lat }
        val maxLat = pts.maxOf { it.lat }
        val minLng = pts.minOf { it.lng }
        val maxLng = pts.maxOf { it.lng }
        val latSpan = (maxLat - minLat).coerceAtLeast(0.004)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.004)

        val padX = w * 0.14f
        val topPad = if (activeNav != null) h * 0.30f else h * 0.19f
        val bottomPad = if (activeNav != null) h * 0.24f else h * 0.29f
        val drawW = (w - padX * 2f).coerceAtLeast(80f)
        val drawH = (h - topPad - bottomPad).coerceAtLeast(120f)

        fun project(p: GeoPoint): Offset {
            val nx = ((p.lng - minLng) / lngSpan).toFloat()
            val ny = (1.0 - (p.lat - minLat) / latSpan).toFloat()
            return Offset(padX + nx * drawW, topPad + ny * drawH)
        }

        val screenPts = pts.map { project(it) }

        // Outer road casing for route polyline
        val fullPath = Path().apply {
            moveTo(screenPts.first().x, screenPts.first().y)
            for (i in 1 until screenPts.size) {
                lineTo(screenPts[i].x, screenPts[i].y)
            }
        }
        drawPath(
            path = fullPath,
            color = Color(0xFF0A2A66).copy(alpha = if (isDarkTheme) 0.9f else 0.32f),
            style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Congestion-colored route segments
        for (i in 0 until screenPts.lastIndex) {
            val level = route.segmentLevels.getOrNull(i) ?: TrafficLevel.SMOOTH
            val segColor = when {
                !showTrafficOverlay -> NavPrimaryBlue
                level == TrafficLevel.CONGESTED -> SignalRed
                level == TrafficLevel.SLOW -> SignalAmber
                else -> SignalGreen
            }
            drawLine(
                color = segColor,
                start = screenPts[i],
                end = screenPts[i + 1],
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Animated flow chevrons / dashes along route
        drawPath(
            path = fullPath,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 20f), dashOffset),
            ),
        )

        // Camera alert indicators
        route.cameras.forEach { cam ->
            val (camPos, _) = com.example.data.DemoRoutesCatalog.interpolate(pts, cam.routeProgress)
            val cPt = project(camPos)
            drawCircle(color = SignalAmber, radius = 9.dp.toPx(), center = cPt)
            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = cPt)
        }

        // Traffic light markers along route
        route.trafficLights.forEach { tl ->
            val pt = project(tl.position)
            val isUpcoming = activeNav?.upcomingTrafficLight?.id == tl.id
            val tlColor = if (isUpcoming) {
                when (activeNav.upcomingTrafficLight.currentPhase) {
                    TrafficLightPhase.RED -> SignalRed
                    TrafficLightPhase.YELLOW -> SignalAmber
                    TrafficLightPhase.GREEN -> SignalGreen
                }
            } else {
                Color(0xFF334155)
            }

            if (isUpcoming) {
                drawCircle(
                    color = tlColor.copy(alpha = 0.25f),
                    radius = (pulseRadius * 0.85f).dp.toPx().coerceAtMost(32.dp.toPx()),
                    center = pt,
                )
            }
            drawCircle(color = Color.White, radius = 11.dp.toPx(), center = pt)
            drawCircle(color = tlColor, radius = 8.dp.toPx(), center = pt)
        }

        // Origin & Destination markers
        val originPt = screenPts.first()
        val destPt = screenPts.last()
        drawCircle(color = Color.White, radius = 9.dp.toPx(), center = originPt)
        drawCircle(color = NavPrimaryBlue, radius = 6.dp.toPx(), center = originPt)

        drawCircle(color = SignalRed.copy(alpha = 0.25f), radius = 18.dp.toPx(), center = destPt)
        drawCircle(color = Color.White, radius = 10.dp.toPx(), center = destPt)
        drawCircle(color = SignalRed, radius = 7.dp.toPx(), center = destPt)

        // Highlight tapped destination pin on vector fallback map too
        if (pickedDestination != null && activeNav == null) {
            val tappedPt = project(pickedDestination.point)
            drawCircle(color = SignalRed.copy(alpha = 0.28f), radius = 22.dp.toPx(), center = tappedPt)
            drawCircle(color = Color.White, radius = 12.dp.toPx(), center = tappedPt)
            drawCircle(color = SignalRed, radius = 8.dp.toPx(), center = tappedPt)
        }

        // Saved parking spot indicator on vector fallback map
        if (parkingSpot != null) {
            val rawParkPt = project(parkingSpot.position)
            val parkPt = Offset(
                x = rawParkPt.x.coerceIn(padX, w - padX),
                y = rawParkPt.y.coerceIn(topPad, h - bottomPad),
            )
            drawCircle(color = Color(0xFF2563EB).copy(alpha = 0.24f), radius = 22.dp.toPx(), center = parkPt)
            drawCircle(color = Color.White, radius = 14.dp.toPx(), center = parkPt)
            drawCircle(color = Color(0xFF2563EB), radius = 11.dp.toPx(), center = parkPt)
            // Stylized geometric "P" inside the blue circle
            val pStroke = 2.4.dp.toPx()
            val px = parkPt.x - 3.dp.toPx()
            val pyTop = parkPt.y - 5.dp.toPx()
            val pyMid = parkPt.y + 0.5.dp.toPx()
            val pyBot = parkPt.y + 5.5.dp.toPx()
            drawLine(Color.White, Offset(px, pyTop), Offset(px, pyBot), strokeWidth = pStroke, cap = StrokeCap.Round)
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(px, pyTop),
                size = Size(6.5.dp.toPx(), pyMid - pyTop),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = pStroke),
            )
        }

        // Ego vehicle chevron & heading cone
        val egoGeo = activeNav?.currentPosition ?: userLocation ?: pts.first()
        val egoScreen = if (activeNav != null) project(egoGeo) else originPt
        val heading = activeNav?.bearingDegrees ?: 0f

        rotate(degrees = heading, pivot = egoScreen) {
            // Soft radar glow cone
            val cone = Path().apply {
                moveTo(egoScreen.x, egoScreen.y)
                lineTo(egoScreen.x - 22.dp.toPx(), egoScreen.y - 44.dp.toPx())
                lineTo(egoScreen.x + 22.dp.toPx(), egoScreen.y - 44.dp.toPx())
                close()
            }
            drawPath(cone, color = NavPrimaryBlue.copy(alpha = 0.22f))

            // Pulse halo
            drawCircle(
                color = NavPrimaryBlue.copy(alpha = (1f - pulseRadius / 40f).coerceIn(0.08f, 0.3f)),
                radius = pulseRadius.dp.toPx() * 0.7f,
                center = egoScreen,
            )

            // Top-down rotatable vehicle sprite (or fallback chevron)
            if (vehicleBitmap != null) {
                val spritePx = 76.dp.toPx().roundToInt()
                drawImage(
                    image = vehicleBitmap,
                    dstOffset = IntOffset(
                        (egoScreen.x - spritePx / 2f).roundToInt(),
                        (egoScreen.y - spritePx / 2f).roundToInt(),
                    ),
                    dstSize = IntSize(spritePx, spritePx),
                )
            } else {
                drawCircle(color = Color.White, radius = 14.dp.toPx(), center = egoScreen)
                drawCircle(color = NavPrimaryBlue, radius = 11.dp.toPx(), center = egoScreen)
                val arrow = Path().apply {
                    moveTo(egoScreen.x, egoScreen.y - 8.dp.toPx())
                    lineTo(egoScreen.x + 6.5.dp.toPx(), egoScreen.y + 6.dp.toPx())
                    lineTo(egoScreen.x, egoScreen.y + 2.5.dp.toPx())
                    lineTo(egoScreen.x - 6.5.dp.toPx(), egoScreen.y + 6.dp.toPx())
                    close()
                }
                drawPath(arrow, color = Color.White)
            }
        }
    }
}

private fun createParkingPinBitmap(sizePx: Int): Bitmap {
    val width = sizePx.coerceAtLeast(72)
    val height = (width * 1.38f).roundToInt()
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val cx = width / 2f
    val headRadius = width * 0.36f
    val headCy = headRadius + width * 0.10f
    val needleBottomY = height - width * 0.03f

    // Ground anchor shadow dot right under the pushpin tip
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(95, 15, 23, 42)
        style = Paint.Style.FILL
    }
    canvas.drawOval(
        cx - width * 0.16f,
        needleBottomY - width * 0.05f,
        cx + width * 0.16f,
        needleBottomY + width * 0.03f,
        shadowPaint,
    )

    // Metallic pushpin needle (图钉针尖)
    val needlePath = AndroidPath().apply {
        moveTo(cx - width * 0.07f, headCy + headRadius * 0.78f)
        lineTo(cx, needleBottomY)
        lineTo(cx + width * 0.07f, headCy + headRadius * 0.78f)
        close()
    }
    val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#334155")
        style = Paint.Style.FILL
    }
    canvas.drawPath(needlePath, needlePaint)

    // White halo ring around pushpin cap
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
        setShadowLayer(width * 0.06f, 0f, width * 0.03f, android.graphics.Color.argb(105, 15, 23, 42))
    }
    canvas.drawCircle(cx, headCy, headRadius + width * 0.065f, borderPaint)

    // Deep blue pushpin cap
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#2563EB")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, headCy, headRadius, fillPaint)

    // Subtle glossy highlight on top-left of pushpin cap
    val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(55, 255, 255, 255)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx - headRadius * 0.24f, headCy - headRadius * 0.28f, headRadius * 0.28f, glossPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = headRadius * 1.25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textY = headCy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText("P", cx, textY, textPaint)
    return bitmap
}
