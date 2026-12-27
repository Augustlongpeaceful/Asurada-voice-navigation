package com.example.model

import androidx.compose.runtime.Immutable

enum class AppTab {
    MAP,
    VISION,
    SETTINGS,
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("白天清晰"),
    DARK("深色车机"),
}

enum class MapStyleOption(val label: String) {
    STANDARD("标准路网"),
    SATELLITE("卫星混合"),
}

enum class VehicleIconStyle(
    val label: String,
    val subtitle: String,
    val voiceAnnouncement: String,
) {
    ASURADA(
        label = "阿斯拉达",
        subtitle = "ν-Asurada 俯视车标",
        voiceAnnouncement = "已切换为阿斯拉达赛车图标。",
    ),
    REDBULL_F1(
        label = "红牛 F1",
        subtitle = "Oracle Red Bull 俯视赛车",
        voiceAnnouncement = "已切换为红牛F1赛车图标。",
    ),
    NIMBUS(
        label = "筋斗云",
        subtitle = "悟空筋斗云俯视巡航",
        voiceAnnouncement = "已切换为筋斗云导航图标。",
    ),
}

enum class VoicePack(
    val label: String,
    val badge: String,
    val description: String,
    val sampleQuote: String,
    val pitchMultiplier: Float,
    val rateMultiplier: Float,
) {
    ASURADA_MECH(
        label = "阿斯拉达 AI",
        badge = "机械电子音",
        description = "动漫车载电脑声线，电子锁频提示音搭配清脆机械共振滤波，播报果断富有赛博科技感。",
        sampleQuote = "阿斯拉达系统在线。前方三百米红灯剩余十二秒，请靠右侧第三、四车道待命，准备起步。",
        pitchMultiplier = 0.95f,
        rateMultiplier = 1.05f,
    ),
    JARVIS_BUTLER(
        label = "贾维斯管家",
        badge = "全息绅士AI",
        description = "钢铁侠战甲全息管家声线，低沉沉稳带细腻座舱混响，从容礼貌为您领航。",
        sampleQuote = "先生，贾维斯已接管领航系统。前方三百米红灯还剩十二秒，建议您提前并入右侧第三、四车道。",
        pitchMultiplier = 0.84f,
        rateMultiplier = 0.96f,
    ),
    STANDARD_HUMAN(
        label = "标准领航人声",
        badge = "自然清晰",
        description = "原生清晰中文导航人声，无机械电子特效，适合日常安静通勤。",
        sampleQuote = "已切换为标准领航人声。前方三百米红灯还剩十二秒，请靠右侧第三、四车道行驶。",
        pitchMultiplier = 1.0f,
        rateMultiplier = 1.0f,
    ),
}

enum class VoicePersona(
    val label: String,
    val badge: String,
    val description: String,
    val defaultRate: Float,
    val defaultPitch: Float,
) {
    AMAP_DETAILED(
        label = "贴心领航",
        badge = "推荐",
        description = "类似高德详细播报，完整读出红绿灯秒数、靠左/靠右及具体第几车道，提前预告下一路口。",
        defaultRate = 1.04f,
        defaultPitch = 1.05f,
    ),
    STANDARD(
        label = "标准专业",
        badge = "沉稳",
        description = "吐字清晰简洁，平衡信息量与安静度，适合日常通勤和熟悉路段。",
        defaultRate = 1.00f,
        defaultPitch = 0.98f,
    ),
    CONCISE(
        label = "极简提醒",
        badge = "少打扰",
        description = "仅播报关键转向车道、临近红灯倒计时和测速电子眼，减少重复提示。",
        defaultRate = 1.10f,
        defaultPitch = 0.96f,
    ),
}

enum class TrafficLightPhase(val label: String) {
    RED("红灯等待"),
    YELLOW("黄灯注意"),
    GREEN("绿灯通行"),
}

enum class TrafficLevel {
    SMOOTH,
    SLOW,
    CONGESTED,
}

