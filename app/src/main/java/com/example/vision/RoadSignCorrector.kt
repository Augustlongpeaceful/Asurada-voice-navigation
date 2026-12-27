package com.example.vision

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Point
import com.example.model.DetectedRoadSign
import com.example.model.NormalizedRect
import com.example.model.RoadSignKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Handles road sign perspective/tilt angle measurement, bitmap deskewing (路牌矫正),
 * speed limit extraction, and OCR typo normalization against known Utrecht street names.
 */
object RoadSignCorrector {

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val validSpeedLimits = setOf(20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120, 130)

    private val knownUtrechtRoads = listOf(
        "Jaarbeursplein",
        "Catharijnesingel",
        "Vredenburg",
        "Weerdsingel",
        "Wittevrouwensingel",
        "Biltstraat",
        "Maliebaan",
        "Waterlinieweg",
        "De Berekuil",
        "Archimedeslaan",
        "Leuvenlaan",
        "Heidelberglaan",
        "Utrecht Science Park",
        "Beneluxlaan",
        "24 Oktoberplein",
        "Graadt van Roggenweg",
        "Westplein",
        "Utrecht Centraal",
        "Neude",
        "Domplein",
    )

    private val speedRegex = Regex("""\b(20|30|40|50|60|70|80|90|100|110|120|130)\b""")

    /** Computes tilt/roll angle in degrees from the top edge of ML Kit cornerPoints. */
    fun computeTiltDegrees(cornerPoints: Array<Point>?): Float {
        if (cornerPoints == null || cornerPoints.size < 2) return 0f
        val dx = (cornerPoints[1].x - cornerPoints[0].x).toDouble()
        val dy = (cornerPoints[1].y - cornerPoints[0].y).toDouble()
        if (dx == 0.0 && dy == 0.0) return 0f
        val deg = Math.toDegrees(atan2(dy, dx)).toFloat()
        return deg.coerceIn(-45f, 45f)
    }

