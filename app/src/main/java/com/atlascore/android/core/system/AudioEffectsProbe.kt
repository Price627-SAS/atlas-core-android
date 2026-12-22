package com.atlascore.android.core.system

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor

data class AudioCapabilitiesReport(
    val noiseSuppressorAvailable: Boolean = false,
    val echoCancelerAvailable: Boolean = false,
    val autoGainControlAvailable: Boolean = false,
    val activeOutputs: List<String> = emptyList(),
    val note: String = "Experimental hasta validar efecto real en hardware."
)

/**
 * Honest native Android audio effects & output device probe.
 * Excludes calls, accessibility, navigation and Do Not Disturb contexts.
 */
object AudioEffectsProbe {

    fun inspect(context: Context): AudioCapabilitiesReport {
        val ns = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)
        val aec = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
        val agc = runCatching { AutomaticGainControl.isAvailable() }.getOrDefault(false)

        val outputs = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching emptyList()
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { dev ->
                val kind = when (dev.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Altavoz integrado"
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Auricular"
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Cable 3.5mm"
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
                    else -> "Salida (${dev.type})"
                }
                "$kind${if (!dev.productName.isNullOrBlank()) " · ${dev.productName}" else ""}"
            }.distinct().take(6)
        }.getOrDefault(emptyList())

        return AudioCapabilitiesReport(
            noiseSuppressorAvailable = ns,
            echoCancelerAvailable = aec,
            autoGainControlAvailable = agc,
            activeOutputs = outputs,
            note = "Solo lectura / experimental hasta demostrar efecto audible en teléfono real. Excluye llamadas, accesibilidad, navegación y No Molestar."
        )
    }
}
