package com.atlascore.android.core.ai

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AtlasVoiceState(
    val sttAvailable: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val statusText: String? = null,
    val errorText: String? = null
)

/**
 * TextToSpeech (TTS) and voice status controller for Atlas Core.
 * Dictation (STT) is honestly disabled to maintain the zero-microphone invariant (no RECORD_AUDIO).
 * Must be used on the Main thread.
 */
class AtlasVoiceController(private val context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeakText: String? = null

    private val _voiceState = MutableStateFlow(
        AtlasVoiceState(sttAvailable = false)
    )
    val voiceState: StateFlow<AtlasVoiceState> = _voiceState.asStateFlow()

    fun startListening(languageTag: String = "es-ES", onTranscript: (String) -> Unit) {
        _voiceState.value = _voiceState.value.copy(
            sttAvailable = false,
            isListening = false,
            errorText = "El dictado por voz está desactivado en Atlas Core (modo de permisos mínimos sin micrófono)."
        )
    }

    fun stopListening() {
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
