package com.atlascore.android.core.system

import android.os.Build
import java.util.Locale

data class OemProfile(
    val vendor: String,
    val skin: String,
    val shizukuStability: String,
    val readOnlyCaveats: String,
    val recommendedNote: String
)

/**
 * Honest manufacturer compatibility matrix. Never fakes unsupported OEM behavior.
 */
object OemCompatibility {

    fun detectCurrent(): OemProfile = classify(
        manufacturer = Build.MANUFACTURER ?: "",
        brand = Build.BRAND ?: ""
    )

    fun classify(manufacturer: String, brand: String): OemProfile {
        val key = "$manufacturer $brand".lowercase(Locale.ROOT)
        return when {
            "honor" in key -> OemProfile(
                vendor = "Honor",
                skin = "MagicOS",
                shizukuStability = "Alta (puede pausar Shizuku con ahorro agresivo).",
                readOnlyCaveats = "LMKd/zRAM y algunos parámetros de GameManager son solo lectura.",
                recommendedNote = "Excluye Shizuku y Atlas Core de gestión agresiva de batería en MagicOS."
            )
            "samsung" in key -> OemProfile(
                vendor = "Samsung",
                skin = "One UI",
                shizukuStability = "Alta.",
                readOnlyCaveats = "Dolby/EQ propio y tasas adaptativas pueden sobrescribir ajustes genéricos.",
                recommendedNote = "Animaciones, Wi-Fi scan y standby buckets operan bien con UID 2000."
            )
            "xiaomi" in key || "redmi" in key || "poco" in key -> OemProfile(
                vendor = "Xiaomi / Redmi / POCO",
                skin = "HyperOS / MIUI",
                shizukuStability = "Requiere activar «Depuración USB (ajustes de seguridad)».",
                readOnlyCaveats = "MIUI puede bloquear escrituras settings sin el ajuste de seguridad activo.",
                recommendedNote = "Si ves Permission denied en Diario, revisa Opciones de desarrollador."
            )
            "google" in key || "pixel" in key -> OemProfile(
                vendor = "Google Pixel",
                skin = "Pixel UI (AOSP)",
                shizukuStability = "Muy alta.",
                readOnlyCaveats = "LMKd/zRAM y driver GPU requieren opt-in o solo lectura sin root.",
                recommendedNote = "Referencia principal para settings, GameManager y Doze."
            )
            "motorola" in key -> OemProfile(
                vendor = "Motorola",
                skin = "MyUX / Hello UI",
                shizukuStability = "Alta.",
                readOnlyCaveats = "Audio Dolby/efectos OEM y modo 144 Hz pueden depender del perfil de pantalla.",
                recommendedNote = "Comportamiento muy cercano a AOSP con Shizuku UID 2000."
            )
            else -> OemProfile(
                vendor = manufacturer.ifBlank { "Android genérico" },
                skin = "AOSP / OEM",
                shizukuStability = "Variable según gestión de batería del fabricante.",
                readOnlyCaveats = "Funciones OEM específicas se marcan solo lectura o experimentales.",
                recommendedNote = "Atlas Core verifica cada escritura con P-S-E-V-J y nunca simula efectos."
            )
        }
    }
}
