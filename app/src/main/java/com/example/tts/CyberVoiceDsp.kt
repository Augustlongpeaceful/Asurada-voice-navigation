package com.example.tts

import com.example.model.VoicePack
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Lightweight on-device PCM audio processor & synthesizer for cyber-mechanical (Asurada)
 * and holographic butler (Jarvis) navigation voice packs.
 *
 * All DSP coefficients are tuned so Mandarin speech stays 100% crisp and intelligible
 * while carrying unmistakable metallic/holographic character.
 */
object CyberVoiceDsp {

    data class DecodedPcm(
        val sampleRate: Int,
        val channels: Int,
        val samples: ShortArray,
    )

    /**
     * Synthesizes a short signature HUD telemetry chime before cyber AI utterances.
     */
    fun generateHudChimePcm(pack: VoicePack, sampleRate: Int = 22050): ShortArray? {
        return when (pack) {
            VoicePack.ASURADA_MECH -> {
                // Crisp dual-tone Asurada onboard cyber lock-on ping (880 Hz -> 1320 Hz)
                val seg1 = (sampleRate * 0.052).toInt()
                val gap = (sampleRate * 0.016).toInt()
                val seg2 = (sampleRate * 0.072).toInt()
                val out = ShortArray(seg1 + gap + seg2)
                for (i in 0 until seg1) {
                    val t = i.toDouble() / sampleRate
                    val env = sin(PI * i / seg1) * exp(-t * 14.0)
                    val wave = 0.72 * sin(2.0 * PI * 880.0 * t) + 0.28 * sin(2.0 * PI * 1760.0 * t)
                    out[i] = (wave * env * 13500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                val start2 = seg1 + gap
                for (i in 0 until seg2) {
                    val t = i.toDouble() / sampleRate
                    val env = sin(PI * i / seg2) * exp(-t * 12.0)
                    val wave = 0.70 * sin(2.0 * PI * 1318.5 * t) + 0.30 * sin(2.0 * PI * 2637.0 * t)
                    out[start2 + i] = (wave * env * 14500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                out
            }

            VoicePack.JARVIS_BUTLER -> {
                // Sleek warm Stark HUD harmonic chord pulse (440 Hz + 659 Hz + 880 Hz)
                val len = (sampleRate * 0.115).toInt()
                val out = ShortArray(len)
                for (i in 0 until len) {
                    val t = i.toDouble() / sampleRate
                    val attack = (i.toDouble() / (sampleRate * 0.014)).coerceAtMost(1.0)
                    val decay = exp(-t * 18.0)
                    val env = attack * decay
                    val wave = 0.55 * sin(2.0 * PI * 440.0 * t) +
                        0.30 * sin(2.0 * PI * 659.25 * t) +
                        0.15 * sin(2.0 * PI * 880.0 * t)
                    out[i] = (wave * env * 12500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                out
            }

            VoicePack.STANDARD_HUMAN -> null
        }
    }

    /**
     * Parses a 16-bit PCM WAV file produced by Android TextToSpeech.synthesizeToFile.
     */
    fun decodeWavFile(file: File): DecodedPcm? {
        if (!file.exists() || file.length() < 44L) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.size < 44) return null

        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") return null

        var offset = 12
        var sampleRate = 22050
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(offset + 4)
            val chunkDataStart = offset + 8
            if (chunkSize < 0 || chunkDataStart + chunkSize > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (chunkSize >= 16) {
                        channels = bb.getShort(chunkDataStart + 2).toInt().coerceIn(1, 2)
                        sampleRate = bb.getInt(chunkDataStart + 4).coerceIn(8000, 48000)
                        bitsPerSample = bb.getShort(chunkDataStart + 14).toInt()
                    }
                }
                "data" -> {
                    dataOffset = chunkDataStart
                    dataSize = chunkSize
                    break
                }
            }
            offset = chunkDataStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || bitsPerSample != 16 || dataSize < 4) return null

        val sampleCount = dataSize / 2
        val shorts = ShortArray(sampleCount)
        bb.position(dataOffset)
        bb.asShortBuffer().get(shorts)
        return DecodedPcm(sampleRate = sampleRate, channels = channels, samples = shorts)
    }

    /**
     * Applies voice-pack-specific DSP onto decoded 16-bit PCM speech samples.
     */
    fun processVoicePcm(pcm: DecodedPcm, pack: VoicePack): ShortArray {
        val src = pcm.samples
        if (src.isEmpty() || pack == VoicePack.STANDARD_HUMAN) return src

        // Mix down to mono if TTS returned stereo, so comb/reverb delays stay phase-coherent
        val mono: FloatArray = if (pcm.channels == 2) {
            FloatArray(src.size / 2) { idx ->
                ((src[idx * 2].toInt() + src[idx * 2 + 1].toInt()) * 0.5f) / 32768f
            }
        } else {
            FloatArray(src.size) { idx -> src[idx] / 32768f }
        }

        val sr = pcm.sampleRate
        val out = ShortArray(mono.size)

        when (pack) {
            VoicePack.ASURADA_MECH -> {
                // Cybernetic Asurada onboard AI:
                // 1) Crisp high-presence emphasis + 11.5ms metallic comb resonance
                // 2) Subtle 66Hz ring-modulation sheen (0.14 depth) for unmistakable robotic AI feel
                val combDelay = (sr * 0.0115).toInt().coerceAtLeast(16)
                val combBuf = FloatArray(combDelay)
                var combIdx = 0
                var prevX = 0f
                val twoPiOverSr = (2.0 * PI / sr).toFloat()

                for (i in mono.indices) {
                    val x = mono[i]
                    // Crisp vocal presence pre-emphasis
                    val crisp = x + 0.24f * (x - prevX)
                    prevX = x

                    val delayed = combBuf[combIdx]
                    val combOut = crisp + 0.30f * delayed
                    combBuf[combIdx] = (crisp + 0.28f * delayed).coerceIn(-1.2f, 1.2f)
                    combIdx = (combIdx + 1) % combDelay

                    // Gentle robotic carrier modulation (preserves 100% Chinese clarity)
                    val carrier = 0.86f + 0.14f * sin((66.0f * twoPiOverSr * i).toDouble()).toFloat()
                    val shaped = tanh((combOut * carrier * 1.12f).toDouble()).toFloat()
                    out[i] = (shaped * 31500f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }

            VoicePack.JARVIS_BUTLER -> {
                // Holographic Iron-Man helmet / studio AI butler:
                // Warm low-mid body + dual micro-tap holographic cockpit resonance (18ms + 34ms)
                val d1 = (sr * 0.018).toInt().coerceAtLeast(16)
                val d2 = (sr * 0.034).toInt().coerceAtLeast(32)
                val buf1 = FloatArray(d1)
                val buf2 = FloatArray(d2)
                var i1 = 0
                var i2 = 0
                var lp = 0f
                val twoPiOverSr = (2.0 * PI / sr).toFloat()

                for (i in mono.indices) {
                    val x = mono[i]
                    // Subtle warm low-mid polish
                    lp += 0.35f * (x - lp)
                    val warm = 0.84f * x + 0.16f * lp

                    val tap1 = buf1[i1]
                    val tap2 = buf2[i2]
                    val holo = warm + 0.18f * tap1 + 0.11f * tap2

                    buf1[i1] = (warm + 0.16f * tap1).coerceIn(-1.1f, 1.1f)
                    buf2[i2] = (warm + 0.14f * tap2).coerceIn(-1.1f, 1.1f)
                    i1 = (i1 + 1) % d1
                    i2 = (i2 + 1) % d2

                    // Ultra-subtle holographic harmonic shimmer (5% depth)
                    val shimmer = 0.95f + 0.05f * sin((92.0f * twoPiOverSr * i).toDouble()).toFloat()
                    val shaped = tanh((holo * shimmer * 1.08f).toDouble()).toFloat()
                    out[i] = (shaped * 31500f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }

            VoicePack.STANDARD_HUMAN -> return src
        }
        return out
    }
}
