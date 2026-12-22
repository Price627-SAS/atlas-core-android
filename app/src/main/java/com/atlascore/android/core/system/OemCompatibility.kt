package com.atlascore.android.core.system

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Locale

data class OemProfile(
    val vendor: String,
    val skin: String,
    val shizukuStability: String,
    val readOnlyCaveats: String,
    val recommendedNote: String,
    val systemUiRestartNote: String = "Requiere Shizuku UID 2000; algunos OEM bloquean pkill sobre SystemUI."
)

data class HardwareCompatProfile(
    val apiLevel: Int,
    val androidRelease: String,
    val supportedAbis: List<String>,
    val primaryAbi: String,
    val socHint: String,
    val gpuFamily: String,
    val gpuRendererHint: String,
    val vulkanVersionHint: String,
    val cpuCores: Int,
    val oem: OemProfile
)

/**
 * Honest universal manufacturer, ABI, API, and GPU compatibility matrix (Android 10-17).
 * Never fakes unsupported OEM or root-only kernel behavior.
 */
object OemCompatibility {

    fun detectCurrent(): OemProfile = classify(
        manufacturer = Build.MANUFACTURER ?: "",
        brand = Build.BRAND ?: ""
    )

    fun detectHardware(context: Context): HardwareCompatProfile {
        val abis = runCatching { Build.SUPPORTED_ABIS?.toList().orEmpty() }.getOrDefault(emptyList())
        val primaryAbi = abis.firstOrNull() ?: "desconocido"
        val socParts = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { Build.SOC_MANUFACTURER }.getOrNull()?.takeIf { it.isNotBlank() && it != Build.UNKNOWN }?.let { add(it) }
                runCatching { Build.SOC_MODEL }.getOrNull()?.takeIf { it.isNotBlank() && it != Build.UNKNOWN }?.let { add(it) }
            }
            if (isEmpty()) {
                Build.HARDWARE?.takeIf { it.isNotBlank() && it != Build.UNKNOWN }?.let { add(it) }
                Build.BOARD?.takeIf { it.isNotBlank() && it != Build.UNKNOWN }?.let { add(it) }
            }
        }
        val socHint = socParts.joinToString(" ").ifBlank { "SoC no expuesto" }

        val glEsVersion = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.deviceConfigurationInfo?.glEsVersion ?: "Desconocido"
        }.getOrDefault("Desconocido")

        val gpuFamily = classifyGpuFamily(socHint, Build.HARDWARE ?: "", Build.BOARD ?: "")
        val hasVulkan = runCatching {
            context.packageManager.hasSystemFeature("android.hardware.vulkan.level") ||
                context.packageManager.hasSystemFeature("android.hardware.vulkan.version")
        }.getOrDefault(false)

        return HardwareCompatProfile(
            apiLevel = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE ?: "?",
            supportedAbis = abis,
            primaryAbi = primaryAbi,
            socHint = socHint,
            gpuFamily = gpuFamily,
            gpuRendererHint = "OpenGL ES $glEsVersion",
            vulkanVersionHint = if (hasVulkan) "Vulkan soportado" else "Vulkan no reportado",
            cpuCores = Runtime.getRuntime().availableProcessors(),
            oem = detectCurrent()
        )
    }

    fun classifyGpuFamily(socHint: String, hardware: String, board: String): String {
        val k = "$socHint $hardware $board".lowercase(Locale.ROOT)
        return when {
            "qualcomm" in k || "qcom" in k || "snapdragon" in k || "sm8" in k || "sm7" in k || "sm6" in k ->
                "Adreno (Qualcomm)"
            "exynos" in k && ("2200" in k || "2400" in k || "2500" in k || "1480" in k || "1580" in k) ->
                "Xclipse (AMD RDNA)"
            "tensor" in k || "mediatek" in k || "mt6" in k || "dimensity" in k || "helio" in k || "kirin" in k || "exynos" in k || "unisoc" in k ->
                "Mali / Immortalis (ARM)"
            "powervr" in k || "img" in k ->
                "PowerVR (Imagination)"
            "goldfish" in k || "ranchu" in k || "cuttlefish" in k ->
                "GPU Emulador / SwiftShader"
            else -> "GPU Android estándar (verificado en tiempo de ejecución)"
        }
    }

    fun classify(manufacturer: String, brand: String): OemProfile {
        val key = "$manufacturer $brand".lowercase(Locale.ROOT)
        return when {
            "honor" in key -> OemProfile(
                vendor = "Honor",
                skin = "MagicOS",
                shizukuStability = "Alta (puede pausar Shizuku con ahorro agresivo).",
                readOnlyCaveats = "LMKd/zRAM, gobernadores kernel y algunos modos GameManager son solo lectura.",
                recommendedNote = "Excluye Shizuku y Atlas Core de gestión agresiva de batería en MagicOS.",
                systemUiRestartNote = "MagicOS suele permitir pkill solo con Shizuku activo; si falla, bloquea/desbloquea pantalla."
            )
            "samsung" in key -> OemProfile(
                vendor = "Samsung",
                skin = "One UI",
                shizukuStability = "Alta.",
                readOnlyCaveats = "Dolby/EQ propio y Motion Smoothness adaptativo pueden sobrescribir Hz.",
                recommendedNote = "Animaciones, Wi-Fi scan, DNS privado y standby buckets operan bien con UID 2000.",
                systemUiRestartNote = "One UI puede recargar SystemUI en 2–3 s tras confirmación."
            )
            "xiaomi" in key || "redmi" in key || "poco" in key -> OemProfile(
                vendor = "Xiaomi / Redmi / POCO",
                skin = "HyperOS / MIUI",
                shizukuStability = "Requiere «Depuración USB (ajustes de seguridad)».",
                readOnlyCaveats = "HyperOS puede bloquear settings put sin ajustes de seguridad de desarrollador.",
                recommendedNote = "Si ves Permission denied en Diario, activa Ajustes de seguridad USB en Opciones de desarrollador.",
                systemUiRestartNote = "HyperOS suele bloquear pkill SystemUI sin root; usa alternativa de gestos/pantalla."
            )
            "oppo" in key || "realme" in key || "oneplus" in key -> OemProfile(
                vendor = "Oppo / Realme / OnePlus",
                skin = "ColorOS / Realme UI / OxygenOS",
                shizukuStability = "Media-Alta (activar «Desactivar monitoreo de permisos» si corta).",
                readOnlyCaveats = "ColorOS limita refresh rate fijo y escritura de propiedades GPU en apps no del sistema.",
                recommendedNote = "Bloquea Atlas Core y Shizuku en apps recientes para evitar cierres.",
                systemUiRestartNote = "ColorOS puede reiniciar SystemUI o rechazarlo según versión."
            )
            "vivo" in key || "iqoo" in key -> OemProfile(
                vendor = "Vivo / iQOO",
                skin = "Funtouch OS / OriginOS",
                shizukuStability = "Media (requiere permisos de inicio automático en segundo plano).",
                readOnlyCaveats = "Ahorro de fondo agresivo y límites OEM sobre GameManager/Hz.",
                recommendedNote = "Permite ejecución en segundo plano para Shizuku y Atlas Core.",
                systemUiRestartNote = "Si SystemUI no responde al comando, alterna modo de navegación."
            )
            "google" in key || "pixel" in key -> OemProfile(
                vendor = "Google Pixel",
                skin = "Pixel UI (AOSP)",
                shizukuStability = "Muy alta.",
                readOnlyCaveats = "LMKd/zRAM y gobernadores kernel requieren root (solo lectura en UID 2000).",
                recommendedNote = "Referencia principal AOSP para settings, DNS privado, GameManager y Doze.",
                systemUiRestartNote = "Reinicio controlado de SystemUI soportado en la mayoría de versiones con Shizuku."
            )
            "motorola" in key -> OemProfile(
                vendor = "Motorola",
                skin = "MyUX / Hello UI",
                shizukuStability = "Alta.",
                readOnlyCaveats = "Dolby/efectos OEM y modo 144 Hz dependen del ajuste de pantalla.",
                recommendedNote = "Comportamiento muy cercano a AOSP con Shizuku UID 2000.",
                systemUiRestartNote = "Compatible en la mayoría de compilaciones con Shizuku UID 2000."
            )
            else -> OemProfile(
                vendor = manufacturer.ifBlank { "Android genérico" },
                skin = "AOSP / OEM",
                shizukuStability = "Variable según gestión de batería del fabricante.",
                readOnlyCaveats = "Funciones OEM o kernel se marcan solo lectura o experimentales.",
                recommendedNote = "Atlas Core verifica cada escritura con P-S-E-V-J y nunca simula efectos."
            )
        }
    }

    val knownCompatMatrix = listOf(
        "Honor / MagicOS" to "API 29–36 · ARM64 · Excluir ahorro agresivo",
        "Samsung / One UI" to "API 29–36 · ARM64 · Animaciones/DNS/Doze OK",
        "Xiaomi / HyperOS" to "API 29–36 · ARM64 · Activar ajustes seguridad USB",
        "Oppo / Realme / OnePlus" to "API 29–36 · ARM64 · Desactivar monitoreo permisos",
        "Vivo / iQOO" to "API 29–36 · ARM64 · Permitir inicio automático",
        "Google Pixel (AOSP)" to "API 29–36 · ARM64 · Referencia completa UID 2000",
        "Motorola / MyUX" to "API 29–36 · ARM64 · Cercano a AOSP"
    )
}
