package com.example.inputmonitor.platform.ime

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

/**
 * Integrates Android's standard SpeechRecognizer for user-initiated voice typing.
 * Never simulates or fakes recognition when unavailable or unpermitted.
 */
internal class VoiceInputHelper(
    private val context: Context,
    private val onResultText: (String) -> Unit,
    private val onStatusChanged: (listening: Boolean, message: String?) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    var isListening: Boolean = false
        private set

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun hasRecordAudioPermission(): Boolean = runCatching {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun toggle() {
        if (isListening) {
            stop()
        } else {
            start()
        }
    }

    fun start() {
        if (!isAvailable()) {
            onStatusChanged(false, "Speech recognition service is unavailable on this device.")
            return
        }
        if (!hasRecordAudioPermission()) {
            onStatusChanged(false, "Grant Microphone permission in Android Settings to use voice typing.")
            return
        }
        stop()
        val instance = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (instance == null) {
            onStatusChanged(false, "Unable to initialize speech recognizer.")
            return
        }
        recognizer = instance
        instance.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                onStatusChanged(true, null)
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                isListening = false
                onStatusChanged(false, null)
            }
            override fun onError(error: Int) {
                isListening = false
                onStatusChanged(false, "Voice input stopped (code $error).")
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    onResultText("$spoken ")
                }
                onStatusChanged(false, null)
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching {
            instance.startListening(intent)
        }.onFailure {
            isListening = false
            onStatusChanged(false, "Unable to start voice recognition.")
        }
    }

    fun stop() {
        isListening = false
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