enum class TurnType(val label: String) {
    STRAIGHT("直行"),
    LEFT("左转"),
    RIGHT("右转"),
    SLIGHT_LEFT("向左前方"),
    SLIGHT_RIGHT("向右前方"),
    U_TURN("掉头"),
    MERGE_LEFT("向左汇入"),
    MERGE_RIGHT("向右汇入"),
    EXIT_RIGHT("靠右出口"),
    ARRIVE("到达终点"),
}

enum class LaneDirection {
    LEFT,
    STRAIGHT,
    RIGHT,
    U_TURN,
    STRAIGHT_LEFT,
    STRAIGHT_RIGHT,
}

@Immutable
data class GeoPoint(
    val lat: Double,
    val lng: Double,
)

@Immutable
data class SavedPlace(
    val name: String,
    val subtitle: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val visitCount: Int = 1,
    val lastUsedEpochMs: Long = 0L,
    val isPinned: Boolean = false,
) {
    val isFrequent: Boolean get() = isPinned || visitCount >= 2
}

enum class ParkingMarkSource(val label: String) {
    AUTO_ARRIVAL("到达自动标记"),
    AUTO_STOP("驻车自动标记"),
    MANUAL("手动标记"),
}

@Immutable
data class ParkingSpot(
    val position: GeoPoint,
    val addressLabel: String,
    val floorOrNote: String = "",
    val timestampEpochMs: Long,
    val source: ParkingMarkSource = ParkingMarkSource.AUTO_ARRIVAL,
    val accuracyMeters: Float? = null,
)

@Immutable
data class LaneInfo(
    val index: Int, // 1-based from left side
    val directions: List<LaneDirection>,
    val isRecommended: Boolean,
    val recommendedDirection: LaneDirection? = null,
)

@Immutable
data class LaneGuidance(
    val lanes: List<LaneInfo>,
    val sideHint: String,        // e.g. "右侧车道", "靠右侧", "左侧车道", "中间车道"
    val laneNumbersText: String, // e.g. "" (for 2-3 lanes) or "第3、4车道" (for 4+ lanes)
    val actionSummary: String,   // e.g. "右转"
) {
    val fullHint: String get() = "$sideHint$laneNumbersText"

    /** Natural noun phrase for the target lane(s), e.g. "右侧车道", "最右侧车道", "右侧第3、4车道". */
    val laneTargetNoun: String
        get() {
            val cleanSide = sideHint
                .removePrefix("靠")
                .removePrefix("保持")
                .removePrefix("走")
            return if (laneNumbersText.isBlank()) {
                if (cleanSide.endsWith("车道")) cleanSide else "${cleanSide}车道"
            } else {
                "$cleanSide$laneNumbersText"
            }
        }

    /** Natural spoken instruction, e.g. "走右侧车道", "走左侧车道", "走右侧第3、4车道". */
    val spokenActionPhrase: String
        get() = "走$laneTargetNoun"
}

@Immutable
data class TrafficLightNode(
    val id: String,
    val name: String,
    val position: GeoPoint,
    val routeProgress: Float, // 0f..1f
    val redSeconds: Int,
    val greenSeconds: Int,
    val yellowSeconds: Int = 3,
    val offsetSeconds: Int = 0,
    val currentPhase: TrafficLightPhase = TrafficLightPhase.GREEN,
    val remainingSeconds: Int = 18,
    val totalPhaseSeconds: Int = 25,
    val hasLiveCountdown: Boolean = false,
)

@Immutable
data class CameraAlert(
    val id: String,
    val routeProgress: Float,
    val title: String,
    val speedLimitKmh: Int,
    val description: String,
    val position: GeoPoint? = null,
)

@Immutable
data class NavStep(
    val index: Int,
    val startProgress: Float,
    val endProgress: Float,
    val turnType: TurnType,
    val roadName: String,
    val nextRoadName: String,
    val distanceMeters: Int,
    val speedLimitKmh: Int,
    val laneGuidance: LaneGuidance? = null,
    val detailInstruction: String = "",
)

