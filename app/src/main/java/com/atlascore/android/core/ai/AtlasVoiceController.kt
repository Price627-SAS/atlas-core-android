package com.atlascore.android.core.ai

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
import java.util.Locale

data class AtlasVoiceState(
    val sttAvailable: Boolean = true,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val statusText: String? = null,
    val errorText: String? = null
)

/**
 * Real Android SpeechRecognizer (STT) and TextToSpeech (TTS) wrapper for Lilith.
 * Reports device support, permission, and audio errors honestly. Must be used on the Main thread.
 */
class AtlasVoiceController(private val context: Context) {

    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeakText: String? = null

    private val _voiceState = MutableStateFlow(
        AtlasVoiceState(sttAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val voiceState: StateFlow<AtlasVoiceState> = _voiceState.asStateFlow()

    fun startListening(languageTag: String = "es-ES", onTranscript: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _voiceState.value = _voiceState.value.copy(
                sttAvailable = false,
                isListening = false,
                errorText = "Este teléfono no tiene un servicio de reconocimiento de voz disponible."
            )
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceState.value = _voiceState.value.copy(
                    isListening = true,
                    statusText = "Escuchando… habla claro cerca del micrófono.",
                    errorText = null
                )
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _voiceState.value = _voiceState.value.copy(
                    isListening = false,
                    statusText = "Procesando lo que dijiste…"
                )
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta permiso de micrófono para dictar."
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No se escuchó voz clara. Intenta de nuevo."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "El servicio de voz necesita conexión o falló el tiempo de espera."
                    SpeechRecognizer.ERROR_AUDIO -> "No se pudo usar el micrófono ahora."
                    else -> "No se pudo completar el dictado por voz (código $error)."
                }
                _voiceState.value = _voiceState.value.copy(
                    isListening = false,
                    statusText = null,
                    errorText = msg
                )
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                _voiceState.value = _voiceState.value.copy(
                    isListening = false,
                    statusText = if (text.isNotEmpty()) "Texto reconocido." else null,
                    errorText = if (text.isEmpty()) "No se reconoció texto." else null
                )
                if (text.isNotEmpty()) onTranscript(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer.startListening(intent) }.onFailure { err ->
            _voiceState.value = _voiceState.value.copy(
                isListening = false,
                errorText = "No se pudo iniciar el micrófono (${err.javaClass.simpleName})."
            )
        }
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        if (_voiceState.value.isListening) {
            _voiceState.value = _voiceState.value.copy(isListening = false, statusText = null)
        }
    }

    fun speak(text: String, locale: Locale = Locale("es", "ES")) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        pendingSpeakText = clean
        if (tts == null) {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = true, errorText = null)
                        }

                        override fun onDone(utteranceId: String?) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _voiceState.value = _voiceState.value.copy(
                                isSpeaking = false,
                                errorText = "No se pudo leer la respuesta en voz alta."
                            )
                        }
                    })
                    val res = tts?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.language = Locale.getDefault()
                    }
                    pendingSpeakText?.let { queued ->
                        pendingSpeakText = null
                        actuallySpeak(queued)
                    }
                } else {
                    ttsReady = false
                    _voiceState.value = _voiceState.value.copy(
                        isSpeaking = false,
                        errorText = "El teléfono no tiene motor de lectura en voz alta activo."
                    )
                }
            }
        } else if (ttsReady) {
            pendingSpeakText = null
            actuallySpeak(clean)
        }
    }

    private fun actuallySpeak(text: String) {
        _voiceState.value = _voiceState.value.copy(isSpeaking = true, errorText = null)
        val params = Bundle()
        val code = tts?.speak(text.take(3900), TextToSpeech.QUEUE_FLUSH, params, "lilith_utterance_${System.currentTimeMillis()}")
        if (code != TextToSpeech.SUCCESS) {
            _voiceState.value = _voiceState.value.copy(
                isSpeaking = false,
                errorText = "No se pudo reproducir el audio de respuesta."
            )
        }
    }

    fun stopSpeaking() {
        pendingSpeakText = null
        runCatching { tts?.stop() }
        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
    }

    fun release() {
        stopListening()
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }
}
