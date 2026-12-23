package com.nikhil.bob.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Speech input and output. All methods and callbacks run on the main thread. */
class Voice(
    private val context: Context,
    private val onListening: () -> Unit,
    private val onProcessing: () -> Unit,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onSpoken: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var ready = false
    private var utterance = 0
    private val tts: TextToSpeech = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = finished(utteranceId)

            @Deprecated("Required by the platform class")
            override fun onError(utteranceId: String?) = finished(utteranceId)

            private fun finished(id: String?) {
                // A stopped or replaced utterance must not restart listening.
                main.post { if (id == utterance.toString()) onSpoken() }
            }
        })
    }

    /** Installed Telugu voices that work without a network. */
    fun voices(): List<String> = runCatching {
        tts.voices.orEmpty()
            .filter { it.locale.language == "te" && !it.isNetworkConnectionRequired }
            .map { it.name }.sorted()
    }.getOrDefault(emptyList())

    fun speak(telugu: String, tanglish: String, settings: Settings): Boolean {
        if (!ready) return false
        val voice = runCatching {
            val all = tts.voices.orEmpty().filter { !it.isNetworkConnectionRequired }
            all.firstOrNull { it.name == settings.voice }
                ?: all.firstOrNull { it.locale.language == "te" }
                ?: all.firstOrNull { it.locale == Locale("en", "IN") }
                ?: all.firstOrNull { it.locale.language == "en" }
        }.getOrNull() ?: return false
        tts.voice = voice
        tts.setSpeechRate(settings.rate)
        tts.setPitch(settings.pitch)
        val text = if (voice.locale.language == "te") telugu else tanglish
        return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, (++utterance).toString()) == TextToSpeech.SUCCESS
    }

    fun listen(useSystemRecognizer: Boolean) {
        stop()
        val onDevice = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val r = when {
            useSystemRecognizer && SpeechRecognizer.isRecognitionAvailable(context) ->
                SpeechRecognizer.createSpeechRecognizer(context)
            Build.VERSION.SDK_INT >= 31 && onDevice -> SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else -> return onError("On-device voice ledu. Settings lo \"System speech service\" on chey.")
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            private fun current() = recognizer === r
            override fun onReadyForSpeech(params: Bundle?) { if (current()) onListening() }
            override fun onEndOfSpeech() { if (current()) onProcessing() }
            override fun onResults(results: Bundle?) {
                if (!current()) return
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) onError("Vinabadaledu.") else onResult(text)
            }
            override fun onError(error: Int) {
                if (!current()) return
                onError(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Vinabadaledu."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic permission kavali."
                        12, 13 -> "Telugu voice pack ledu. Download chey, leda Settings lo \"System speech service\" on chey."
                        else -> "Voice error $error."
                    },
                )
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "te-IN")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true),
        )
    }

    /** Stops both speaking and listening. */
    fun stop() {
        utterance++
        tts.stop()
        recognizer?.destroy()
        recognizer = null
    }

    fun release() {
        stop()
        tts.shutdown()
    }
}