    /** Deskews a cropped/full road sign bitmap using the detected tilt angle (or 4-point quad when supplied). */
    fun deskewBitmap(source: Bitmap, tiltDegrees: Float, cornerPoints: Array<Point>? = null): Bitmap {
        val w = source.width.toFloat()
        val h = source.height.toFloat()
        if (w <= 0f || h <= 0f) return source

        // 4-point projective rectification when quadrilateral points are clear
        if (cornerPoints != null && cornerPoints.size == 4) {
            val srcPts = floatArrayOf(
                cornerPoints[0].x.toFloat(), cornerPoints[0].y.toFloat(),
                cornerPoints[1].x.toFloat(), cornerPoints[1].y.toFloat(),
                cornerPoints[2].x.toFloat(), cornerPoints[2].y.toFloat(),
                cornerPoints[3].x.toFloat(), cornerPoints[3].y.toFloat(),
            )
            val dstPts = floatArrayOf(
                0f, 0f,
                w, 0f,
                w, h,
                0f, h,
            )
            val polyMatrix = Matrix()
            val valid = polyMatrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
            if (valid) {
                return runCatching {
                    Bitmap.createBitmap(source, 0, 0, source.width, source.height, polyMatrix, true)
                }.getOrDefault(source)
            }
        }

        // Fallback smooth rotation deskew
        if (abs(tiltDegrees) < 0.8f) return source
        val rot = Matrix().apply { postRotate(-tiltDegrees, w / 2f, h / 2f) }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, rot, true)
        }.getOrDefault(source)
    }

    /** Parses an OCR text block into a structured, corrected road sign if relevant. */
    fun classifyAndCorrect(
        rawText: String,
        tiltDegrees: Float,
        normalizedRect: NormalizedRect?,
    ): DetectedRoadSign? {
        val cleaned = rawText
            .replace('\n', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.length < 2) return null

        val ts = timeFormat.format(Date())
        val lower = cleaned.lowercase(Locale.ROOT)

        // 1. Check speed limit signs (e.g. "50", "max 30", "70 km/h", or OCR glitch "5O" / "S0")
        val normalizedDigits = cleaned
            .replace('O', '0')
            .replace('o', '0')
            .replace('S', '5')
            .replace('l', '1')
        val looksLikeSpeedContext = normalizedDigits.length <= 10 ||
            lower.contains("km") || lower.contains("max") || lower.contains("zone")
        if (looksLikeSpeedContext) {
            val match = speedRegex.find(normalizedDigits)
            val parsedSpeed = match?.value?.toIntOrNull()
            if (parsedSpeed != null && parsedSpeed in validSpeedLimits) {
                val correctedLabel = "限速 $parsedSpeed km/h"
                return DetectedRoadSign(
                    id = "speed_${parsedSpeed}_${System.currentTimeMillis()}",
                    kind = RoadSignKind.SPEED_LIMIT,
                    rawText = cleaned,
                    correctedText = correctedLabel,
                    speedLimitKmh = parsedSpeed,
                    tiltAngleDegrees = tiltDegrees,
                    boundingBox = normalizedRect,
                    confidence = if (abs(tiltDegrees) < 12f) 0.91f else 0.78f,
                    wasCorrected = cleaned != "$parsedSpeed" || abs(tiltDegrees) >= 1.5f,
                    timestampText = ts,
                )
            }
        }

        // 2. Fuzzy-match against known Utrecht road names (corrects OCR tilts/char errors like "B1ltstraat" -> "Biltstraat")
        if (cleaned.length in 4..32) {
            val deglitched = cleaned
                .replace('1', 'l')
                .replace('0', 'o')
                .replace('5', 's')
            var bestRoad: String? = null
            var bestDist = Int.MAX_VALUE
            for (road in knownUtrechtRoads) {
                val dist = levenshtein(deglitched.lowercase(Locale.ROOT), road.lowercase(Locale.ROOT))
                val threshold = when {
                    road.length <= 6 -> 2
                    road.length <= 12 -> 3
                    else -> 4
                }
                if (dist <= threshold && dist < bestDist) {
                    bestDist = dist
                    bestRoad = road
                }
            }
            if (bestRoad != null) {
                val changed = !cleaned.equals(bestRoad, ignoreCase = false) || abs(tiltDegrees) >= 1.5f
                return DetectedRoadSign(
                    id = "road_${bestRoad.hashCode()}_${System.currentTimeMillis()}",
                    kind = RoadSignKind.STREET_NAME,
                    rawText = cleaned,
                    correctedText = bestRoad,
                    speedLimitKmh = null,
                    tiltAngleDegrees = tiltDegrees,
                    boundingBox = normalizedRect,
                    confidence = (1f - bestDist * 0.12f).coerceIn(0.60f, 0.96f),
                    wasCorrected = changed,
                    timestampText = ts,
                )
            }
        }

        // 3. Dutch/EU street suffixes as general directional/street sign detection
        val isLikelyRoadSign = lower.endsWith("straat") || lower.endsWith("laan") ||
            lower.endsWith("weg") || lower.endsWith("plein") || lower.endsWith("singel") ||
            lower.endsWith("gracht") || lower.endsWith("kade") || lower.contains("utrecht") ||
            lower.contains("centrum") || lower.contains("science") || lower.contains("路") ||
            lower.contains("街") || lower.contains("出口")
        if (isLikelyRoadSign && cleaned.length in 4..28) {
            val corrected = cleaned.replaceFirstChar { it.uppercaseChar() }
            return DetectedRoadSign(
                id = "info_${corrected.hashCode()}_${System.currentTimeMillis()}",
                kind = RoadSignKind.DIRECTION_INFO,
                rawText = cleaned,
                correctedText = corrected,
                tiltAngleDegrees = tiltDegrees,
                boundingBox = normalizedRect,
                confidence = 0.72f,
                wasCorrected = abs(tiltDegrees) >= 1.5f || cleaned != corrected,
                timestampText = ts,
            )
        }

        return null
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(
                    curr[j] + 1,
                    prev[j + 1] + 1,
                    prev[j] + cost,
                )
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
