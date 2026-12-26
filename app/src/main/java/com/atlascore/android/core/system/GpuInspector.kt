package com.atlascore.android.core.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

enum class HwuiRendererMode(
    val id: String,
    val label: String,
    val propValue: String?,
    val description: String,
    val minApi: Int = 29,
    val requiresVulkan: Boolean = false
) {
    DEFAULT(
        id = "default",
        label = "Predeterminado del sistema",
        propValue = null,
        description = "Usa el motor asignado por el fabricante del teléfono."
    ),
    SKIA_GL(
        id = "skiagl",
        label = "OpenGL ES (SkiaGL)",
        propValue = "skiagl",
        description = "Renderizado 2D clásico sobre OpenGL ES; máxima compatibilidad en apps."
    ),
    SKIA_VULKAN(
        id = "skiavk",
        label = "Vulkan (SkiaVK)",
        propValue = "skiavk",
        description = "Usa Vulkan para aceleración 2D/UI en hardware compatible.",
        minApi = 29,
        requiresVulkan = true
    ),
    ANGLE(
        id = "angle",
        label = "ANGLE (OpenGL sobre Vulkan)",
        propValue = "angle",
        description = "Capa de traducción OpenGL ES sobre Vulkan (solo dispositivos con ANGLE/Android 14+).",
        minApi = 34,
        requiresVulkan = true
    )
}

data class GpuHardwareInfo(
    val socManufacturer: String,
    val socModel: String,
    val boardPlatform: String,
    val gpuFamily: String,
    val eglDriver: String,
    val vulkanSupported: Boolean,
    val vulkanVersionLabel: String,
    val currentHwuiRenderer: String,
    val activeMode: HwuiRendererMode,
    val proprietaryDriverNotice: String,
    val canSwitchHwuiWithoutRoot: Boolean,
    val anglePackagePresent: Boolean
)

/**
 * Probes real GPU/SoC identity and HWUI renderer mode using public Android APIs
 * and allowlisted read-only system properties (zero fake driver installers).
 */
object GpuInspector {

    suspend fun inspect(
        context: Context,
        shizukuBridge: ShizukuBridge? = null,
        shizukuReady: Boolean = false
    ): GpuHardwareInfo {
        val pm = context.packageManager
        val vulkanSupported = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
                pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        }.getOrDefault(false)

        val vulkanLevel = runCatching {
            pm.systemAvailableFeatures
                ?.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
                ?.version
        }.getOrNull()

        val vulkanVersionLabel = when {
            !vulkanSupported -> "No expuesto"
            vulkanLevel != null -> {
                val major = (vulkanLevel shr 22) and 0x3FF
                val minor = (vulkanLevel shr 12) and 0x3FF
                val patch = vulkanLevel and 0xFFF
                "Vulkan $major.$minor.$patch"
            }
            else -> "Vulkan compatible"
        }

