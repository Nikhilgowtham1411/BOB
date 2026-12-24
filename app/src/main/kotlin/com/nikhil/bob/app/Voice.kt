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

    /**
     * Only Android's on-device recognizer (Android 12+) is used. The default recognizer may send audio
     * to a server, so there is deliberately no fallback to it.
     */
    fun listen() {
        stop()
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            onError("Ee phone lo offline speech recognition ledu, anduke mic off. Audio bayataki pampanu. Type chey.")
            return
        }
        val r = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
            .getOrElse {
                onError("Offline speech service start avvaledu. Type chey.")
                return
            }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            private fun current() = recognizer === r
            override fun onReadyForSpeech(params: Bundle?) { if (current()) onListening() }
            override fun onEndOfSpeech() { if (current()) onProcessing() }
            override fun onResults(results: Bundle?) {
                if (!current()) return
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) onError("Clear ga vinapadaledu. Malli cheppu.")
                else {
                    recognizer?.destroy()
                    recognizer = null
                    onResult(text)
                }
            }
            override fun onError(error: Int) {
                if (!current()) return
                recognizer?.destroy()
                recognizer = null
                onError(
                    when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Mic audio access problem. Mic permission and phone mic check chey."
                        SpeechRecognizer.ERROR_CLIENT -> "Voice session stop ayyindi. Mic malli tap chey."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission allow cheyyali."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Offline speech pack ledu. Phone speech settings lo offline language download chey."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Nee voice clear ga detect kaaledu. Konchem daggara ga, slow ga matladu."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service busy ga undi. Oka second tarvatha try chey."
                        SpeechRecognizer.ERROR_SERVER -> "Speech service server error. Konchem sepu tarvatha try chey."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
                            "Telugu recognition ee phone speech service lo support ledu. Speech Services lo Telugu language add chey."
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Telugu speech pack download avvali. Phone speech settings lo Telugu install chey."
                        else -> "Voice recognition failed (code $error). Speech Services update chey."
                    },
                )
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "te-IN")
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "te-IN")
            .putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)

        runCatching { r.startListening(intent) }.onFailure {
            r.destroy()
            if (recognizer === r) recognizer = null
            onError("Mic start avvaledu. Permission, microphone privacy switch, and speech service check chey.")
        }
    }

    /** Ends microphone capture but lets a reply finish playing. */
    fun stopListening() {
        recognizer?.destroy()
        recognizer = null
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
