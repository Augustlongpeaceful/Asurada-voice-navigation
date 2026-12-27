package com.example.data

import com.example.model.CameraAlert
import com.example.model.DemoRoute
import com.example.model.GeoPoint
import com.example.model.LaneDirection
import com.example.model.LaneGuidance
import com.example.model.LaneInfo
import com.example.model.NavStep
import com.example.model.TrafficLevel
import com.example.model.TrafficLightNode
import com.example.model.TurnType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-world Utrecht, Netherlands demo routes for testing Google Maps rendering,
 * live traffic light countdown voice prompts, and Amap-style lane-level guidance.
 */
object DemoRoutesCatalog {

    val allRoutes: List<DemoRoute> by lazy {
        listOf(
            utrechtCenterRoute(),
            utrechtScienceParkRoute(),
            utrecht24OktoberpleinRoute(),
        )
    }

    /** Route 1: Jaarbeursplein / Centraal → Catharijnesingel → Vredenburg → Biltstraat → Maliebaan */
    private fun utrechtCenterRoute(): DemoRoute {
        val waypoints = listOf(
            GeoPoint(52.0883, 5.1073), // Jaarbeursplein
            GeoPoint(52.0906, 5.1088), // Catharijnesingel South
            GeoPoint(52.0938, 5.1112), // Vredenburg / Tivoli
            GeoPoint(52.0956, 5.1156), // Weerdsingel West/East
            GeoPoint(52.0959, 5.1228), // Wittevrouwensingel
            GeoPoint(52.0951, 5.1289), // Biltstraat
            GeoPoint(52.0924, 5.1310), // Maliebaan North
            GeoPoint(52.0894, 5.1324), // Maliebaan South
        )

        val steps = listOf(
            NavStep(
                index = 0,
                startProgress = 0.0f,
                endProgress = 0.25f,
                turnType = TurnType.RIGHT,
                roadName = "Jaarbeursplein",
                nextRoadName = "Catharijnesingel",
                distanceMeters = 480,
                speedLimitKmh = 50,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT_RIGHT), true, LaneDirection.RIGHT),
                        LaneInfo(4, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                    ),
                    sideHint = "靠右侧",
                    laneNumbersText = "第3、4车道",
                    actionSummary = "右转",
                ),
                detailInstruction = "沿中央车站外侧右转驶入运河大道",
            ),
            NavStep(
                index = 1,
                startProgress = 0.25f,
                endProgress = 0.52f,
                turnType = TurnType.RIGHT,
                roadName = "Vredenburg",
                nextRoadName = "Biltstraat",
                distanceMeters = 620,
                speedLimitKmh = 50,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(4, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                        LaneInfo(5, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                    ),
                    sideHint = "靠右侧",
                    laneNumbersText = "第4、5车道",
                    actionSummary = "右转",
                ),
                detailInstruction = "提前向右变道避开公交与自行车道",
            ),
            NavStep(
                index = 2,
                startProgress = 0.52f,
                endProgress = 0.78f,
                turnType = TurnType.LEFT,
                roadName = "Biltstraat",
                nextRoadName = "Maliebaan",
                distanceMeters = 580,
                speedLimitKmh = 50,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), true, LaneDirection.LEFT),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT_LEFT), true, LaneDirection.LEFT),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(4, listOf(LaneDirection.STRAIGHT_RIGHT), false),
                    ),
                    sideHint = "靠左侧",
                    laneNumbersText = "第1、2车道",
                    actionSummary = "左转",
                ),
                detailInstruction = "注意路口礼让直行自行车",
            ),
            NavStep(
                index = 3,
                startProgress = 0.78f,
                endProgress = 1.0f,
                turnType = TurnType.ARRIVE,
                roadName = "Maliebaan",
                nextRoadName = "目的地 · Maliebaan 南口",
                distanceMeters = 420,
                speedLimitKmh = 30,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT_RIGHT), true, LaneDirection.STRAIGHT),
                    ),
                    sideHint = "靠右侧",
                    laneNumbersText = "第2、3车道",
                    actionSummary = "直行到达",
                ),
                detailInstruction = "目的地在右侧林荫大道旁",
            ),
        )

        val lights = listOf(
            TrafficLightNode(
                id = "ut_c1",
                name = "Vredenburg 路口",
                position = GeoPoint(52.0938, 5.1112),
                routeProgress = 0.24f,
                redSeconds = 18,
                greenSeconds = 20,
                yellowSeconds = 3,
                offsetSeconds = 2,
            ),
            TrafficLightNode(
                id = "ut_c2",
                name = "Weerdsingel 桥口",
                position = GeoPoint(52.0956, 5.1156),
                routeProgress = 0.45f,
                redSeconds = 16,
                greenSeconds = 19,
                yellowSeconds = 3,
                offsetSeconds = 14,
            ),
            TrafficLightNode(
                id = "ut_c3",
                name = "Wittevrouwen 十字口",
                position = GeoPoint(52.0959, 5.1228),
                routeProgress = 0.63f,
                redSeconds = 15,
                greenSeconds = 21,
                yellowSeconds = 3,
                offsetSeconds = 24,
            ),
            TrafficLightNode(
                id = "ut_c4",
                name = "Biltstraat / Maliebaan",
                position = GeoPoint(52.0951, 5.1289),
                routeProgress = 0.80f,
                redSeconds = 14,
                greenSeconds = 18,
                yellowSeconds = 3,
                offsetSeconds = 8,
            ),
        )

        val cameras = listOf(
            CameraAlert(
                id = "cam_ut1",
                routeProgress = 0.36f,
                title = "测速拍照",
                speedLimitKmh = 50,
                description = "Catharijnesingel 路段限速 50 km/h",
            ),
            CameraAlert(
                id = "cam_ut2",
                routeProgress = 0.72f,
                title = "闯红灯抓拍",
                speedLimitKmh = 50,
                description = "Biltstraat 路口抓拍闯红灯及压线",
            ),
        )

        return DemoRoute(
            id = "utrecht_center",
            title = "Utrecht 市中心 · 车站到林荫大道",
            subtitle = "Jaarbeursplein → Vredenburg → Biltstraat → Maliebaan",
            originName = "Utrecht Centraal",
            destName = "Maliebaan",
            distanceKm = 2.6f,
            durationMinutes = 8,
            trafficLightCount = lights.size,
            laneChangeCount = 3,
            congestionTag = "Utrecht 主线",
            waypoints = waypoints,
            trafficLights = lights.map { it.copy(hasLiveCountdown = true) },
            cameras = cameras.map { it.copy(position = interpolate(waypoints, it.routeProgress).first) },
            steps = steps,
            segmentLevels = listOf(
                TrafficLevel.SMOOTH,
                TrafficLevel.SLOW,
                TrafficLevel.CONGESTED,
                TrafficLevel.SMOOTH,
                TrafficLevel.SLOW,
                TrafficLevel.SMOOTH,
                TrafficLevel.SMOOTH,
            ),
        )
    }

    /** Route 2: Waterlinieweg → De Berekuil → Utrecht Science Park (De Uithof) */
    private fun utrechtScienceParkRoute(): DemoRoute {
        val waypoints = listOf(
            GeoPoint(52.1012, 5.1340), // Kardinaal de Jongweg / Ring
            GeoPoint(52.0970, 5.1390), // De Berekuil roundabout approach
            GeoPoint(52.0942, 5.1455), // Waterlinieweg / Archimedeslaan
            GeoPoint(52.0898, 5.1548), // Rijnsweerd
            GeoPoint(52.0862, 5.1652), // Leuvenlaan / Campus entrance
            GeoPoint(52.0845, 5.1755), // Utrecht Science Park
        )

        val steps = listOf(
            NavStep(
                index = 0,
                startProgress = 0.0f,
                endProgress = 0.34f,
                turnType = TurnType.EXIT_RIGHT,
                roadName = "Waterlinieweg",
                nextRoadName = "De Berekuil 环岛匝道",
                distanceMeters = 780,
                speedLimitKmh = 70,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(4, listOf(LaneDirection.STRAIGHT_RIGHT), true, LaneDirection.RIGHT),
                        LaneInfo(5, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                    ),
                    sideHint = "靠右侧",
                    laneNumbersText = "第4、5车道",
                    actionSummary = "下快速路",
                ),
                detailInstruction = "提前并入右侧出口车道进入 Berekuil",
            ),
            NavStep(
                index = 1,
                startProgress = 0.34f,
                endProgress = 0.68f,
                turnType = TurnType.MERGE_LEFT,
                roadName = "Archimedeslaan",
                nextRoadName = "Leuvenlaan",
                distanceMeters = 860,
                speedLimitKmh = 70,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(3, listOf(LaneDirection.RIGHT), false),
                        LaneInfo(4, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "靠左侧",
                    laneNumbersText = "第1、2车道",
                    actionSummary = "汇入主路",
                ),
                detailInstruction = "驶往 Utrecht Science Park 主干道",
            ),
            NavStep(
                index = 2,
                startProgress = 0.68f,
                endProgress = 1.0f,
                turnType = TurnType.ARRIVE,
                roadName = "Heidelberglaan",
                nextRoadName = "目的地 · Utrecht Science Park",
                distanceMeters = 640,
                speedLimitKmh = 50,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(4, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "保持中间",
                    laneNumbersText = "第2、3车道",
                    actionSummary = "直行到达",
                ),
                detailInstruction = "前方到达乌得勒支科学园",
            ),
        )

        val lights = listOf(
            TrafficLightNode(
                id = "ut_s1",
                name = "De Berekuil 出口",
                position = GeoPoint(52.0970, 5.1390),
                routeProgress = 0.34f,
                redSeconds = 19,
                greenSeconds = 18,
                yellowSeconds = 3,
                offsetSeconds = 4,
            ),
            TrafficLightNode(
                id = "ut_s2",
                name = "Archimedeslaan 东口",
                position = GeoPoint(52.0898, 5.1548),
                routeProgress = 0.64f,
                redSeconds = 15,
                greenSeconds = 22,
                yellowSeconds = 3,
                offsetSeconds = 17,
            ),
            TrafficLightNode(
                id = "ut_s3",
                name = "Science Park 入口",
                position = GeoPoint(52.0862, 5.1652),
                routeProgress = 0.86f,
                redSeconds = 14,
                greenSeconds = 19,
                yellowSeconds = 3,
                offsetSeconds = 10,
            ),
        )

        val cameras = listOf(
            CameraAlert(
                id = "cam_uts1",
                routeProgress = 0.24f,
                title = "区间测速",
                speedLimitKmh = 70,
                description = "Waterlinieweg 快速路限速 70 km/h",
            ),
        )

        return DemoRoute(
            id = "utrecht_science_park",
            title = "Waterlinieweg → 科学园快速路",
            subtitle = "De Berekuil 5车道下匝道 · 限速 70",
            originName = "Waterlinieweg",
            destName = "Science Park",
            distanceKm = 3.4f,
            durationMinutes = 7,
            trafficLightCount = lights.size,
            laneChangeCount = 2,
            congestionTag = "含5车道匝道",
            waypoints = waypoints,
            trafficLights = lights.map { it.copy(hasLiveCountdown = true) },
            cameras = cameras.map { it.copy(position = interpolate(waypoints, it.routeProgress).first) },
            steps = steps,
            segmentLevels = listOf(
                TrafficLevel.SMOOTH,
                TrafficLevel.SMOOTH,
                TrafficLevel.SLOW,
                TrafficLevel.SMOOTH,
                TrafficLevel.SMOOTH,
            ),
        )
    }

    /** Route 3: Beneluxlaan → 24 Oktoberplein → Graadt van Roggenweg → Vredenburg */
    private fun utrecht24OktoberpleinRoute(): DemoRoute {
        val waypoints = listOf(
            GeoPoint(52.0752, 5.0878), // Beneluxlaan South
            GeoPoint(52.0810, 5.0874), // Beneluxlaan North
            GeoPoint(52.0850, 5.0870), // 24 Oktoberplein
            GeoPoint(52.0866, 5.0955), // Graadt van Roggenweg West
            GeoPoint(52.0874, 5.1018), // Graadt van Roggenweg East
            GeoPoint(52.0892, 5.1068), // Westplein
            GeoPoint(52.0938, 5.1112), // Vredenburg
        )

        val steps = listOf(
            NavStep(
                index = 0,
                startProgress = 0.0f,
                endProgress = 0.36f,
                turnType = TurnType.RIGHT,
                roadName = "Beneluxlaan",
                nextRoadName = "24 Oktoberplein",
                distanceMeters = 720,
                speedLimitKmh = 50,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.U_TURN, LaneDirection.LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(4, listOf(LaneDirection.STRAIGHT_RIGHT), true, LaneDirection.RIGHT),
                        LaneInfo(5, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                        LaneInfo(6, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "靠右侧",
                    laneNumbersText = "第4、5车道",
                    actionSummary = "右转上主干道",
                ),
                detailInstruction = "6车道大型路口，注意避开最右侧公交道",
            ),
            NavStep(
                index = 1,
                startProgress = 0.36f,
                endProgress = 0.72f,
                turnType = TurnType.SLIGHT_LEFT,
                roadName = "Graadt van Roggenweg",
                nextRoadName = "Westplein",
                distanceMeters = 810,
                speedLimitKmh = 50,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), true, LaneDirection.LEFT),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT_LEFT), true, LaneDirection.LEFT),
                        LaneInfo(3, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(4, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "靠左侧",
                    laneNumbersText = "第1、2车道",
                    actionSummary = "左前方驶入",
                ),
                detailInstruction = "接近 Westplein 车站隧道",
            ),
            NavStep(
                index = 2,
                startProgress = 0.72f,
                endProgress = 1.0f,
                turnType = TurnType.ARRIVE,
                roadName = "Catharijnesingel",
                nextRoadName = "目的地 · Vredenburg",
                distanceMeters = 520,
                speedLimitKmh = 30,
                laneGuidance = LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(3, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "保持中间",
                    laneNumbersText = "第2车道",
                    actionSummary = "直行到达",
                ),
                detailInstruction = "进入市中心限速 30 区域",
            ),
        )

        val lights = listOf(
            TrafficLightNode(
                id = "ut_o1",
                name = "24 Oktoberplein 南口",
                position = GeoPoint(52.0850, 5.0870),
                routeProgress = 0.34f,
                redSeconds = 22,
                greenSeconds = 16,
                yellowSeconds = 3,
                offsetSeconds = 1,
            ),
            TrafficLightNode(
                id = "ut_o2",
                name = "Merwedekanaal 桥",
                position = GeoPoint(52.0866, 5.0955),
                routeProgress = 0.56f,
                redSeconds = 17,
                greenSeconds = 19,
                yellowSeconds = 3,
                offsetSeconds = 13,
            ),
            TrafficLightNode(
                id = "ut_o3",
                name = "Westplein",
                position = GeoPoint(52.0892, 5.1068),
                routeProgress = 0.78f,
                redSeconds = 16,
                greenSeconds = 20,
                yellowSeconds = 3,
                offsetSeconds = 23,
            ),
        )

        val cameras = listOf(
            CameraAlert(
                id = "cam_uto1",
                routeProgress = 0.48f,
                title = "违章变道抓拍",
                speedLimitKmh = 50,
                description = "Graadt van Roggenweg 限速 50 km/h",
            ),
            CameraAlert(
                id = "cam_uto2",
                routeProgress = 0.86f,
                title = "市中心限速",
                speedLimitKmh = 30,
                description = "进入 Vredenburg 限速 30 km/h 区域",
            ),
        )

        return DemoRoute(
            id = "utrecht_oktoberplein",
            title = "24 Oktoberplein 6车道复杂路口",
            subtitle = "Beneluxlaan → Graadt van Roggenweg → Vredenburg",
            originName = "Beneluxlaan",
            destName = "Vredenburg",
            distanceKm = 2.9f,
            durationMinutes = 9,
            trafficLightCount = lights.size,
            laneChangeCount = 3,
            congestionTag = "6车道复杂路",
            waypoints = waypoints,
            trafficLights = lights.map { it.copy(hasLiveCountdown = true) },
            cameras = cameras.map { it.copy(position = interpolate(waypoints, it.routeProgress).first) },
            steps = steps,
            segmentLevels = listOf(
                TrafficLevel.CONGESTED,
                TrafficLevel.SLOW,
                TrafficLevel.CONGESTED,
                TrafficLevel.SLOW,
                TrafficLevel.SMOOTH,
                TrafficLevel.SMOOTH,
            ),
        )
    }

    /** Interpolates geographic point & bearing (0..360) along route polyline. */
    fun interpolate(waypoints: List<GeoPoint>, progress: Float): Pair<GeoPoint, Float> {
        if (waypoints.size < 2) return (waypoints.firstOrNull() ?: GeoPoint(52.0883, 5.1073)) to 0f
        val p = progress.coerceIn(0f, 1f)
        val segCount = waypoints.size - 1
        val scaled = p * segCount
        val segIndex = scaled.toInt().coerceAtMost(segCount - 1)
        val localT = (scaled - segIndex).coerceIn(0f, 1f)

        val a = waypoints[segIndex]
        val b = waypoints[segIndex + 1]
        val lat = a.lat + (b.lat - a.lat) * localT
        val lng = a.lng + (b.lng - a.lng) * localT
        val bearing = computeBearing(a, b)
        return GeoPoint(lat, lng) to bearing
    }

    private fun computeBearing(a: GeoPoint, b: GeoPoint): Float {
        val dLng = Math.toRadians(b.lng - a.lng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    }

    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val s = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) *
            sin(dLng / 2) * sin(dLng / 2)
        return r * 2 * atan2(sqrt(s), sqrt(1 - s))
    }

    data class RouteProjection(
        val progress: Float,
        val snappedPoint: GeoPoint,
        val segmentBearing: Float,
        val distanceFromRouteMeters: Double,
    )

    /**
     * Projects a real-time GPS coordinate onto the closest segment of the planned route polyline,
     * returning cumulative distance progress (0f..1f), snapped coordinate, road bearing, and off-route distance.
     */
    fun projectPointOnPolyline(point: GeoPoint, waypoints: List<GeoPoint>): RouteProjection {
        if (waypoints.size < 2) {
            val fallback = waypoints.firstOrNull() ?: point
            return RouteProjection(0f, fallback, 0f, haversineMeters(point, fallback))
        }
        val segLengths = DoubleArray(waypoints.size - 1)
        var totalLen = 0.0
        for (i in 0 until waypoints.lastIndex) {
            val len = haversineMeters(waypoints[i], waypoints[i + 1]).coerceAtLeast(0.1)
            segLengths[i] = len
            totalLen += len
        }
        val safeTotal = totalLen.coerceAtLeast(1.0)

        var bestDist = Double.MAX_VALUE
        var bestProgress = 0f
        var bestSnap = waypoints.first()
        var bestBearing = computeBearing(waypoints[0], waypoints[1])
        var cumulative = 0.0

        val cosLat = cos(Math.toRadians(point.lat)).coerceAtLeast(0.1)

        for (i in 0 until waypoints.lastIndex) {
            val a = waypoints[i]
            val b = waypoints[i + 1]
            val ax = (a.lng - point.lng) * cosLat
            val ay = a.lat - point.lat
            val bx = (b.lng - point.lng) * cosLat
            val by = b.lat - point.lat
            val abx = bx - ax
            val aby = by - ay
            val abLenSq = abx * abx + aby * aby
            val t = if (abLenSq > 1e-18) {
                ((-ax * abx - ay * aby) / abLenSq).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val projLat = a.lat + (b.lat - a.lat) * t
            val projLng = a.lng + (b.lng - a.lng) * t
            val projPt = GeoPoint(projLat, projLng)
            val dist = haversineMeters(point, projPt)
            if (dist < bestDist) {
                bestDist = dist
                bestSnap = projPt
                bestBearing = computeBearing(a, b)
                bestProgress = ((cumulative + segLengths[i] * t) / safeTotal).toFloat().coerceIn(0f, 1f)
            }
            cumulative += segLengths[i]
        }

        return RouteProjection(
            progress = bestProgress,
            snappedPoint = bestSnap,
            segmentBearing = bestBearing,
            distanceFromRouteMeters = bestDist,
        )
    }
}
