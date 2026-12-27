package com.example.tts

import com.example.model.CameraAlert
import com.example.model.LaneGuidance
import com.example.model.NavStep
import com.example.model.TrafficLightNode
import com.example.model.TrafficLightPhase
import com.example.model.TurnType
import com.example.model.VoiceCategory
import com.example.model.VoicePack
import com.example.model.VoicePersona
import com.example.model.VoiceSettings

/**
 * Composes natural, Amap-style (高德风格) spoken navigation instructions combining
 * turn maneuvers, exact lane side/numbers, and live traffic light countdown seconds.
 */
object VoicePromptFormatter {

    fun formatLanePreview(
        step: NavStep,
        distanceMeters: Int,
        settings: VoiceSettings,
        etaSeconds: Int? = null,
    ): String {
        val roundedDist = roundDistance(distanceMeters)
        val lane = step.laneGuidance
        val action = step.turnType.label
        val nextRoad = step.nextRoadName
        val etaPhrase = if (etaSeconds != null && etaSeconds in 10..35) {
            "（约${etaSeconds}秒后）"
        } else {
            ""
        }

        return when (settings.persona) {
            VoicePersona.AMAP_DETAILED -> {
                if (lane != null && settings.enableLaneGuidanceVoice) {
                    "提前变道提醒：前方${roundedDist}米${etaPhrase}${action}，进入${nextRoad}，请提前${lane.spokenActionPhrase}"
                } else {
                    "提前提醒：前方${roundedDist}米${etaPhrase}${action}，进入${nextRoad}，请注意观察路口"
                }
            }

            VoicePersona.STANDARD -> {
                if (lane != null && settings.enableLaneGuidanceVoice) {
                    "前方${roundedDist}米${etaPhrase}${action}，请提前${lane.spokenActionPhrase}"
                } else {
                    "前方${roundedDist}米${etaPhrase}${action}，进入${nextRoad}"
                }
            }

            VoicePersona.CONCISE -> {
                if (lane != null && settings.enableLaneGuidanceVoice) {
                    "${roundedDist}米${action}，提前${lane.spokenActionPhrase}"
                } else {
                    "${roundedDist}米${action}"
                }
            }
        }
    }

    fun formatUrgentManeuver(
        step: NavStep,
        distanceMeters: Int,
        settings: VoiceSettings,
    ): String {
        val roundedDist = roundDistance(distanceMeters).coerceAtLeast(50)
        val lane = step.laneGuidance
        val action = step.turnType.label

        if (step.turnType == TurnType.ARRIVE) {
            return "您已到达目的地附近，本次导航结束，感谢使用。"
        }

        return when (settings.persona) {
            VoicePersona.AMAP_DETAILED -> {
                if (lane != null && settings.enableLaneGuidanceVoice) {
                    "请注意，前方${roundedDist}米${action}，请保持在${lane.laneTargetNoun}，准备进入${step.nextRoadName}"
                } else {
                    "请注意，前方${roundedDist}米${action}，进入${step.nextRoadName}"
                }
            }

            VoicePersona.STANDARD -> {
                if (lane != null && settings.enableLaneGuidanceVoice) {
                    "前方${roundedDist}米${action}，${lane.spokenActionPhrase}"
                } else {
                    "前方${roundedDist}米${action}"
                }
            }

            VoicePersona.CONCISE -> {
                if (lane != null && settings.enableLaneGuidanceVoice) {
                    "马上${action}，${lane.spokenActionPhrase}"
                } else {
                    "前方${action}"
                }
            }
        }
    }

    /**
     * Prompt for real map traffic lights where live countdown phase is unavailable:
     * cleanly alerts the driver that a traffic light is ahead and advises visual observation.
     */
    fun formatTrafficLightObserveAlert(
        light: TrafficLightNode,
        distanceMeters: Int,
        laneGuidance: LaneGuidance?,
        settings: VoiceSettings,
    ): String {
        val roundedDist = roundDistance(distanceMeters).coerceAtLeast(50)
        val locationName = light.name.takeIf {
            it.isNotBlank() && !it.startsWith("前方")
        }?.let { "${it}路口" } ?: ""
        val laneSuffix = if (laneGuidance != null && settings.enableLaneGuidanceVoice &&
            settings.persona == VoicePersona.AMAP_DETAILED
        ) {
            "，建议${laneGuidance.spokenActionPhrase}"
        } else {
            ""
        }

        return when (settings.persona) {
            VoicePersona.AMAP_DETAILED ->
                "前方${roundedDist}米${locationName}有红绿灯，请注意观察信号灯变化$laneSuffix"
            VoicePersona.STANDARD ->
                "前方${roundedDist}米有红绿灯，请注意观察"
            VoicePersona.CONCISE ->
                "前方${roundedDist}米红绿灯，注意观察"
        }
    }

