package com.example.model

import androidx.compose.runtime.Immutable

/**
 * Detected live traffic light color state from camera (no countdown — color state only).
 */
enum class DetectedLightState(val label: String) {
    UNKNOWN("未检测到信号灯"),
    RED("红灯"),
    YELLOW("黄灯"),
    GREEN("绿灯"),
}

@Immutable
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

@Immutable
data class LightDetectionResult(
    val state: DetectedLightState = DetectedLightState.UNKNOWN,
    val confidence: Float = 0f,
    val normalizedRegion: NormalizedRect? = null,
    val stableFramesCount: Int = 0,
    val timestampMs: Long = 0L,
)

enum class RoadSignKind(val label: String) {
    SPEED_LIMIT("限速标牌"),
    STREET_NAME("路名标牌"),
    DIRECTION_INFO("指示牌"),
}

@Immutable
data class DetectedRoadSign(
    val id: String,
    val kind: RoadSignKind,
    val rawText: String,
    val correctedText: String,
    val speedLimitKmh: Int? = null,
    val tiltAngleDegrees: Float = 0f,
    val boundingBox: NormalizedRect? = null,
    val confidence: Float = 0.8f,
    val wasCorrected: Boolean = false,
    val timestampText: String = "",
)

@Immutable
data class VisionState(
    val lightResult: LightDetectionResult = LightDetectionResult(),
    val activeSigns: List<DetectedRoadSign> = emptyList(),
    val recentSigns: List<DetectedRoadSign> = emptyList(),
    val appliedSpeedLimitKmh: Int? = null,
    val appliedRoadName: String? = null,
    val autoApplyCorrection: Boolean = true,
    val enableCameraVoiceAlerts: Boolean = true,
    val lastAnalysisMs: Long = 0L,
)
