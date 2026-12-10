package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class VoiceUiState(
    val ttsReady: Boolean = false,
    val moroccanVoiceAvailable: Boolean = false,
    val activeTtsLocaleLabel: String = "Checking device voices...",
    val speechRecognitionAvailable: Boolean = false,
    val isSpeaking: Boolean = false,
    val isListening: Boolean = false,
    val voiceStatusNote: String? = null
)

class VoiceAssistantHelper(context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(
        VoiceUiState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                configureBestAvailableLocale(engine)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = true) }
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = false) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.update { it.copy(isSpeaking = false) }
                    }
                })
            } else {
                _state.update {
                    it.copy(
                        ttsReady = false,
                        moroccanVoiceAvailable = false,
                        activeTtsLocaleLabel = "Text-to-speech unavailable on this device"
                    )
                }
            }
        }
    }

    private fun configureBestAvailableLocale(engine: TextToSpeech) {
        val moroccanLocale = Locale.Builder().setLanguage("ar").setRegion("MA").build()
        val genericArabic = Locale.Builder().setLanguage("ar").build()

        val available = runCatching { engine.availableLanguages }.getOrNull().orEmpty()
        val hasExactMa = available.any {
            it.language.equals("ar", ignoreCase = true) && it.country.equals("MA", ignoreCase = true)
        } || engine.isLanguageAvailable(moroccanLocale) >= TextToSpeech.LANG_COUNTRY_AVAILABLE

        val hasArabic = available.any { it.language.equals("ar", ignoreCase = true) } ||
            engine.isLanguageAvailable(genericArabic) >= TextToSpeech.LANG_AVAILABLE

        when {
            hasExactMa -> {
                engine.language = moroccanLocale
                _state.update {
                    it.copy(
                        ttsReady = true,
                        moroccanVoiceAvailable = true,
                        activeTtsLocaleLabel = "Moroccan Arabic (ar-MA) installed"
                    )
                }
            }
            hasArabic -> {
                engine.language = genericArabic
                _state.update {
                    it.copy(
                        ttsReady = true,
                        moroccanVoiceAvailable = false,
                        activeTtsLocaleLabel = "Generic Arabic TTS (no dedicated ar-MA Darija voice installed)"
                    )
                }
            }
            else -> {
                val fallback = Locale.FRENCH
                engine.language = fallback
                _state.update {
                    it.copy(
                        ttsReady = true,
                        moroccanVoiceAvailable = false,
                        activeTtsLocaleLabel = "No Arabic/Darija voice installed; using device fallback"
                    )
                }
            }
        }
    }

    fun speak(text: String, speechRate: Float = 1.0f, detectedLanguage: String = "DARIJA") {
        val engine = tts ?: return
        if (!_state.value.ttsReady || text.isBlank()) return

        when (detectedLanguage) {
            "ENGLISH" -> engine.language = Locale.US
            "FRENCH" -> engine.language = Locale.FRENCH
            else -> {
                val ma = Locale.Builder().setLanguage("ar").setRegion("MA").build()
                if (_state.value.moroccanVoiceAvailable) {
                    engine.language = ma
                } else {
                    val ar = Locale.Builder().setLanguage("ar").build()
                    if (engine.isLanguageAvailable(ar) >= TextToSpeech.LANG_AVAILABLE) {
                        engine.language = ar
                    }
                }
            }
        }
        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        _state.update { it.copy(isSpeaking = false) }
    }

    fun startListening(
        preferredLanguageTag: String = "ar-MA",
        onResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.update {
                it.copy(
                    isListening = false,
                    voiceStatusNote = "On-device or Google speech recognition is not installed on this device."
                )
            }
            return
        }

        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.update { it.copy(isListening = true, voiceStatusNote = "Listening ($preferredLanguageTag)...") }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _state.update { it.copy(isListening = false) }
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch speech clearly — try speaking closer to the mic."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for speech input."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech recognizer needed network access; try typing if offline."
                    else -> "Speech input stopped (code $error)."
                }
                _state.update { it.copy(isListening = false, voiceStatusNote = msg) }
            }

            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                _state.update { it.copy(isListening = false, voiceStatusNote = null) }
                if (spoken.isNotBlank()) onResult(spoken)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferredLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _state.update { it.copy(isListening = false) }
    }

    fun clearStatusNote() {
        _state.update { it.copy(voiceStatusNote = null) }
    }

    fun release() {
        stopListening()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
