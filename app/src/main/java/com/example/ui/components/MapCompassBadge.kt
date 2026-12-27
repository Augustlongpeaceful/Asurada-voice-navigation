package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface as AndroidSurface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalRed
import kotlin.math.roundToInt

/**
 * Minimalist circular white map compass button with two-state orientation toggle:
 * - Tap once -> switch map to North-Up (正北朝上, needle locked straight North)
 * - Tap again -> restore map to Heading-Up (行进方向朝上, needle dynamically tracks North)
 * Also supports free drag repositioning when onDragDelta is provided.
 */
@Composable
fun MapCompassBadge(
    isNorthUpMode: Boolean,
    onToggleCompass: (currentAzimuthDegrees: Float) -> Unit,
    modifier: Modifier = Modifier,
    careMode: Boolean = false,
    fallbackBearingDegrees: Float? = null,
    onDragStart: () -> Unit = {},
    onDragDelta: ((Offset) -> Unit)? = null,
    onDragEnd: () -> Unit = {},
) {
    val context = LocalContext.current
    var sensorAzimuth by remember { mutableFloatStateOf(fallbackBearingDegrees ?: 0f) }
    var hasSensorFix by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }

    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        if (sensorManager == null) {
            onDispose { }
        } else {
            val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

            val gravity = FloatArray(3)
            val geomagnetic = FloatArray(3)
            var hasGravity = false
            var hasMag = false
            val rotMatrix = FloatArray(9)
            val remappedMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var smoothedAzimuth = sensorAzimuth

            fun applyRemappedOrientation(sourceMatrix: FloatArray) {
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                    ?: AndroidSurface.ROTATION_0
                val (axisX, axisY) = when (rotation) {
                    AndroidSurface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    AndroidSurface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    AndroidSurface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(sourceMatrix, axisX, axisY, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, orientation)
                val rawDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                val delta = ((rawDeg - smoothedAzimuth + 540f) % 360f) - 180f
                smoothedAzimuth = ((smoothedAzimuth + delta * 0.22f) + 360f) % 360f
                sensorAzimuth = smoothedAzimuth
                hasSensorFix = true
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                            applyRemappedOrientation(rotMatrix)
                        }

                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, gravity, 0, 3)
                            hasGravity = true
                            if (hasMag && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                                applyRemappedOrientation(rotMatrix)
                            }
                        }

                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                            hasMag = true
                            if (hasGravity && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                                applyRemappedOrientation(rotMatrix)
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (rotationVector != null) {
                sensorManager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
            } else {
                accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
                magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            }

            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    // Prefer active route/GPS travel bearing when provided, otherwise live sensor heading
    val effectiveAzimuth = when {
        fallbackBearingDegrees != null -> ((fallbackBearingDegrees % 360f) + 360f) % 360f
        hasSensorFix -> sensorAzimuth
        else -> 0f
    }
    val headingInt = effectiveAzimuth.roundToInt() % 360
    val cardinal = cardinalLabelZh(effectiveAzimuth)

    // In North-Up mode, map North is straight up (0 deg); in Heading-Up mode, needle rotates to -heading
    val targetNeedleAngle = if (isNorthUpMode) 0f else -effectiveAzimuth
    val animatedNeedleRotation by animateFloatAsState(
        targetValue = targetNeedleAngle,
        animationSpec = tween(durationMillis = 180),
        label = "compass_needle_rotation",
    )

    val buttonSize = if (careMode) 56.dp else 48.dp
    val dialSize = if (careMode) 32.dp else 26.dp
    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "compass_drag_scale",
    )
    val elevation by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        label = "compass_drag_elevation",
    )

    val dragModifier = if (onDragDelta != null) {
        Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = {
                    isDragging = true
                    latestOnDragStart()
                },
                onDragEnd = {
                    isDragging = false
                    latestOnDragEnd()
                },
                onDragCancel = {
                    isDragging = false
                    latestOnDragEnd()
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    latestOnDragDelta?.invoke(dragAmount)
                },
            )
        }
    } else {
        Modifier
    }

    val accessibilityLabel = if (isNorthUpMode) {
        "地图指南针，当前正北朝上，点击恢复行进方向朝上"
    } else {
        "地图指南针，当前行进方向朝上，朝向$cardinal ${headingInt}度，点击切换正北朝上"
    }

    Surface(
        onClick = { onToggleCompass(effectiveAzimuth) },
        shape = CircleShape,
        color = Color.White,
        shadowElevation = elevation,
        border = BorderStroke(
            width = if (isNorthUpMode) 1.5.dp else 1.dp,
            color = if (isNorthUpMode) NavPrimaryBlue.copy(alpha = 0.72f) else Color(0xFFE2E8F0),
        ),
        modifier = modifier
            .scale(dragScale)
            .size(buttonSize)
            .semantics {
                contentDescription = accessibilityLabel
            }
            .testTag("map_compass_badge")
            .then(dragModifier),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(dialSize)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension / 2f - 1.5f
                val ringColor = if (isNorthUpMode) NavPrimaryBlue.copy(alpha = 0.35f) else Color(0xFFCBD5E1)
                val southColor = Color(0xFF94A3B8)

                // Subtle minimalist compass ring
                drawCircle(
                    color = ringColor,
                    radius = r,
                    style = Stroke(width = 1.6f),
                )

                rotate(degrees = animatedNeedleRotation, pivot = Offset(cx, cy)) {
                    // North needle (crisp red)
                    val northPath = Path().apply {
                        moveTo(cx, cy - r * 0.82f)
                        lineTo(cx - r * 0.28f, cy)
                        lineTo(cx + r * 0.28f, cy)
                        close()
                    }
                    drawPath(northPath, color = SignalRed)

                    // South needle (clean cool slate)
                    val southPath = Path().apply {
                        moveTo(cx, cy + r * 0.82f)
                        lineTo(cx - r * 0.26f, cy)
                        lineTo(cx + r * 0.26f, cy)
                        close()
                    }
                    drawPath(southPath, color = southColor)

                    // Center white pivot pin
                    drawCircle(color = Color.White, radius = r * 0.14f, center = Offset(cx, cy))
                }
            }
        }
    }
}

private fun cardinalLabelZh(azimuth: Float): String {
    val norm = ((azimuth % 360f) + 360f) % 360f
    return when {
        norm < 22.5f || norm >= 337.5f -> "正北"
        norm < 67.5f -> "东北"
        norm < 112.5f -> "正东"
        norm < 157.5f -> "东南"
        norm < 202.5f -> "正南"
        norm < 247.5f -> "西南"
        norm < 292.5f -> "正西"
        else -> "西北"
    }
}
