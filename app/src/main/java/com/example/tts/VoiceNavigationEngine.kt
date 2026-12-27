package com.example.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.model.TtsStatus
import com.example.model.VoiceCategory
import com.example.model.VoiceLogEntry
import com.example.model.VoicePack
import com.example.model.VoicePriority
import com.example.model.VoiceSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * On-device automotive TextToSpeech & cyber-voice DSP engine:
 * - Prefers Simplified Chinese (zh-CN) with graceful fallback
 * - Applies real PCM mechanical resonance (Asurada AI) and holographic cockpit reverb (Jarvis Butler)
 *   via synthesizeToFile + AudioTrack, with automatic fallback to direct TTS playback
 * - Plays signature synthesized HUD telemetry chimes before key announcements
 * - Always updates live subtitle state & broadcast log even if emulator audio is muted
 */
class VoiceNavigationEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val idCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val synthesisWaiters = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val playbackMutex = Mutex()

    private var tts: TextToSpeech? = null
    private var toneGenerator: ToneGenerator? = null
    private var focusRequest: AudioFocusRequest? = null
    private var subtitleClearJob: Job? = null
    private var activeSpeakJob: Job? = null

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    private var defaultChineseVoice: Voice? = null
    private var deepChineseVoice: Voice? = null
    private var lastPrefixPack: VoicePack? = null
    private var lastPrefixElapsedMs: Long = -1L

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private val _logs = MutableStateFlow<List<VoiceLogEntry>>(emptyList())
    val logs: StateFlow<List<VoiceLogEntry>> = _logs.asStateFlow()

    init {
        initToneGenerator()
        initTts()
    }

    private fun initToneGenerator() {
        runCatching {
            toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 48)
        }
    }

    private fun initTts() {
        tts = TextToSpeech(appContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val simplifiedResult = engine.setLanguage(Locale.SIMPLIFIED_CHINESE)
                val chineseAvailable = simplifiedResult != TextToSpeech.LANG_MISSING_DATA &&
                    simplifiedResult != TextToSpeech.LANG_NOT_SUPPORTED

                if (!chineseAvailable) {
                    val fallback = engine.setLanguage(Locale.CHINESE)
                    if (fallback == TextToSpeech.LANG_MISSING_DATA ||
                        fallback == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.setLanguage(Locale.getDefault())
                    }
                }

                // Discover installed Chinese voices so Jarvis/Asurada can prefer deep/male voices when present
                runCatching {
                    defaultChineseVoice = engine.voice
                    val zhVoices = engine.voices.orEmpty().filter { v ->
                        val lang = v.locale?.language.orEmpty()
                        lang.equals("zh", ignoreCase = true) && !v.isNetworkConnectionRequired
                    }
                    deepChineseVoice = zhVoices.firstOrNull { v ->
                        val lower = v.name.lowercase(Locale.ROOT)
                        lower.contains("male") || lower.contains("cbd") || lower.contains("zho-m") ||
                            lower.contains("zh-cn-x-cbd") || lower.contains("zh-cn-x-h")
                    } ?: zhVoices.firstOrNull()
                }

                engine.setAudioAttributes(navAudioAttributes())

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId?.startsWith("synth_") != true) {
                            _status.update { it.copy(isSpeaking = true) }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId != null && synthesisWaiters.containsKey(utteranceId)) {
                            synthesisWaiters.remove(utteranceId)?.complete(true)
                            return
                        }
                        abandonFocus()
                        _status.update { it.copy(isSpeaking = false) }
                        scheduleSubtitleClear(delayMs = 2600L)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId != null && synthesisWaiters.containsKey(utteranceId)) {
                            synthesisWaiters.remove(utteranceId)?.complete(false)
                            return
                        }
                        abandonFocus()
                        _status.update { it.copy(isSpeaking = false) }
                        scheduleSubtitleClear(delayMs = 2800L)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (utteranceId != null && synthesisWaiters.containsKey(utteranceId)) {
                            synthesisWaiters.remove(utteranceId)?.complete(false)
                            return
                        }
                        abandonFocus()
                        _status.update { it.copy(isSpeaking = false) }
                        scheduleSubtitleClear(delayMs = 2800L)
                    }
                })

                val defaultEngineName = engine.defaultEngine
                    ?.substringAfterLast('.')
                    ?.ifBlank { "系统语音引擎" }
                    ?: "系统语音引擎"

                _status.update {
                    it.copy(
                        isReady = true,
                        hasChineseVoice = chineseAvailable,
                        engineName = defaultEngineName,
                    )
                }
            } else {
                _status.update {
                    it.copy(
                        isReady = false,
                        hasChineseVoice = false,
                        engineName = "语音引擎不可用（仅显示字幕）",
                    )
                }
            }
        }
    }

    fun speak(
        text: String,
        settings: VoiceSettings,
        category: VoiceCategory,
        priority: VoicePriority = VoicePriority.NORMAL,
        ignoreMute: Boolean = false,
    ) {
        if (text.isBlank()) return

        val pack = settings.voicePack
        val nowMs = SystemClock.elapsedRealtime()
        val canUsePrefix = pack != VoicePack.STANDARD_HUMAN &&
            category != VoiceCategory.SYSTEM &&
            (lastPrefixPack != pack || lastPrefixElapsedMs < 0L || (nowMs - lastPrefixElapsedMs) >= VOICE_PACK_PREFIX_COOLDOWN_MS)

        val styledText = VoicePromptFormatter.applyVoicePackFlavor(
            baseText = text,
            pack = pack,
            category = category,
            allowPrefix = canUsePrefix,
        )
        if (canUsePrefix && styledText != text.trim()) {
            lastPrefixPack = pack
            lastPrefixElapsedMs = nowMs
        }

        val effectiveRate = (settings.speechRate * pack.rateMultiplier).coerceIn(0.75f, 1.50f)
        val effectivePitch = (settings.speechPitch * pack.pitchMultiplier).coerceIn(0.68f, 1.35f)

        // Always record in history & update subtitle bar so user sees what is announced
        appendLog(styledText, category, priority)
        showSubtitle(styledText, category, autoDurationMs = estimateDurationMs(styledText, effectiveRate))

        if (settings.isMuted && !ignoreMute) return

        val engine = tts
        if (engine == null || !_status.value.isReady) return

        val shouldInterrupt = priority == VoicePriority.CRITICAL || priority == VoicePriority.HIGH
        if (shouldInterrupt) {
            activeSpeakJob?.cancel()
            stopActiveAudioTrack()
            runCatching { engine.stop() }
        }

        val playChime = settings.enableChimeTone &&
            (shouldInterrupt || pack != VoicePack.STANDARD_HUMAN)

        val job = scope.launch {
            playbackMutex.withLock {
                if (!isActive) return@withLock
                requestFocus()
                configureTtsVoice(engine, pack, effectiveRate, effectivePitch)

                if (playChime) {
                    val chimePcm = CyberVoiceDsp.generateHudChimePcm(pack)
                    if (chimePcm != null) {
                        withContext(Dispatchers.IO) {
                            playPcmBlocking(chimePcm, sampleRate = 22050)
                        }
                    } else {
                        runCatching {
                            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 85)
                        }
                        delay(90L)
                    }
                }

                if (!isActive) return@withLock

                if (pack == VoicePack.STANDARD_HUMAN) {
                    val queueMode = if (shouldInterrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    val utteranceId = "nav_${idCounter.getAndIncrement()}"
                    engine.speak(styledText, queueMode, null, utteranceId)
                } else {
                    val playedWithDsp = synthesizeAndPlayWithDsp(engine, styledText, pack)
                    if (!playedWithDsp && isActive) {
                        // Bulletproof fallback to direct TTS if device engine declines synthesizeToFile
                        val utteranceId = "nav_${idCounter.getAndIncrement()}"
                        engine.speak(styledText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                    }
                }
            }
        }
        activeSpeakJob = job
    }

    private fun configureTtsVoice(
        engine: TextToSpeech,
        pack: VoicePack,
        rate: Float,
        pitch: Float,
    ) {
        runCatching {
            when (pack) {
                VoicePack.JARVIS_BUTLER, VoicePack.ASURADA_MECH -> {
                    deepChineseVoice?.let { engine.voice = it }
                }
                VoicePack.STANDARD_HUMAN -> {
                    defaultChineseVoice?.let { engine.voice = it }
                }
            }
        }
        engine.setSpeechRate(rate)
        engine.setPitch(pitch)
    }

    private suspend fun synthesizeAndPlayWithDsp(
        engine: TextToSpeech,
        text: String,
        pack: VoicePack,
    ): Boolean {
        val utteranceId = "synth_${idCounter.getAndIncrement()}"
        val wavFile = File(appContext.cacheDir, "$utteranceId.wav")
        val waiter = CompletableDeferred<Boolean>()
        synthesisWaiters[utteranceId] = waiter

        val started = runCatching {
            engine.synthesizeToFile(text, null, wavFile, utteranceId) == TextToSpeech.SUCCESS
        }.getOrDefault(false)

        if (!started) {
            synthesisWaiters.remove(utteranceId)
            wavFile.delete()
            return false
        }

        val ok = withTimeoutOrNull(3800L) { waiter.await() } ?: false
        synthesisWaiters.remove(utteranceId)
        if (!ok) {
            wavFile.delete()
            return false
        }

        val processedPair = withContext(Dispatchers.Default) {
            val decoded = CyberVoiceDsp.decodeWavFile(wavFile)
            wavFile.delete()
            if (decoded == null) null
            else decoded.sampleRate to CyberVoiceDsp.processVoicePcm(decoded, pack)
        } ?: return false

        _status.update { it.copy(isSpeaking = true) }
        return try {
            withContext(Dispatchers.IO) {
                playPcmBlocking(processedPair.second, processedPair.first)
            }
            true
        } finally {
            abandonFocus()
            _status.update { it.copy(isSpeaking = false) }
            scheduleSubtitleClear(delayMs = 2400L)
        }
    }

    private fun playPcmBlocking(samples: ShortArray, sampleRate: Int) {
        if (samples.isEmpty()) return
        val byteLen = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(navAudioAttributes())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf.coerceAtLeast(8192))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        activeAudioTrack = track
        try {
            track.play()
            var offset = 0
            val chunkSize = 2048
            while (offset < samples.size && activeAudioTrack === track) {
                val count = minOf(chunkSize, samples.size - offset)
                val written = track.write(samples, offset, count)
                if (written <= 0) break
                offset += written
            }
            if (activeAudioTrack === track) {
                // Allow hardware audio buffer to finish draining cleanly
                val tailMs = ((minBuf.toDouble() / (sampleRate * 2.0)) * 1000.0).toLong().coerceIn(40L, 180L)
                Thread.sleep(tailMs)
            }
        } catch (_: InterruptedException) {
            // Interrupted by higher-priority announcement
        } catch (_: Throwable) {
            // Ignore hardware track interruption during teardown
        } finally {
            if (activeAudioTrack === track) {
                activeAudioTrack = null
            }
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
    }

    private fun stopActiveAudioTrack() {
        val current = activeAudioTrack
        activeAudioTrack = null
        if (current != null) {
            runCatching {
                current.pause()
                current.flush()
                current.stop()
                current.release()
            }
        }
    }

    private fun navAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    fun stopSpeaking() {
        activeSpeakJob?.cancel()
        activeSpeakJob = null
        synthesisWaiters.values.forEach { it.complete(false) }
        synthesisWaiters.clear()
        stopActiveAudioTrack()
        runCatching { tts?.stop() }
        abandonFocus()
        _status.update { it.copy(isSpeaking = false) }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun release() {
        subtitleClearJob?.cancel()
        stopSpeaking()
        runCatching { toneGenerator?.release() }
        runCatching { tts?.shutdown() }
        tts = null
        toneGenerator = null
    }

    private fun appendLog(message: String, category: VoiceCategory, priority: VoicePriority) {
        val entry = VoiceLogEntry(
            id = idCounter.getAndIncrement(),
            timestampText = timeFormat.format(Date()),
            message = message,
            category = category,
            priority = priority,
        )
        _logs.update { current -> listOf(entry) + current.take(49) }
    }

    private fun showSubtitle(text: String, category: VoiceCategory, autoDurationMs: Long) {
        subtitleClearJob?.cancel()
        _status.update {
            it.copy(
                currentSubtitle = text,
                currentCategory = category,
                isSpeaking = true,
            )
        }
        subtitleClearJob = scope.launch {
            delay(autoDurationMs)
            _status.update { it.copy(isSpeaking = false) }
            delay(1800L)
            _status.update { state ->
                if (state.currentSubtitle == text) state.copy(currentSubtitle = "") else state
            }
        }
    }

    private fun scheduleSubtitleClear(delayMs: Long) {
        subtitleClearJob?.cancel()
        subtitleClearJob = scope.launch {
            delay(delayMs)
            _status.update { it.copy(currentSubtitle = "") }
        }
    }

    private fun estimateDurationMs(text: String, rate: Float): Long {
        val base = (text.length * 210L).coerceIn(1800L, 6500L)
        return (base / rate.coerceAtLeast(0.75f)).toLong()
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
                .setAudioAttributes(navAudioAttributes())
                .build()
                .also { focusRequest = it }
            runCatching { audioManager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
            }
        }
    }

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager.abandonAudioFocus(null) }
        }
    }

    companion object {
        private const val VOICE_PACK_PREFIX_COOLDOWN_MS = 30L * 60L * 1000L // 30 minutes
    }
}