    fun formatTrafficLightApproach(
        light: TrafficLightNode,
        distanceMeters: Int,
        laneGuidance: LaneGuidance?,
        settings: VoiceSettings,
    ): String {
        if (!light.hasLiveCountdown) {
            return formatTrafficLightObserveAlert(light, distanceMeters, laneGuidance, settings)
        }
        val roundedDist = roundDistance(distanceMeters)
        val laneSuffix = if (laneGuidance != null && settings.enableLaneGuidanceVoice &&
            settings.persona != VoicePersona.CONCISE
        ) {
            "，建议${laneGuidance.spokenActionPhrase}"
        } else {
            ""
        }

        return when (light.currentPhase) {
            TrafficLightPhase.RED -> {
                when (settings.persona) {
                    VoicePersona.AMAP_DETAILED ->
                        "前方${roundedDist}米${light.name}红灯，还剩${light.remainingSeconds}秒，请提前减速等待$laneSuffix"
                    VoicePersona.STANDARD ->
                        "前方红灯，还剩${light.remainingSeconds}秒，请减速$laneSuffix"
                    VoicePersona.CONCISE ->
                        "前方红灯剩${light.remainingSeconds}秒"
                }
            }

            TrafficLightPhase.YELLOW -> {
                "注意，前方黄灯闪烁，剩余${light.remainingSeconds}秒，请减速准备停车"
            }

            TrafficLightPhase.GREEN -> {
                if (light.remainingSeconds <= 8) {
                    when (settings.persona) {
                        VoicePersona.AMAP_DETAILED ->
                            "注意，前方${light.name}绿灯仅剩${light.remainingSeconds}秒，请勿抢行，减速准备等待红灯"
                        VoicePersona.STANDARD ->
                            "前方绿灯仅剩${light.remainingSeconds}秒，请注意安全减速"
                        VoicePersona.CONCISE ->
                            "绿灯剩${light.remainingSeconds}秒，注意减速"
                    }
                } else {
                    when (settings.persona) {
                        VoicePersona.AMAP_DETAILED ->
                            "前方${light.name}绿灯，剩余${light.remainingSeconds}秒，请保持车速正常通过$laneSuffix"
                        VoicePersona.STANDARD ->
                            "前方绿灯，剩余${light.remainingSeconds}秒，请直行通过"
                        VoicePersona.CONCISE ->
                            "绿灯剩${light.remainingSeconds}秒"
                    }
                }
            }
        }
    }

    fun formatTrafficLightTickAlert(
        light: TrafficLightNode,
        settings: VoiceSettings,
    ): String {
        return when (light.currentPhase) {
            TrafficLightPhase.RED -> "前方红灯倒计时，还剩${light.remainingSeconds}秒"
            TrafficLightPhase.GREEN -> "绿灯还剩${light.remainingSeconds}秒，即将变红，请注意减速"
            TrafficLightPhase.YELLOW -> "黄灯剩余${light.remainingSeconds}秒，请停车等待"
        }
    }

    fun formatGreenGoAlert(light: TrafficLightNode, persona: VoicePersona): String {
        return when (persona) {
            VoicePersona.AMAP_DETAILED -> "绿灯亮了，剩余${light.remainingSeconds}秒，请注意两侧来车，平稳起步通行"
            VoicePersona.STANDARD -> "绿灯亮了，请起步通行"
            VoicePersona.CONCISE -> "绿灯起步"
        }
    }

    fun formatCameraAlert(camera: CameraAlert, settings: VoiceSettings): String {
        return when (settings.persona) {
            VoicePersona.AMAP_DETAILED ->
                "前方有${camera.title}，当前道路限速${camera.speedLimitKmh}公里，请注意控制车速"
            VoicePersona.STANDARD ->
                "前方${camera.title}，限速${camera.speedLimitKmh}"
            VoicePersona.CONCISE ->
                "限速${camera.speedLimitKmh}，注意${camera.title}"
        }
    }

    fun formatCustomPhrase(
        lightPhase: TrafficLightPhase,
        seconds: Int,
        side: String,
        lanes: String,
        action: String,
    ): String {
        val lightDesc = when (lightPhase) {
            TrafficLightPhase.RED -> "前方红灯，还剩${seconds}秒，请减速停车等待"
            TrafficLightPhase.YELLOW -> "前方黄灯剩余${seconds}秒，即将变红，请减速"
            TrafficLightPhase.GREEN -> {
                if (seconds <= 8) "前方绿灯仅剩${seconds}秒，请提前减速勿抢行"
                else "前方绿灯，剩余${seconds}秒，可顺畅通行"
            }
        }
        return "$lightDesc。变道请${side}${lanes}行驶，准备${action}。"
    }

    fun applyVoicePackFlavor(
        baseText: String,
        pack: VoicePack,
        category: VoiceCategory,
        allowPrefix: Boolean = true,
    ): String {
        val text = baseText.trim()
        if (text.isBlank() || category == VoiceCategory.SYSTEM || !allowPrefix) return text

        return when (pack) {
            VoicePack.STANDARD_HUMAN -> text

            VoicePack.ASURADA_MECH -> {
                if (text.contains("阿斯拉达")) return text
                when (category) {
                    VoiceCategory.GREEN_GO -> "阿斯拉达提示，绿灯亮起，请平稳起步。"
                    VoiceCategory.CAMERA -> "阿斯拉达雷达提示，$text"
                    VoiceCategory.TRAFFIC_LIGHT -> "阿斯拉达信号监测，$text"
                    VoiceCategory.LANE_CHANGE -> "阿斯拉达建议，$text"
                    VoiceCategory.TURN -> "阿斯拉达导航，$text"
                    VoiceCategory.SYSTEM -> text
                }
            }

            VoicePack.JARVIS_BUTLER -> {
                if (text.contains("先生") || text.contains("贾维斯")) return text
                when (category) {
                    VoiceCategory.GREEN_GO -> "先生，绿灯已亮，可以平稳起步。"
                    VoiceCategory.CAMERA -> "先生，为您侦测到，$text"
                    VoiceCategory.TRAFFIC_LIGHT -> "先生，为您监测到，$text"
                    VoiceCategory.LANE_CHANGE -> "先生，建议您，$text"
                    VoiceCategory.TURN -> "先生，$text"
                    VoiceCategory.SYSTEM -> text
                }
            }
        }
    }

    private fun roundDistance(meters: Int): Int {
        return when {
            meters >= 1000 -> (meters / 100) * 100
            meters >= 200 -> (meters / 50) * 50
            meters >= 50 -> (meters / 10) * 10
            else -> meters
        }
    }
}
