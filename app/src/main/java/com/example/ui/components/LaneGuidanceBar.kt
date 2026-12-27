package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LaneDirection
import com.example.model.LaneGuidance
import com.example.model.LaneInfo
import com.example.ui.theme.HudLaneBarBg
import com.example.ui.theme.SignalGreenDark
import com.example.ui.theme.TabularNumericStyle

/**
 * Amap-inspired lane-level guidance strip:
 * highlights recommended lanes in bright white/emerald and explicitly labels which side & lane numbers to take.
 */
@Composable
fun LaneGuidanceBar(
    guidance: LaneGuidance,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(HudLaneBarBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            guidance.lanes.forEachIndexed { idx, lane ->
                LaneCell(
                    lane = lane,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                if (idx < guidance.lanes.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color.White.copy(alpha = 0.22f))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Side & exact lane number callout pill
        Surface(
            color = SignalGreenDark.copy(alpha = 0.18f),
            shape = RoundedCornerShape(100.dp),
            modifier = Modifier.border(
                width = 1.dp,
                color = SignalGreenDark.copy(alpha = 0.45f),
                shape = RoundedCornerShape(100.dp),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "建议变道",
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalGreenDark,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${guidance.fullHint} · ${guidance.actionSummary}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun LaneCell(
    lane: LaneInfo,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (lane.isRecommended) {
        SignalGreenDark.copy(alpha = 0.24f)
    } else {
        Color.Transparent
    }
    val borderColor = if (lane.isRecommended) {
        SignalGreenDark.copy(alpha = 0.7f)
    } else {
        Color.Transparent
    }

    Column(
        modifier = modifier
            .width(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(modifier = Modifier.size(width = 30.dp, height = 28.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val activeColor = Color.White
            val dimColor = Color.White.copy(alpha = 0.30f)

            val primaryDir = lane.recommendedDirection
            lane.directions.forEach { dir ->
                val isHighlighted = lane.isRecommended && (
                    primaryDir == null ||
                        primaryDir == dir ||
                        (dir == LaneDirection.STRAIGHT_LEFT &&
                            (primaryDir == LaneDirection.LEFT || primaryDir == LaneDirection.STRAIGHT)) ||
                        (dir == LaneDirection.STRAIGHT_RIGHT &&
                            (primaryDir == LaneDirection.RIGHT || primaryDir == LaneDirection.STRAIGHT))
                )
                val color = if (isHighlighted) activeColor else dimColor
                val stroke = Stroke(
                    width = if (isHighlighted) 3.2.dp.toPx() else 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                drawLaneArrow(dir, cx, w, h, color, stroke)
            }
        }
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = "${lane.index}",
            style = TabularNumericStyle.copy(fontSize = 10.sp),
            color = if (lane.isRecommended) SignalGreenDark else Color.White.copy(alpha = 0.45f),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLaneArrow(
    direction: LaneDirection,
    cx: Float,
    w: Float,
    h: Float,
    color: Color,
    stroke: Stroke,
) {
    val bottomY = h * 0.90f
    val topY = h * 0.14f
    val midY = h * 0.48f

    when (direction) {
        LaneDirection.STRAIGHT -> {
            drawLine(color, Offset(cx, bottomY), Offset(cx, topY), stroke.width, StrokeCap.Round)
            val head = Path().apply {
                moveTo(cx - w * 0.18f, topY + h * 0.22f)
                lineTo(cx, topY)
                lineTo(cx + w * 0.18f, topY + h * 0.22f)
            }
            drawPath(head, color, style = stroke)
        }

        LaneDirection.LEFT -> {
            val stem = Path().apply {
                moveTo(cx + w * 0.16f, bottomY)
                lineTo(cx + w * 0.16f, midY)
                lineTo(w * 0.14f, midY)
            }
            drawPath(stem, color, style = stroke)
            val head = Path().apply {
                moveTo(w * 0.30f, midY - h * 0.18f)
                lineTo(w * 0.14f, midY)
                lineTo(w * 0.30f, midY + h * 0.18f)
            }
            drawPath(head, color, style = stroke)
        }

        LaneDirection.RIGHT -> {
            val stem = Path().apply {
                moveTo(cx - w * 0.16f, bottomY)
                lineTo(cx - w * 0.16f, midY)
                lineTo(w * 0.86f, midY)
            }
            drawPath(stem, color, style = stroke)
            val head = Path().apply {
                moveTo(w * 0.70f, midY - h * 0.18f)
                lineTo(w * 0.86f, midY)
                lineTo(w * 0.70f, midY + h * 0.18f)
            }
            drawPath(head, color, style = stroke)
        }

        LaneDirection.STRAIGHT_LEFT -> {
            drawLaneArrow(LaneDirection.STRAIGHT, cx, w, h, color, stroke)
            val branch = Path().apply {
                moveTo(cx, midY + h * 0.10f)
                lineTo(w * 0.18f, midY - h * 0.10f)
            }
            drawPath(branch, color, style = stroke)
            val head = Path().apply {
                moveTo(w * 0.32f, midY - h * 0.22f)
                lineTo(w * 0.16f, midY - h * 0.12f)
                lineTo(w * 0.22f, midY + h * 0.06f)
            }
            drawPath(head, color, style = stroke)
        }

        LaneDirection.STRAIGHT_RIGHT -> {
            drawLaneArrow(LaneDirection.STRAIGHT, cx, w, h, color, stroke)
            val branch = Path().apply {
                moveTo(cx, midY + h * 0.10f)
                lineTo(w * 0.82f, midY - h * 0.10f)
            }
            drawPath(branch, color, style = stroke)
            val head = Path().apply {
                moveTo(w * 0.68f, midY - h * 0.22f)
                lineTo(w * 0.84f, midY - h * 0.12f)
                lineTo(w * 0.78f, midY + h * 0.06f)
            }
            drawPath(head, color, style = stroke)
        }

        LaneDirection.U_TURN -> {
            val uPath = Path().apply {
                moveTo(cx + w * 0.22f, bottomY)
                lineTo(cx + w * 0.22f, topY + h * 0.20f)
                cubicTo(
                    cx + w * 0.22f, topY - h * 0.02f,
                    cx - w * 0.20f, topY - h * 0.02f,
                    cx - w * 0.20f, topY + h * 0.22f,
                )
                lineTo(cx - w * 0.20f, h * 0.72f)
            }
            drawPath(uPath, color, style = stroke)
            val head = Path().apply {
                moveTo(cx - w * 0.34f, h * 0.56f)
                lineTo(cx - w * 0.20f, h * 0.74f)
                lineTo(cx - w * 0.06f, h * 0.56f)
            }
            drawPath(head, color, style = stroke)
        }
    }
}