@Immutable
data class DemoRoute(
    val id: String,
    val title: String,
    val subtitle: String,
    val originName: String,
    val destName: String,
    val distanceKm: Float,
    val durationMinutes: Int,
    val trafficLightCount: Int,
    val laneChangeCount: Int,
    val congestionTag: String,
    val waypoints: List<GeoPoint>,
    val trafficLights: List<TrafficLightNode>,
    val cameras: List<CameraAlert>,
    val steps: List<NavStep>,
    val segmentLevels: List<TrafficLevel>,
)

enum class BroadcastDensity(
    val label: String,
    val subtitle: String,
    val defaultIntervalSec: Int,
) {
    DETAILED("高频详细", "完整提示变道、红绿灯与电子眼", 5),
    BALANCED("适中均衡", "正常频率提示关键路口、变道与测速", 15),
    QUIET("极简少打扰", "仅播报必要转向变道与高危测速提醒", 30),
}

@Immutable
data class VoiceSettings(
    val persona: VoicePersona = VoicePersona.AMAP_DETAILED,
    val speechRate: Float = 1.04f,
    val speechPitch: Float = 1.05f,
    val enableTrafficLightVoice: Boolean = true,
    val trafficLightWarnSeconds: Int = 10,
    val enableGreenGoAlert: Boolean = true,
    val enableLaneGuidanceVoice: Boolean = true,
    val enableAdvancePreview: Boolean = true,
    val advanceDistanceMeters: Int = 500,
    val enableCameraAlert: Boolean = true,
    val enableChimeTone: Boolean = true,
    val isMuted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val mapStyle: MapStyleOption = MapStyleOption.STANDARD,
    val showTrafficOverlay: Boolean = true,
    val enableAutoCarLandscape: Boolean = true,
    val vehicleIconStyle: VehicleIconStyle = VehicleIconStyle.ASURADA,
    val voicePack: VoicePack = VoicePack.ASURADA_MECH,
    val enableCareMode: Boolean = false,
    val enableAutoParkingMark: Boolean = true,
    val showQuickDestinationChips: Boolean = true,
    val showRoutePreviewCards: Boolean = true,
    val broadcastDensity: BroadcastDensity = BroadcastDensity.BALANCED,
    val minBroadcastIntervalSec: Int = 15,
    val showMapCompass: Boolean = true,
    val enableWakeWord: Boolean = false,
)

enum class VoicePriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL,
}

enum class VoiceCategory(val label: String) {
    TRAFFIC_LIGHT("红绿灯"),
    GREEN_GO("起步"),
    LANE_CHANGE("变道"),
    TURN("转向"),
    CAMERA("电子眼"),
    SYSTEM("试听"),
}

@Immutable
data class VoiceLogEntry(
    val id: Long,
    val timestampText: String,
    val message: String,
    val category: VoiceCategory,
    val priority: VoicePriority,
)

enum class NavMode(val label: String) {
    LIVE_GPS("实景导航"),
    SIMULATION("模拟演示"),
}

@Immutable
data class ActiveNavState(
    val route: DemoRoute,
    val navMode: NavMode = NavMode.LIVE_GPS,
    val isPlaying: Boolean = true,
    val playbackSpeed: Int = 1,
    val progress: Float = 0f,
    val currentPosition: GeoPoint,
    val bearingDegrees: Float = 0f,
    val currentSpeedKmh: Int = 0,
    val currentStep: NavStep,
    val distanceToNextManeuverMeters: Int = 450,
    val upcomingTrafficLight: TrafficLightNode? = null,
    val distanceToTrafficLightMeters: Int = 0,
    val remainingLightsCount: Int = 0,
    val remainingDistanceKm: Float = 0f,
    val remainingMinutes: Int = 0,
    val activeCameraAlert: CameraAlert? = null,
    val isWaitingAtRedLight: Boolean = false,
    val isOffRouteRerouting: Boolean = false,
    val arrived: Boolean = false,
    val correctedSpeedLimitKmh: Int? = null,
    val correctedRoadName: String? = null,
)

@Immutable
data class TtsStatus(
    val isReady: Boolean = false,
    val hasChineseVoice: Boolean = false,
    val engineName: String = "检测中...",
    val isSpeaking: Boolean = false,
    val currentSubtitle: String = "",
    val currentCategory: VoiceCategory = VoiceCategory.SYSTEM,
)
