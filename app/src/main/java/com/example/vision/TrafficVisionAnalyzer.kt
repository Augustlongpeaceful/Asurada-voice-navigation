package com.example.vision

import android.graphics.Color
import android.os.SystemClock
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.DetectedLightState
import com.example.model.DetectedRoadSign
import com.example.model.LightDetectionResult
import com.example.model.NormalizedRect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Combined real-time CameraX analyzer:
 * 1. Lightweight HSV color-cluster detector for traffic light color state (NO countdown).
 *    Uses upper-frame region filtering + 5-frame majority-vote debouncing.
 * 2. Throttled on-device ML Kit OCR for road sign reading & tilt/perspective correction.
 */
class TrafficVisionAnalyzer(
    private val onLightDetected: (LightDetectionResult) -> Unit,
    private val onSignsDetected: (List<DetectedRoadSign>) -> Unit,
    private val onFrameTiming: (Long) -> Unit,
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val isOcrBusy = AtomicBoolean(false)
    private var lastOcrTimestampMs = 0L
    private val lightHistory = ArrayDeque<DetectedLightState>()
    private val maxHistorySize = 5

    @ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        val startMs = SystemClock.elapsedRealtime()

        // 1. Fast traffic light color detection directly on YUV planes (runs every frame)
        val rawLight = detectTrafficLightFromYuv(imageProxy)
        val stabilized = stabilizeLight(rawLight)
        onLightDetected(stabilized)

        // 2. Throttled ML Kit OCR for road signs (~650ms interval)
        val mediaImage = imageProxy.image
        val nowMs = SystemClock.elapsedRealtime()
        if (mediaImage != null &&
            nowMs - lastOcrTimestampMs >= 650L &&
            isOcrBusy.compareAndSet(false, true)
        ) {
            lastOcrTimestampMs = nowMs
            val rotation = imageProxy.imageInfo.rotationDegrees
            val frameW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
            val frameH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
            val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val detected = mutableListOf<DetectedRoadSign>()
                    for (block in visionText.textBlocks) {
                        val box = block.boundingBox
                        val normRect = if (box != null && frameW > 0 && frameH > 0) {
                            NormalizedRect(
                                left = (box.left.toFloat() / frameW).coerceIn(0f, 1f),
                                top = (box.top.toFloat() / frameH).coerceIn(0f, 1f),
                                right = (box.right.toFloat() / frameW).coerceIn(0f, 1f),
                                bottom = (box.bottom.toFloat() / frameH).coerceIn(0f, 1f),
                            )
                        } else {
                            null
                        }
                        val tilt = RoadSignCorrector.computeTiltDegrees(block.cornerPoints)
                        RoadSignCorrector.classifyAndCorrect(
                            rawText = block.text,
                            tiltDegrees = tilt,
                            normalizedRect = normRect,
                        )?.let { detected.add(it) }
                    }
                    onSignsDetected(detected)
                }
                .addOnCompleteListener {
                    isOcrBusy.set(false)
                    imageProxy.close()
                    onFrameTiming(SystemClock.elapsedRealtime() - startMs)
                }
        } else {
            imageProxy.close()
            onFrameTiming(SystemClock.elapsedRealtime() - startMs)
        }
    }

    fun close() {
        runCatching { recognizer.close() }
    }

    private fun stabilizeLight(raw: LightDetectionResult): LightDetectionResult {
        if (lightHistory.size >= maxHistorySize) {
            lightHistory.removeFirst()
        }
        lightHistory.addLast(raw.state)

        val counts = lightHistory.groupingBy { it }.eachCount()
        val winner = counts.maxByOrNull { it.value }
        val state = if (winner != null && winner.value >= 2) winner.key else DetectedLightState.UNKNOWN
        val stableCount = winner?.value ?: 0

        return raw.copy(
            state = state,
            stableFramesCount = stableCount,
        )
    }

    /**
     * Fast strided YUV_420_888 sampling in the upper 62% of the driving view.
     * Looks for localized bright high-saturation red / yellow / green signal light clusters.
     */
    private fun detectTrafficLightFromYuv(imageProxy: ImageProxy): LightDetectionResult {
        if (imageProxy.planes.size < 3) return LightDetectionResult()
        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0) return LightDetectionResult()

        val yPlane = imageProxy.planes[0]
        val uPlane = imageProxy.planes[1]
        val vPlane = imageProxy.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixStride = uPlane.pixelStride

        val step = (minOf(width, height) / 48).coerceAtLeast(6)
        val maxY = (height * 0.62f).toInt()
        val hsv = FloatArray(3)

        var redCount = 0
        var yellowCount = 0
        var greenCount = 0
        var redMinX = width
        var redMaxX = 0
        var redMinY = height
        var redMaxY = 0
        var yelMinX = width
        var yelMaxX = 0
        var yelMinY = height
        var yelMaxY = 0
        var grnMinX = width
        var grnMaxX = 0
        var grnMinY = height
        var grnMaxY = 0

        var totalSampled = 0
        var row = step
        while (row < maxY) {
            var col = step
            while (col < width - step) {
                totalSampled++
                val yIdx = row * yRowStride + col * yPixStride
                val uvIdx = (row / 2) * uvRowStride + (col / 2) * uvPixStride
                if (yIdx >= yBuf.limit() || uvIdx >= uBuf.limit() || uvIdx >= vBuf.limit()) {
                    col += step
                    continue
                }

                val y = (yBuf.get(yIdx).toInt() and 0xFF)
                if (y < 145) {
                    col += step
                    continue // Reject dark background pixels fast
                }
                val u = (uBuf.get(uvIdx).toInt() and 0xFF) - 128
                val v = (vBuf.get(uvIdx).toInt() and 0xFF) - 128

                val r = (y + 1.370705f * v).toInt().coerceIn(0, 255)
                val g = (y - 0.337633f * u - 0.698001f * v).toInt().coerceIn(0, 255)
                val b = (y + 1.732446f * u).toInt().coerceIn(0, 255)

                Color.RGBToHSV(r, g, b, hsv)
                val h = hsv[0]
                val s = hsv[1]
                val valB = hsv[2]

                when {
                    (h < 14f || h > 344f) && s > 0.56f && valB > 0.62f -> {
                        redCount++
                        if (col < redMinX) redMinX = col
                        if (col > redMaxX) redMaxX = col
                        if (row < redMinY) redMinY = row
                        if (row > redMaxY) redMaxY = row
                    }

                    h in 26f..54f && s > 0.56f && valB > 0.65f -> {
                        yellowCount++
                        if (col < yelMinX) yelMinX = col
                        if (col > yelMaxX) yelMaxX = col
                        if (row < yelMinY) yelMinY = row
                        if (row > yelMaxY) yelMaxY = row
                    }

                    h in 105f..175f && s > 0.45f && valB > 0.55f -> {
                        greenCount++
                        if (col < grnMinX) grnMinX = col
                        if (col > grnMaxX) grnMaxX = col
                        if (row < grnMinY) grnMinY = row
                        if (row > grnMaxY) grnMaxY = row
                    }
                }
                col += step
            }
            row += step
        }

        val minPixels = 3
        val maxPixels = (totalSampled * 0.14f).toInt().coerceAtLeast(35) // Ignore giant walls/trees

        val candidates = listOf(
            Triple(DetectedLightState.RED, redCount, toNorm(redMinX, redMinY, redMaxX, redMaxY, width, height)),
            Triple(DetectedLightState.YELLOW, yellowCount, toNorm(yelMinX, yelMinY, yelMaxX, yelMaxY, width, height)),
            Triple(DetectedLightState.GREEN, greenCount, toNorm(grnMinX, grnMinY, grnMaxX, grnMaxY, width, height)),
        ).filter { it.second in minPixels..maxPixels }

        val best = candidates.maxByOrNull { it.second } ?: return LightDetectionResult(
            state = DetectedLightState.UNKNOWN,
            confidence = 0f,
            timestampMs = System.currentTimeMillis(),
        )

        val conf = (best.second / 18f).coerceIn(0.35f, 0.94f)
        return LightDetectionResult(
            state = best.first,
            confidence = conf,
            normalizedRegion = best.third,
            timestampMs = System.currentTimeMillis(),
        )
    }

    private fun toNorm(
        minX: Int,
        minY: Int,
        maxX: Int,
        maxY: Int,
        w: Int,
        h: Int,
    ): NormalizedRect? {
        if (maxX <= minX || maxY <= minY) return null
        val pad = 0.03f
        return NormalizedRect(
            left = (minX.toFloat() / w - pad).coerceIn(0f, 1f),
            top = (minY.toFloat() / h - pad).coerceIn(0f, 1f),
            right = (maxX.toFloat() / w + pad).coerceIn(0f, 1f),
            bottom = (maxY.toFloat() / h + pad).coerceIn(0f, 1f),
        )
    }
}
