package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TrafficLightNode
import com.example.model.TrafficLightPhase
import com.example.model.VoiceCategory
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TabularNumericStyle

/**
 * Floating Amap-style traffic light countdown widget showing real-time phase color,
 * circular progress ring, big tabular remaining seconds, and distance to stop line.
 */
@Composable
fun TrafficLightCountdownCard(
    light: TrafficLightNode,
    distanceMeters: Int,
    modifier: Modifier = Modifier,
) {
    if (!light.hasLiveCountdown) {
        // Real-world map traffic light without live countdown phase: prompt driver to observe visually
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(20.dp),
            color = Color(0xE60F172A),
            tonalElevation = 8.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .border(1.dp, SignalAmber.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LampDot(SignalRed, active = true)
                    LampDot(SignalAmber, active = true)
                    LampDot(SignalGreen, active = true)
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "前方有红绿灯",
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalAmber,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (distanceMeters <= 25) "即将进入路口 · 请注意观察" else "${distanceMeters}米后 · 请注意观察",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.90f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = light.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        return
    }

    val phaseColor by animateColorAsState(
        targetValue = when (light.currentPhase) {
            TrafficLightPhase.RED -> SignalRed
            TrafficLightPhase.YELLOW -> SignalAmber
            TrafficLightPhase.GREEN -> SignalGreen
        },
        label = "tl_phase_color",
    )
    val sweepFraction = (light.remainingSeconds.toFloat() / light.totalPhaseSeconds.coerceAtLeast(1))
        .coerceIn(0f, 1f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xE60F172A),
        tonalElevation = 8.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, phaseColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Vertical mini traffic lamp
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LampDot(SignalRed, active = light.currentPhase == TrafficLightPhase.RED)
                LampDot(SignalAmber, active = light.currentPhase == TrafficLightPhase.YELLOW)
                LampDot(SignalGreen, active = light.currentPhase == TrafficLightPhase.GREEN)
            }

            // Countdown ring + seconds
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokeW = 4.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        style = Stroke(width = strokeW),
                    )
                    drawArc(
                        color = phaseColor,
                        startAngle = -90f,
                        sweepAngle = 360f * sweepFraction,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "${light.remainingSeconds}",
                    style = TabularNumericStyle.copy(fontSize = 20.sp),
                    color = phaseColor,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = light.currentPhase.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = phaseColor,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (distanceMeters <= 25) "已到路口停止线" else "${distanceMeters}米后",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Text(
                    text = light.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LampDot(color: Color, active: Boolean) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (active) color else color.copy(alpha = 0.18f))
    )
}

/**
 * Animated spoken-subtitle pill shown whenever the voice engine announces an instruction.
 */
@Composable
fun VoiceSubtitleBanner(
    visible: Boolean,
    subtitle: String,
    category: VoiceCategory,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible && subtitle.isNotBlank(),
        enter = slideInVertically { -it / 2 } + fadeIn(),
        exit = slideOutVertically { -it / 2 } + fadeOut(),
        modifier = modifier,
    ) {
        val badgeColor = when (category) {
            VoiceCategory.TRAFFIC_LIGHT -> SignalRed
            VoiceCategory.GREEN_GO -> SignalGreen
            VoiceCategory.LANE_CHANGE -> Color(0xFF22D3EE)
            VoiceCategory.CAMERA -> SignalAmber
            VoiceCategory.TURN -> Color(0xFF60A5FA)
            VoiceCategory.SYSTEM -> Color(0xFF94A3B8)
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xEC0B1526),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EqualizerWaveform(active = isSpeaking, color = badgeColor)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "语音播报 · ${category.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun EqualizerWaveform(
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3",
    )

    Row(
        modifier = modifier
            .width(20.dp)
            .height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (active) (18f * fraction).dp else 5.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(color)
            )
        }
    }
}