        val socMfgApi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { Build.SOC_MANUFACTURER }.getOrDefault("").orEmpty()
        } else ""
        val socModelApi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { Build.SOC_MODEL }.getOrDefault("").orEmpty()
        } else ""

        val eglProp = readPropSafe("ro.hardware.egl", shizukuBridge, shizukuReady)
        val vulkanProp = readPropSafe("ro.hardware.vulkan", shizukuBridge, shizukuReady)
        val platformProp = readPropSafe("ro.board.platform", shizukuBridge, shizukuReady)
        val socMfgProp = readPropSafe("ro.soc.manufacturer", shizukuBridge, shizukuReady)
        val socModelProp = readPropSafe("ro.soc.model", shizukuBridge, shizukuReady)
        val hwuiRaw = readPropSafe("debug.hwui.renderer", shizukuBridge, shizukuReady).trim().lowercase()

        val socMfg = socMfgApi.ifBlank { socMfgProp }.ifBlank { Build.MANUFACTURER ?: "No expuesto" }
        val socModel = socModelApi.ifBlank { socModelProp }.ifBlank { Build.HARDWARE ?: "No expuesto" }
        val boardPlatform = platformProp.ifBlank { Build.BOARD ?: "No expuesto" }
        val gpuFamily = classifyGpuFamily(
            socManufacturer = socMfg,
            socModel = socModel,
            boardPlatform = boardPlatform,
            eglDriver = eglProp,
            vulkanDriver = vulkanProp
        )
        val anglePkg = runCatching {
            val pkgs = listOf("com.android.angle", "org.chromium.angle")
            pkgs.any { pkg ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                    true
                }.getOrDefault(false)
            }
        }.getOrDefault(false)

        val activeMode = when (hwuiRaw) {
            "skiagl" -> HwuiRendererMode.SKIA_GL
            "skiavk" -> HwuiRendererMode.SKIA_VULKAN
            "angle" -> HwuiRendererMode.ANGLE
            else -> HwuiRendererMode.DEFAULT
        }

        val currentLabel = when (activeMode) {
            HwuiRendererMode.DEFAULT -> "Predeterminado (${hwuiRaw.ifBlank { "sistema" }})"
            else -> "${activeMode.label} [$hwuiRaw]"
        }

        return GpuHardwareInfo(
            socManufacturer = socMfg,
            socModel = socModel,
            boardPlatform = boardPlatform,
            gpuFamily = gpuFamily,
            eglDriver = eglProp.ifBlank { "Sistema (${Build.HARDWARE})" },
            vulkanSupported = vulkanSupported,
            vulkanVersionLabel = vulkanVersionLabel,
            currentHwuiRenderer = currentLabel,
            activeMode = activeMode,
            proprietaryDriverNotice = buildHonestDriverNotice(gpuFamily),
            canSwitchHwuiWithoutRoot = shizukuReady,
            anglePackagePresent = anglePkg
        )
    }

    fun classifyGpuFamily(
        socManufacturer: String,
        socModel: String,
        boardPlatform: String,
        eglDriver: String,
        vulkanDriver: String
    ): String {
        val combined = listOf(socManufacturer, socModel, boardPlatform, eglDriver, vulkanDriver)
            .joinToString(" ")
            .lowercase()
        return when {
            "adreno" in combined || "qcom" in combined || "qualcomm" in combined || combined.contains(Regex("""\bsm\d{4}\b""")) ->
                "Qualcomm Adreno"
            "xclipse" in combined || "samsung" in combined || "exynos" in combined || "s5e" in combined ->
                "Samsung Xclipse / Mali"
            "immortalis" in combined ->
                "ARM Immortalis"
            "mali" in combined || "mediatek" in combined || "mt" in combined || "dimensity" in combined || "kirin" in combined ->
                "ARM Mali (MediaTek / SoC)"
            "powervr" in combined || "img" in combined || "rogue" in combined ->
                "Imagination PowerVR"
            "angle" in combined ->
                "ANGLE"
            else -> "GPU integrada del fabricante"
        }
    }

    fun supportedHwuiModes(info: GpuHardwareInfo, sdkInt: Int = Build.VERSION.SDK_INT): List<HwuiRendererMode> {
        return HwuiRendererMode.entries.filter { mode ->
            sdkInt >= mode.minApi &&
                (!mode.requiresVulkan || info.vulkanSupported) &&
                (mode != HwuiRendererMode.ANGLE || info.anglePackagePresent || sdkInt >= 34)
        }
    }

    fun buildHonestDriverNotice(gpuFamily: String): String {
        return "Los controladores nativos de $gpuFamily son binarios propietarios firmados en /vendor de Android. " +
            "Ninguna app sin root ni gestor de sistema puede instalar o actualizar archivos de driver GPU directamente; " +
            "las actualizaciones reales llegan mediante OTA del fabricante o Google Play System. " +
            "Alternativa segura disponible: ajustar el renderizador 2D (SkiaGL / Vulkan / ANGLE) vía Shizuku o abrir Opciones de desarrollador → Preferencias del controlador gráfico."
    }

    private suspend fun readPropSafe(
        propName: String,
        shizukuBridge: ShizukuBridge?,
        shizukuReady: Boolean
    ): String {
        if (shizukuReady && shizukuBridge != null) {
            val out = runCatching {
                shizukuBridge.executeValidatedCommand(listOf("getprop", propName))
            }.getOrNull()
            if (out != null && out.exitCode == 0 && out.stdout.trim().isNotEmpty()) {
                return out.stdout.trim()
            }
        }
        return runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val m = cls.getMethod("get", String::class.java, String::class.java)
            (m.invoke(null, propName, "") as? String)?.trim().orEmpty()
        }.getOrDefault("")
    }
}
