package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = try {
        TextToSpeech(context.applicationContext, this)
    } catch (e: Exception) {
        Log.w("TalkVibeTts", "TTS unavailable: ${e.message}")
        null
    }

    @Volatile
    private var isReady: Boolean = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            val indResult = engine.setLanguage(Locale("en", "IN"))
            if (indResult == TextToSpeech.LANG_MISSING_DATA || indResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            isReady = true
        } else {
            isReady = false
        }
    }

    fun speak(text: String, rate: Float = 0.9f) {
        if (text.isBlank()) return
        val engine = tts ?: return
        if (!isReady) return
        try {
            engine.setSpeechRate(rate.coerceIn(0.5f, 1.5f))
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "talkvibe_${System.nanoTime()}")
        } catch (e: Exception) {
            Log.w("TalkVibeTts", "Failed to speak: ${e.message}")
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            isReady = false
        }
    }
}

sealed interface SpeechState {
    data object Idle : SpeechState
    data object Listening : SpeechState
    data class Result(val candidates: List<String>) : SpeechState
    data class Error(val messageHi: String) : SpeechState
}

class SpeechInputHelper(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = try {
        SpeechRecognizer.isRecognitionAvailable(context)
    } catch (_: Exception) {
        false
    }

    fun startListening(onState: (SpeechState) -> Unit) {
        if (!isAvailable()) {
            onState(SpeechState.Error("इस फ़ोन में वॉइस पहचान उपलब्ध नहीं है।"))
            return
        }
        stopListening()
        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onState(SpeechState.Listening)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "आवाज़ रिकॉर्ड नहीं हो सकी। दोबारा कोशिश करें।"
                        SpeechRecognizer.ERROR_NO_MATCH -> "आवाज़ समझ नहीं आई। थोड़ा साफ़ बोलें।"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "कुछ सुनाई नहीं दिया। फिर से टैप करके बोलें।"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "वॉइस पहचान के लिए इंटरनेट चाहिए। अभी इसे छोड़ भी सकते हैं।"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "कृपया माइक की अनुमति दें।"
                        else -> "माइक से सुनने में समस्या आई। दोबारा कोशिश करें।"
                    }
                    onState(SpeechState.Error(msg))
                }

                override fun onResults(results: Bundle?) {
                    val matches = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    if (matches.isEmpty()) {
                        onState(SpeechState.Error("आवाज़ समझ नहीं आई। फिर से बोलें।"))
                    } else {
                        onState(SpeechState.Result(matches))
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            }
            onState(SpeechState.Listening)
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.w("TalkVibeSpeech", "Speech start failed: ${e.message}")
            onState(SpeechState.Error("माइक शुरू नहीं हो सका। आप इस सवाल को छोड़ सकते हैं।"))
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            recognizer = null
        }
    }
}
