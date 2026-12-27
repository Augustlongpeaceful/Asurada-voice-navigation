package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VoiceListenMode {
    IDLE,
    WAKE_STANDBY,
    ACTIVE_COMMAND,
}

data class VoiceInputUiState(
    val mode: VoiceListenMode = VoiceListenMode.IDLE,
    val partialText: String = "",
    val statusHint: String? = null,
    val isAvailable: Boolean = true,
) {
    val isListening: Boolean get() = mode == VoiceListenMode.ACTIVE_COMMAND
    val isWakeStandby: Boolean get() = mode == VoiceListenMode.WAKE_STANDBY
}

/**
 * Manages Android SpeechRecognizer for:
 * 1) One-shot microphone voice input in the destination search bar.
 * 2) Optional hands-free wake-word standby listening for "阿斯拉达".
 *
 * Automatically pauses listening while TTS is speaking so the app never self-triggers,
 * and safely handles devices without a speech recognition service.
 */
class VoiceCommandController(
    private val context: Context,
    private val onWakeWordOnly: () -> Unit,
    private val onCommandRecognized: (text: String, fromWakeWord: Boolean) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private var hasPermission: Boolean = false
    private var wakeWordEnabled: Boolean = false
    private var isTtsSpeaking: Boolean = false
    private var activeSessionMode: VoiceListenMode = VoiceListenMode.IDLE
    private var isRecognizerBusy: Boolean = false
    private var pendingCommandAfterTts: Boolean = false
    private var destroyed: Boolean = false

    private val _state = MutableStateFlow(
        VoiceInputUiState(isAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceInputUiState> = _state.asStateFlow()

    private val restartRunnable = Runnable {
        if (destroyed || !hasPermission || isTtsSpeaking) return@Runnable
        when {
            pendingCommandAfterTts -> {
                pendingCommandAfterTts = false
                beginSessionInternal(VoiceListenMode.ACTIVE_COMMAND)
            }
            wakeWordEnabled && activeSessionMode == VoiceListenMode.IDLE -> {
                beginSessionInternal(VoiceListenMode.WAKE_STANDBY)
            }
        }
    }

    fun setAudioPermissionGranted(granted: Boolean) {
        mainHandler.post {
            hasPermission = granted
            if (!granted) {
                stopInternal(clearHint = false)
            } else if (wakeWordEnabled && !isTtsSpeaking && activeSessionMode == VoiceListenMode.IDLE) {
                scheduleRestart(300L)
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        mainHandler.post {
            wakeWordEnabled = enabled
            if (!enabled) {
                pendingCommandAfterTts = false
                if (activeSessionMode == VoiceListenMode.WAKE_STANDBY) {
                    stopInternal(clearHint = true)
                }
            } else if (hasPermission && !isTtsSpeaking && activeSessionMode == VoiceListenMode.IDLE) {
                scheduleRestart(350L)
            }
        }
    }

    fun setTtsSpeaking(speaking: Boolean) {
        mainHandler.post {
            isTtsSpeaking = speaking
            if (speaking) {
                mainHandler.removeCallbacks(restartRunnable)
                if (isRecognizerBusy) {
                    runCatching { recognizer?.cancel() }
                    isRecognizerBusy = false
                    activeSessionMode = VoiceListenMode.IDLE
                    _state.value = _state.value.copy(
                        mode = if (wakeWordEnabled) VoiceListenMode.WAKE_STANDBY else VoiceListenMode.IDLE,
                        partialText = "",
                    )
                }
            } else if (!destroyed && hasPermission) {
                if (pendingCommandAfterTts) {
                    scheduleRestart(250L)
                } else if (wakeWordEnabled && activeSessionMode == VoiceListenMode.IDLE) {
                    scheduleRestart(500L)
                }
            }
        }
    }

    fun startOneShotListening() {
        mainHandler.post {
            if (destroyed) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.value = VoiceInputUiState(
                    mode = VoiceListenMode.IDLE,
                    statusHint = "当前设备未安装系统语音识别服务",
                    isAvailable = false,
                )
                return@post
            }
            if (!hasPermission) {
                _state.value = _state.value.copy(statusHint = "请先授权麦克风权限以使用语音输入")
                return@post
            }
            pendingCommandAfterTts = false
            mainHandler.removeCallbacks(restartRunnable)
            if (isRecognizerBusy) {
                runCatching { recognizer?.cancel() }
                isRecognizerBusy = false
            }
            beginSessionInternal(VoiceListenMode.ACTIVE_COMMAND)
        }
    }

    fun stopActiveListening() {
        mainHandler.post {
            pendingCommandAfterTts = false
            stopInternal(clearHint = true)
            if (wakeWordEnabled && hasPermission && !isTtsSpeaking) {
                scheduleRestart(600L)
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            destroyed = true
            mainHandler.removeCallbacks(restartRunnable)
            runCatching {
                recognizer?.cancel()
                recognizer?.destroy()
            }
            recognizer = null
            isRecognizerBusy = false
            activeSessionMode = VoiceListenMode.IDLE
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(isAvailable = false)
            return null
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(recognitionListener)
            }
        }
        return recognizer
    }

    private fun beginSessionInternal(mode: VoiceListenMode) {
        if (destroyed || !hasPermission || isTtsSpeaking) return
        val sr = ensureRecognizer() ?: return
        activeSessionMode = mode
        isRecognizerBusy = true

        _state.value = VoiceInputUiState(
            mode = mode,
            partialText = "",
            statusHint = if (mode == VoiceListenMode.ACTIVE_COMMAND) {
                "正在聆听，请说出目的地或语音指令..."
            } else {
                "喊“阿斯拉达”唤醒语音导航"
            },
            isAvailable = true,
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            if (mode == VoiceListenMode.WAKE_STANDBY) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
            } else {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            }
        }

        runCatching {
            sr.startListening(intent)
        }.onFailure {
            isRecognizerBusy = false
            activeSessionMode = VoiceListenMode.IDLE
            _state.value = _state.value.copy(
                mode = VoiceListenMode.IDLE,
                statusHint = "语音识别启动失败，请重试",
            )
            if (wakeWordEnabled) scheduleRestart(1500L)
        }
    }

    private fun stopInternal(clearHint: Boolean) {
        mainHandler.removeCallbacks(restartRunnable)
        runCatching { recognizer?.cancel() }
        isRecognizerBusy = false
        activeSessionMode = VoiceListenMode.IDLE
        _state.value = _state.value.copy(
            mode = VoiceListenMode.IDLE,
            partialText = "",
            statusHint = if (clearHint) null else _state.value.statusHint,
        )
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isBlank()) return

            if (activeSessionMode == VoiceListenMode.ACTIVE_COMMAND) {
                _state.value = _state.value.copy(partialText = partial)
            } else if (activeSessionMode == VoiceListenMode.WAKE_STANDBY && containsWakeWord(partial)) {
                _state.value = _state.value.copy(partialText = partial)
            }
        }

        override fun onResults(results: Bundle?) {
            val mode = activeSessionMode
            isRecognizerBusy = false
            activeSessionMode = VoiceListenMode.IDLE

            val candidates = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                .orEmpty()
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val best = candidates.firstOrNull().orEmpty()

            if (mode == VoiceListenMode.ACTIVE_COMMAND) {
                if (best.isNotBlank()) {
                    _state.value = _state.value.copy(
                        mode = VoiceListenMode.IDLE,
                        partialText = best,
                        statusHint = "已识别：「$best」",
                    )
                    onCommandRecognized(best, false)
                } else {
                    _state.value = _state.value.copy(
                        mode = VoiceListenMode.IDLE,
                        partialText = "",
                        statusHint = "未听清内容，请点击麦克风重试",
                    )
                }
                if (wakeWordEnabled && !isTtsSpeaking) scheduleRestart(900L)
            } else if (mode == VoiceListenMode.WAKE_STANDBY) {
                val wakeMatch = candidates.firstOrNull { containsWakeWord(it) }
                if (wakeMatch != null) {
                    val remainder = stripWakeWord(wakeMatch)
                    if (remainder.length >= 2) {
                        _state.value = _state.value.copy(
                            mode = VoiceListenMode.IDLE,
                            partialText = remainder,
                            statusHint = "阿斯拉达已接收：「$remainder」",
                        )
                        onCommandRecognized(wakeMatch, true)
                        if (wakeWordEnabled && !isTtsSpeaking) scheduleRestart(1200L)
                    } else {
                        // Wake word only -> prompt user then listen for destination command
                        pendingCommandAfterTts = true
                        _state.value = _state.value.copy(
                            mode = VoiceListenMode.ACTIVE_COMMAND,
                            partialText = "",
                            statusHint = "阿斯拉达已唤醒，请说出目的地...",
                        )
                        onWakeWordOnly()
                        // Safety fallback in case TTS is muted/unavailable so command listening still starts
                        scheduleRestart(1800L)
                    }
                } else if (wakeWordEnabled && !isTtsSpeaking) {
                    scheduleRestart(750L)
                }
            }
        }

        override fun onError(error: Int) {
            val mode = activeSessionMode
            isRecognizerBusy = false
            activeSessionMode = VoiceListenMode.IDLE

            if (mode == VoiceListenMode.ACTIVE_COMMAND) {
                val hint = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    -> "未检测到语音输入，请重试"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "请开启麦克风权限"
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    -> "语音识别网络超时，请检查网络"
                    else -> "语音识别已取消"
                }
                _state.value = _state.value.copy(
                    mode = VoiceListenMode.IDLE,
                    partialText = "",
                    statusHint = hint,
                )
            }

            if (wakeWordEnabled && hasPermission && !isTtsSpeaking &&
                error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
            ) {
                val backoffMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1600L else 950L
                scheduleRestart(backoffMs)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun containsWakeWord(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return WAKE_VARIANTS.any { lower.contains(it) }
    }

    private fun stripWakeWord(text: String): String {
        return text.replace(
            Regex("^(你好|嗨|嘿)?[，,\\s]*(阿斯拉达|阿斯拉|阿斯兰达|阿斯达|阿斯拉打|asurada)[，,。！!\\s]*", RegexOption.IGNORE_CASE),
            "",
        ).trim()
    }

    companion object {
        private val WAKE_VARIANTS = listOf(
            "阿斯拉达",
            "阿斯拉",
            "阿斯兰达",
            "阿斯达",
            "阿斯拉打",
            "asurada",
        )
    }
}
