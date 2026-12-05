package com.example.sensors

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.model.LanguageOption
import com.example.data.model.SpeechMetrics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class SpeechEngine(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private var activeListening = false
    private var currentLanguage = LanguageOption.ENGLISH

    private var sessionStartMs: Long = 0L
    private var accumulatedDurationSec: Int = 0
    private var lastSpeechEventMs: Long = 0L
    private var longPauseCount: Int = 0
    private val finalizedSegments = mutableListOf<String>()
    private var currentPartial: String = ""

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _metrics = MutableStateFlow(SpeechMetrics())
    val metrics: StateFlow<SpeechMetrics> = _metrics.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val fillerPatterns = listOf(
        "\\bum+\\b", "\\buh+\\b", "\\ber+\\b", "\\bah+\\b",
        "\\blike\\b", "\\bbasically\\b", "\\bactually\\b",
        "\\bliterally\\b", "\\byou know\\b", "\\bi mean\\b"
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun resetForNewQuestion() {
        stopRecording()
        finalizedSegments.clear()
        currentPartial = ""
        accumulatedDurationSec = 0
        longPauseCount = 0
        sessionStartMs = 0L
        lastSpeechEventMs = 0L
        _transcript.value = ""
        _metrics.value = SpeechMetrics()
        _rmsLevel.value = 0f
        _statusMessage.value = null
    }

    fun updateFromManualEdit(editedText: String) {
        finalizedSegments.clear()
        if (editedText.isNotBlank()) {
            finalizedSegments.add(editedText)
        }
        currentPartial = ""
        _transcript.value = editedText
        recomputeMetrics(editedText)
    }

    fun startRecording(language: LanguageOption) {
        currentLanguage = language
        if (!isAvailable()) {
            _statusMessage.value = "Speech recognition service unavailable on this device. Use keyboard input below."
            return
        }
        activeListening = true
        _isRecording.value = true
        _statusMessage.value = null
        if (sessionStartMs == 0L) {
            sessionStartMs = System.currentTimeMillis()
        } else {
            sessionStartMs = System.currentTimeMillis()
        }
        lastSpeechEventMs = System.currentTimeMillis()
        launchRecognizerPass()
    }

    fun stopRecording() {
        activeListening = false
        if (_isRecording.value && sessionStartMs > 0L) {
            accumulatedDurationSec += ((System.currentTimeMillis() - sessionStartMs) / 1000L).toInt().coerceAtLeast(1)
            sessionStartMs = 0L
        }
        _isRecording.value = false
        _rmsLevel.value = 0f
        if (currentPartial.isNotBlank()) {
            finalizedSegments.add(currentPartial.trim())
            currentPartial = ""
            val joined = finalizedSegments.joinToString(" ").trim()
            _transcript.value = joined
            recomputeMetrics(joined)
        } else {
            recomputeMetrics(_transcript.value)
        }
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            recognizer = null
        }
    }

    private fun launchRecognizerPass() {
        if (!activeListening) return
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }

        val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _statusMessage.value = "Listening (${currentLanguage.label})..."
            }

            override fun onBeginningOfSpeech() {
                val now = System.currentTimeMillis()
                if (lastSpeechEventMs > 0L && now - lastSpeechEventMs > 2500L) {
                    longPauseCount++
                }
                lastSpeechEventMs = now
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _rmsLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                lastSpeechEventMs = System.currentTimeMillis()
                _rmsLevel.value = 0f
            }

            override fun onError(error: Int) {
                if (!activeListening) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        if (System.currentTimeMillis() - lastSpeechEventMs > 2500L) {
                            longPauseCount++
                            lastSpeechEventMs = System.currentTimeMillis()
                        }
                        launchRecognizerPass()
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        _statusMessage.value = "Microphone permission is required for voice capture."
                        stopRecording()
                    }
                    else -> {
                        _statusMessage.value = "Voice capture paused (code $error). Tap mic to resume or type below."
                        stopRecording()
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val top = matches?.firstOrNull()?.trim().orEmpty()
                if (top.isNotBlank()) {
                    finalizedSegments.add(top)
                }
                currentPartial = ""
                val joined = finalizedSegments.joinToString(" ").trim()
                _transcript.value = joined
                recomputeMetrics(joined)
                if (activeListening) {
                    launchRecognizerPass()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotBlank()) {
                    currentPartial = partial
                    val combined = (finalizedSegments + partial).joinToString(" ").trim()
                    _transcript.value = combined
                    recomputeMetrics(combined)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.wire)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, currentLanguage.wire)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.startListening(intent)
    }

    fun recomputeMetrics(text: String = _transcript.value): SpeechMetrics {
        val clean = text.trim()
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        val activeSec = if (sessionStartMs > 0L) {
            ((System.currentTimeMillis() - sessionStartMs) / 1000L).toInt().coerceAtLeast(0)
        } else 0
        val totalSec = (accumulatedDurationSec + activeSec).coerceAtLeast(if (words.isNotEmpty()) 5 else 0)

        val fillersFound = mutableListOf<String>()
        var fillerCount = 0
        fillerPatterns.forEach { regex ->
            val matches = regex.findAll(clean).toList()
            if (matches.isNotEmpty()) {
                fillerCount += matches.size
                fillersFound.add(matches.first().value.lowercase(Locale.US))
            }
        }

        val wpm = if (totalSec > 0 && words.isNotEmpty()) {
            ((words.size.toDouble() / totalSec) * 60.0).toInt().coerceIn(0, 400)
        } else 0

        val clarityLabel = when {
            words.isEmpty() -> "Ready"
            fillerCount == 0 && wpm in 105..165 -> "Crisp & Balanced"
            fillerCount > 4 -> "High Filler Usage"
            wpm > 175 -> "Fast Pacing"
            wpm in 1..85 -> "Deliberate / Slow"
            else -> "Clear Delivery"
        }

        val snapshot = SpeechMetrics(
            durationSeconds = totalSec,
            wordCount = words.size,
            wpm = wpm,
            fillerCount = fillerCount,
            detectedFillers = fillersFound.distinct(),
            longPauseCount = longPauseCount,
            clarityLabel = clarityLabel
        )
        _metrics.value = snapshot
        return snapshot
    }

    fun release() {
        stopRecording()
    }
}
