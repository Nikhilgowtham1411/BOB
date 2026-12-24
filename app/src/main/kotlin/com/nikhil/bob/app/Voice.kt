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

    /**
     * Every installed Telugu voice, including network-backed high-quality voices.
     * Offline-only filtering made BOB silently fall back to a robotic English voice
     * on devices whose best Telugu voice is provided by the network TTS engine.
     */
    fun voices(): List<String> = runCatching {
        tts.voices.orEmpty()
            .filter { it.locale.language == "te" }
            .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
            .map { it.name }
    }.getOrDefault(emptyList())

    fun speak(telugu: String, tanglish: String, settings: Settings): Boolean {
        if (!ready) return false
        val voice = runCatching {
            val all = tts.voices.orEmpty()
            all.firstOrNull { it.name == settings.voice }
                ?: all.firstOrNull { it.locale.language == "te" && !it.isNetworkConnectionRequired }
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
     * Uses Android's system RecognitionService API (available since API 8).
     * Do not require the API-31 on-device factory: many supported devices do not
     * ship an on-device recognizer. EXTRA_PREFER_OFFLINE is a preference only;
     * the installed service decides whether it can honor it.
     */
    fun listen(useSystemRecognizer: Boolean) {
        stop()
        startListening(useSystemRecognizer, "te-IN", allowFallback = true)
    }

    /**
     * Telugu-first, then Indian English for Romanized Tanglish, then provider-default
     * language detection. A language-pack error must not end the whole mic session.
     */
    private fun startListening(
        useSystemRecognizer: Boolean,
        locale: String?,
        allowFallback: Boolean,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Ee phone lo speech recognition service install/enable cheyyali. Google app/Speech Services update chesi malli try chey.")
            return
        }

        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }
            .getOrElse {
                onError("Speech service start avvaledu. Phone restart chesi Speech Services update chey.")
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
                if (allowFallback && (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)) {
                    startListening(useSystemRecognizer, "en-IN", allowFallback = false)
                    return
                }
                if (locale == "en-IN" &&
                    (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)) {
                    startListening(useSystemRecognizer, null, allowFallback = false)
                    return
                }
                onError(
                    when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Mic audio access problem. Mic permission and phone mic check chey."
                        SpeechRecognizer.ERROR_CLIENT -> "Voice session stop ayyindi. Mic malli tap chey."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission allow cheyyali."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech service network reach avvaledu. Internet check chey leda offline speech pack install chey."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Nee voice clear ga detect kaaledu. Konchem daggara ga, slow ga matladu."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service busy ga undi. Oka second tarvatha try chey."
                        SpeechRecognizer.ERROR_SERVER -> "Speech service server error. Konchem sepu tarvatha try chey."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
                            "Telugu/English recognition ee speech service lo support ledu. Phone Speech Services update chey."
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Telugu/English speech pack available ledu. Speech Services language settings check chey."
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
            .putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            // A locale-specific attempt helps Telugu; the next attempt is en-IN for
            // Romanized Tanglish, followed by provider default language detection.
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !useSystemRecognizer)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .apply {
                if (locale != null) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale)
                }
            }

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
