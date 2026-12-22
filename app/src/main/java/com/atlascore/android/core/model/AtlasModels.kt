package com.atlascore.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class RiskLevel(val label: String) {
    SEGURO("Seguro"),
    NORMAL("Normal"),
    AVANZADO("Avanzado"),
    EXPERTO("Experto"),
    RIESGO("Riesgo")
}

@Serializable
enum class ThermalZone { NORMAL, CAUTION, CRITICAL }

@Serializable
enum class PrivilegeMode { SHIZUKU_UID2000, AXMANAGER_UID2000, WRITE_SECURE_SETTINGS, READ_ONLY_NO_SHIZUKU }

@Serializable
enum class ThemePreset(val displayName: String, val isDark: Boolean) {
    SINFONIA("Sinfonía Orgánica", false),
    CLARO("Auto claro expresivo", false),
    CARBON("Carbon", true),
    LAB("Lab", false),
    CANDY("Candy", false),
    MATERIAL_YOU("Material You", false),
    AMOLED("AMOLED", true)
}

@Serializable
enum class AnimationScale(val value: String, val floatValue: Float) {
    X01("0.1", 0.1f),
    X02("0.2", 0.2f),
    X05("0.5", 0.5f),
    X10("1.0", 1.0f)
}

@Serializable
enum class JournalStatus {
    OK,
    ROLLED_BACK,
    FAILED_VERIFICATION,
    BLOCKED_THERMAL,
    BLOCKED_PRIVILEGE,
    BLOCKED_ALLOWLIST,
    RISK_OVERRIDE
}

@Serializable
enum class FeatureCategory(val label: String) {
    OPTIMIZACION("Optimización"),
    JUEGOS("Juegos"),
    BATERIA("Batería"),
    PANTALLA("Pantalla y tacto"),
    AUDIO("Audio"),
    RED("Red"),
    APPS("Apps y privacidad"),
    ALMACENAMIENTO("Almacenamiento"),
    LABORATORIO("Laboratorio"),
    AUTOMATIZACION("Automatización"),
    SEGURIDAD("Seguridad"),
    MODULOS("Módulos")
}

@Serializable
enum class AiAutonomyLevel(val label: String, val description: String) {
    SOLO_AVISAR("Solo avisar", "Explica y recomienda; nunca ejecuta cambios."),
    APLICAR_SEGURO("Aplicar seguro", "Permite ejecutar ajustes Seguros verificables con rollback."),
    AUTONOMO_TOTAL("Autónomo total", "Puede actuar sobre Seguro/Normal; siempre pide confirmación en Riesgo.")
}

@Serializable
enum class UpdateChannel(val label: String) {
    CANARY("Canary"),
    ALFA("Alfa"),
    BETA("Beta"),
    ESTABLE("Estable")
}

@Serializable
enum class TriggerType(val label: String) {
    BATERIA_BAJA("Batería ≤ umbral"),
    TEMPERATURA_ALTA("Temperatura ≥ umbral"),
    CARGANDO("Al conectar cargador"),
    HORA_NOCTURNA("Franja horaria nocturna"),
    JUEGO_ACTIVO("Al abrir juego"),
    REINICIO("Tras reinicio")
}

@Serializable
data class AllowlistRule(
    val id: String,
    val prefix: String,
    val subcommand: String,
    val allowedValues: String,
    val risk: RiskLevel,
    val enabled: Boolean = true,
    val description: String,
    val isFactory: Boolean = true
)

@Serializable
data class BlacklistEntry(
    val id: String,
    val target: String,
    val isPackage: Boolean = true,
    val reason: String,
    val protected: Boolean = true,
    val unlockedAtIso: String? = null
)

@Serializable
data class JournalStepTrace(
    val phase: String,
    val status: String,
    val detail: String,
    val timestampIso: String
)

@Serializable
data class EncryptedEnvelope(
    val ivBase64: String,
    val ciphertextBase64: String,
    val aad: String
)

@Serializable
data class JournalEntry(
    val id: String,
    val seq: Long,
    val timestampIso: String,
    val action: String,
    val moduleId: String,
    val command: String,
    val risk: RiskLevel,
    val status: JournalStatus,
    val reversible: Boolean,
    val rolledBack: Boolean = false,
    val keyPath: String? = null,
    val beforeValue: String? = null,
    val afterValue: String? = null,
    val diagnosticDetail: String = "",
    val steps: List<JournalStepTrace>,
    val prevHash: String,
    val hash: String,
    val encrypted: EncryptedEnvelope? = null
)

@Serializable
data class AtlasProfile(
    val id: String,
    val name: String,
    val description: String,
    val animationScale: AnimationScale,
    val wifiScanThrottle: Boolean,
    val dndEnabled: Boolean = false,
    val warmLightEnabled: Boolean = false,
    val targetHzLabel: String = "Auto",
    val isBuiltIn: Boolean = true
)

@Serializable
data class AtlasModuleSpec(
    val id: String,
    val version: String,
    val title: String,
    val category: FeatureCategory = FeatureCategory.MODULOS,
    val requiresUid2000: Boolean,
    val readOnlyFallback: Boolean,
    val reversible: Boolean,
    val thermalLevel: ThermalZone,
    val experimental: Boolean,
    val sha256Hint: String = "sha256:declarativo-verificado",
    val note: String = ""
)

@Serializable
data class AuditedAppInfo(
    val label: String,
    val packageName: String,
    val isSystem: Boolean,
    val hasBootCompleted: Boolean,
    val requestedDangerousCount: Int,
    val criticalExcluded: Boolean,
    val isLikelyGame: Boolean = false
)

@Serializable
data class GameEntry(
    val packageName: String,
    val name: String,
    val mode: String = "performance",
    val animationScale: AnimationScale = AnimationScale.X02,
    val targetHzLabel: String = "120 Hz",
    val dndEnabled: Boolean = true,
    val crosshairEnabled: Boolean = false,
    val artCompiled: Boolean = false,
    val isCustom: Boolean = false
)

@Serializable
data class AutomationRule(
    val id: String,
    val name: String,
    val trigger: TriggerType,
    val threshold: String,
    val actionProfileId: String,
    val actionSummary: String,
    val enabled: Boolean = true,
    val lastTriggeredEpochMs: Long = 0L,
    val triggerCount: Int = 0
)

@Serializable
data class AiNeuralWeights(
    val wThermal: Float = -0.35f,
    val wBattery: Float = 0.28f,
    val wRamPressure: Float = -0.22f,
    val wStoragePressure: Float = -0.15f,
    val wSuccessFeedback: Float = 0.40f,
    val wRollbackPenalty: Float = -0.45f,
    val bias: Float = 0.10f,
    val samplesSeen: Int = 0
)

@Serializable
data class AiChatMessage(
    val id: String,
    val role: String, // "user" | "assistant" | "action"
    val text: String,
    val timestampIso: String,
    val delegatedAction: String? = null
)

@Serializable
data class AiRuntimeSpec(
    val id: String,
    val name: String,
    val sizeLabel: String,
    val ramRequiredLabel: String,
    val license: String,
    val sha256: String,
    val installed: Boolean = false
)

@Serializable
data class OnlineAiConfig(
    val provider: String = "Gemini",
    val modelName: String = "gemini-2.5-flash",
    val endpointHint: String = "https://generativelanguage.googleapis.com",
    val keyConfiguredInKeystore: Boolean = false,
    val confirmBeforeEverySend: Boolean = true
)

@Serializable
data class CustomThemeSpec(
    val id: String,
    val name: String,
    val basePreset: ThemePreset,
    val darkModeOverride: Boolean? = null,
    val accentHex: String = "#0E6B59",
    val cornerRadiusDp: Int = 18,
    val fontScale: Float = 1.0f
)

@Serializable
data class DeviceSnapshot(
    val batteryPct: Int = 0,
    val charging: Boolean = false,
    val tempCelsius: Float = 0f,
    val thermalStatusLabel: String = "Desconocido",
    val ramUsedMb: Long = 0,
    val ramTotalMb: Long = 0,
    val storageUsedGb: Long = 0,
    val storageTotalGb: Long = 0,
    val privateDnsHost: String = "No expuesto / solo lectura",
    val windowAnimationScale: Float = 1.0f,
    val transitionAnimationScale: Float = 1.0f,
    val animatorDurationScale: Float = 1.0f,
    val wifiScanThrottleEnabled: Boolean? = null,
    val showTouchesEnabled: Boolean? = null,
    val alwaysOnDisplayEnabled: Boolean? = null,
    val nightDisplayEnabled: Boolean? = null,
    val brightnessLevel: Int? = null,
    val brightnessAuto: Boolean? = null,
    val screenTimeoutMs: Long? = null,
    val densityDpi: Int = 0,
    val refreshRateHz: Float = 60f,
    val networkTransport: String = "Desconocido",
    val vpnActive: Boolean = false,
    val privilegeMode: PrivilegeMode = PrivilegeMode.READ_ONLY_NO_SHIZUKU,
    val shizukuInstalled: Boolean = false,
    val axManagerInstalled: Boolean = false
)

@Serializable
data class AtlasPersistedState(
    val themePreset: ThemePreset = ThemePreset.SINFONIA,
    val darkModeOverride: Boolean? = null,
    val cornerRadiusDp: Int = 18,
    val fontScale: Float = 1.0f,
    val accentHex: String? = null,
    val customThemes: List<CustomThemeSpec> = emptyList(),
    val activeProfileId: String = "equilibrado",
    val savedExitAnimationScale: String? = null,
    val customProfiles: List<AtlasProfile> = emptyList(),
    val allowlist: List<AllowlistRule> = AtlasDefaults.factoryAllowlist,
    val blacklist: List<BlacklistEntry> = AtlasDefaults.factoryBlacklist,
    val enabledFeatureIds: Set<String> = emptySet(),
    val favoriteFeatureIds: Set<String> = setOf("feat.anim_scales", "feat.wifi_throttle", "feat.fstrim"),
    val recentFeatureIds: List<String> = emptyList(),
    val games: List<GameEntry> = AtlasDefaults.defaultGames,
    val automationRules: List<AutomationRule> = AtlasDefaults.defaultAutomationRules,
    val automationsPaused: Boolean = false,
    val aiWeights: AiNeuralWeights = AiNeuralWeights(),
    val aiAutonomy: AiAutonomyLevel = AiAutonomyLevel.SOLO_AVISAR,
    val aiChatHistory: List<AiChatMessage> = emptyList(),
    val onlineAiConfig: OnlineAiConfig = OnlineAiConfig(),
    val updateChannel: UpdateChannel = UpdateChannel.BETA,
    val languageCode: String = "es",
    val safeModeEnabled: Boolean = false,
    val keyInvalidationDetected: Boolean = false,
    val lastTodoListoMessage: String? = null
)

data class ParityRow(
    val phase: String,
    val feature: String,
    val location: String,
    val webStatus: String,
    val apkStatus: String,
    val realPhoneStatus: String
)

object AtlasDefaults {
    const val GENESIS_HASH = "GENESIS_ATLAS_CORE_V2_3"

    fun profileIdForAnimationScale(scale: Float): String = when {
        kotlin.math.abs(scale - 0.1f) < 0.03f -> "ahorro"
        kotlin.math.abs(scale - 0.2f) < 0.03f -> "jugar"
        kotlin.math.abs(scale - 0.5f) < 0.03f -> "diario"
        else -> "equilibrado"
    }

    fun calculateHealthScore(snap: DeviceSnapshot): Pair<Int, String> {
        var score = 100
        val reasons = mutableListOf<String>()
        if (snap.tempCelsius >= 42f) {
            score -= 28; reasons += "Temperatura crítica"
        } else if (snap.tempCelsius > 38f) {
            score -= 12; reasons += "Temperatura elevada"
        }
        if (snap.batteryPct in 1..20 && !snap.charging) {
            score -= 15; reasons += "Batería baja"
        }
        if (snap.ramTotalMb > 0) {
            val ramRatio = snap.ramUsedMb.toFloat() / snap.ramTotalMb.toFloat()
            if (ramRatio > 0.88f) { score -= 14; reasons += "RAM muy ocupada" }
            else if (ramRatio > 0.78f) { score -= 6; reasons += "RAM moderada" }
        }
        if (snap.storageTotalGb > 0) {
            val diskRatio = snap.storageUsedGb.toFloat() / snap.storageTotalGb.toFloat()
            if (diskRatio > 0.90f) { score -= 14; reasons += "Disco casi lleno" }
            else if (diskRatio > 0.80f) { score -= 6; reasons += "Disco >80%" }
        }
        if (snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
            score -= 5; reasons += "Solo lectura (sin Shizuku)"
        }
        val finalScore = score.coerceIn(0, 100)
        val explanation = if (reasons.isEmpty()) "Equilibrio térmico, memoria y energía óptimos." else reasons.joinToString(" · ")
        return finalScore to explanation
    }

    val factoryAllowlist = listOf(
        AllowlistRule(
            id = "wl.anim_window",
            prefix = "settings put global",
            subcommand = "window_animation_scale",
            allowedValues = "0.1 | 0.2 | 0.5 | 1.0",
            risk = RiskLevel.SEGURO,
            description = "Escala de animación de ventanas con snapshot previo."
        ),
        AllowlistRule(
            id = "wl.anim_transition",
            prefix = "settings put global",
            subcommand = "transition_animation_scale",
            allowedValues = "0.1 | 0.2 | 0.5 | 1.0",
            risk = RiskLevel.SEGURO,
            description = "Escala de transición de pantallas."
        ),
        AllowlistRule(
            id = "wl.anim_animator",
            prefix = "settings put global",
            subcommand = "animator_duration_scale",
            allowedValues = "0.1 | 0.2 | 0.5 | 1.0",
            risk = RiskLevel.SEGURO,
            description = "Escala de duración de animadores."
        ),
        AllowlistRule(
            id = "wl.anim_get_global",
            prefix = "settings get global",
            subcommand = "",
            allowedValues = "window/transition/animator_scale | wifi_scan_throttle_enabled | private_dns_mode | zen_mode",
            risk = RiskLevel.SEGURO,
            description = "Lectura verificada de claves globales por shell UID 2000."
        ),
        AllowlistRule(
            id = "wl.settings_get_system",
            prefix = "settings get system",
            subcommand = "",
            allowedValues = "screen_brightness | screen_brightness_mode | screen_off_timeout | show_touches",
            risk = RiskLevel.SEGURO,
            description = "Lectura de claves de pantalla/sistema permitidas."
        ),
        AllowlistRule(
            id = "wl.settings_get_secure",
            prefix = "settings get secure",
            subcommand = "",
            allowedValues = "doze_always_on | night_display_activated",
            risk = RiskLevel.SEGURO,
            description = "Lectura de AOD y luz cálida."
        ),
        AllowlistRule(
            id = "wl.wifi_throttle",
            prefix = "settings put global",
            subcommand = "wifi_scan_throttle_enabled",
            allowedValues = "0 | 1",
            risk = RiskLevel.SEGURO,
            description = "Limitación de escaneo Wi-Fi en segundo plano."
        ),
        AllowlistRule(
            id = "wl.show_touches",
            prefix = "settings put system",
            subcommand = "show_touches",
            allowedValues = "0 | 1",
            risk = RiskLevel.SEGURO,
            description = "Indicador visual de toques en pantalla."
        ),
        AllowlistRule(
            id = "wl.brightness_mode",
            prefix = "settings put system",
            subcommand = "screen_brightness_mode",
            allowedValues = "0 (manual) | 1 (adaptativo)",
            risk = RiskLevel.SEGURO,
            description = "Alternar brillo adaptativo/manual."
        ),
        AllowlistRule(
            id = "wl.brightness_level",
            prefix = "settings put system",
            subcommand = "screen_brightness",
            allowedValues = "1..255",
            risk = RiskLevel.SEGURO,
            description = "Nivel de brillo manual seguro."
        ),
        AllowlistRule(
            id = "wl.screen_timeout",
            prefix = "settings put system",
            subcommand = "screen_off_timeout",
            allowedValues = "15000 | 30000 | 60000 | 120000 | 300000 | 600000",
            risk = RiskLevel.SEGURO,
            description = "Tiempo de espera de pantalla."
        ),
        AllowlistRule(
            id = "wl.doze_aod",
            prefix = "settings put secure",
            subcommand = "doze_always_on",
            allowedValues = "0 | 1",
            risk = RiskLevel.NORMAL,
            description = "Always On Display reversible."
        ),
        AllowlistRule(
            id = "wl.night_display",
            prefix = "settings put secure",
            subcommand = "night_display_activated",
            allowedValues = "0 | 1",
            risk = RiskLevel.SEGURO,
            description = "Luz cálida / descanso visual."
        ),
        AllowlistRule(
            id = "wl.standby_bucket",
            prefix = "am",
            subcommand = "set-standby-bucket",
            allowedValues = "active | working_set | frequent | rare | restricted",
            risk = RiskLevel.NORMAL,
            description = "Standby bucket reversible para Doze."
        ),
        AllowlistRule(
            id = "wl.game_mode",
            prefix = "cmd game",
            subcommand = "mode",
            allowedValues = "(standard|performance|battery) <paquete>",
            risk = RiskLevel.NORMAL,
            description = "GameManager oficial de Android."
        ),
        AllowlistRule(
            id = "wl.art_compile",
            prefix = "cmd package",
            subcommand = "compile -m",
            allowedValues = "speed-profile <paquete>",
            risk = RiskLevel.AVANZADO,
            description = "Optimización ART segura por perfil."
        ),
        AllowlistRule(
            id = "wl.wm_density",
            prefix = "wm",
            subcommand = "density",
            allowedValues = "200..640 | reset",
            risk = RiskLevel.NORMAL,
            description = "Densidad DPI reversible de pantalla."
        ),
        AllowlistRule(
            id = "wl.freeze_pkg",
            prefix = "pm",
            subcommand = "disable-user --user 0",
            allowedValues = "<paquete no crítico>",
            risk = RiskLevel.AVANZADO,
            description = "Congelación / debloat reversible usuario 0."
        ),
        AllowlistRule(
            id = "wl.unfreeze_pkg",
            prefix = "pm",
            subcommand = "enable",
            allowedValues = "<paquete>",
            risk = RiskLevel.NORMAL,
            description = "Reactivar paquete congelado."
        ),
        AllowlistRule(
            id = "wl.appops_bg",
            prefix = "cmd appops",
            subcommand = "set",
            allowedValues = "<paquete> RUN_IN_BACKGROUND (allow|ignore)",
            risk = RiskLevel.AVANZADO,
            description = "Contención reversible por App Ops."
        ),
        AllowlistRule(
            id = "wl.fstrim",
            prefix = "sm",
            subcommand = "fstrim",
            allowedValues = "(sin parámetros; temp ≤38 °C y batería ≥30% o carga)",
            risk = RiskLevel.AVANZADO,
            description = "Mantenimiento TRIM de almacenamiento flash."
        ),
        AllowlistRule(
            id = "wl.device_config_lmkd",
            prefix = "device_config",
            subcommand = "put",
            allowedValues = "lmkd_native",
            risk = RiskLevel.EXPERTO,
            enabled = false,
            description = "Experimental / solo lectura si OEM o SELinux bloquean."
        )
    )

    val factoryBlacklist = listOf(
        BlacklistEntry("bl.systemui", "com.android.systemui", true, "Interfaz crítica del sistema."),
        BlacklistEntry("bl.telecom", "com.android.server.telecom", true, "Llamadas de emergencia y servicio telefónico."),
        BlacklistEntry("bl.settings", "com.android.settings", true, "Ajustes del sistema necesarios para recuperación."),
        BlacklistEntry("bl.talkback", "com.google.android.marvin.talkback", true, "Servicio de accesibilidad excluido por defecto."),
        BlacklistEntry("bl.shizuku", "moe.shizuku.privileged.api", true, "Puente de privilegios requerido para rollback."),
        BlacklistEntry("bl.rm_rf", "rm -rf", false, "Eliminación recursiva sin snapshot prohibida por diseño.")
    )

    val builtInProfiles = listOf(
        AtlasProfile("diario", "Diario", "Animaciones 0.5x y equilibrio diario.", AnimationScale.X05, true),
        AtlasProfile("jugar", "Jugar", "Animaciones 0.2x, DND opcional y respuesta ágil.", AnimationScale.X02, true, dndEnabled = true, targetHzLabel = "120 Hz"),
        AtlasProfile("ahorro", "Ahorro", "Animaciones 0.1x y menor escaneo Wi-Fi.", AnimationScale.X01, true, targetHzLabel = "60 Hz"),
        AtlasProfile("equilibrado", "Equilibrado", "Escala estándar 1.0x de fábrica.", AnimationScale.X10, true),
        AtlasProfile("trabajo", "Trabajo", "0.5x fluido, sin interrupciones de fondo.", AnimationScale.X05, true),
        AtlasProfile("estudio", "Estudio", "0.5x, modo No Molestar y luz cálida.", AnimationScale.X05, true, dndEnabled = true, warmLightEnabled = true),
        AtlasProfile("viaje", "Viaje", "0.2x rápido con enfoque de autonomía.", AnimationScale.X02, true, targetHzLabel = "60 Hz"),
        AtlasProfile("noche", "Noche", "0.5x, descanso visual cálido y bajo consumo.", AnimationScale.X05, true, dndEnabled = true, warmLightEnabled = true),
        AtlasProfile("personalizado", "Personalizado", "Ajustado manualmente según tus tarjetas.", AnimationScale.X05, true)
    )

    val defaultGames = listOf(
        GameEntry("com.activision.callofduty.shooter", "Call of Duty: Mobile", "performance", AnimationScale.X02, "120 Hz", true),
        GameEntry("com.tencent.ig", "PUBG Mobile", "performance", AnimationScale.X02, "90 Hz", true),
        GameEntry("com.miHoYo.GenshinImpact", "Genshin Impact", "performance", AnimationScale.X02, "60 Hz", true),
        GameEntry("com.dts.freefireth", "Free Fire", "performance", AnimationScale.X01, "90 Hz", true),
        GameEntry("com.supercell.brawlstars", "Brawl Stars", "standard", AnimationScale.X05, "120 Hz", false),
        GameEntry("com.mojang.minecraftpe", "Minecraft", "standard", AnimationScale.X05, "90 Hz", false)
    )

    val defaultAutomationRules = listOf(
        AutomationRule("auto.low_bat", "Ahorro al bajar batería", TriggerType.BATERIA_BAJA, "20%", "ahorro", "Activar perfil Ahorro (0.1x)", true),
        AutomationRule("auto.high_temp", "Protección térmica", TriggerType.TEMPERATURA_ALTA, "40 °C", "ahorro", "Avisar y bajar carga a Ahorro", true),
        AutomationRule("auto.night", "Descanso nocturno", TriggerType.HORA_NOCTURNA, "23:00–07:00", "noche", "Activar perfil Noche con luz cálida", false)
    )

    val optionalAiRuntimes = listOf(
        AiRuntimeSpec(
            id = "rt.atlas_tiny_mlp",
            name = "Atlas Neural Core (integrado)",
            sizeLabel = "0 MB (nativo)",
            ramRequiredLabel = "< 4 MB RAM",
            license = "Apache-2.0",
            sha256 = "integrado-sin-descarga",
            installed = true
        ),
        AiRuntimeSpec(
            id = "rt.gemma_2b_int4",
            name = "Runtime local opcional (quantizado INT4)",
            sizeLabel = "1.4 GB (solo bajo consentimiento)",
            ramRequiredLabel = "≥ 6 GB RAM recomendados",
            license = "Gemma Terms",
            sha256 = "verificación-SHA256-requerida-al-descargar",
            installed = false
        )
    )

    val declarativeModules = listOf(
        AtlasModuleSpec("atlas.animation_scale_override", "1.3.0", "Escalas de animación (3 claves)", FeatureCategory.OPTIMIZACION, true, true, true, ThermalZone.NORMAL, false, "sha256:a91c...f401"),
        AtlasModuleSpec("atlas.game_manager", "1.1.0", "GameManager oficial por paquete", FeatureCategory.JUEGOS, true, true, true, ThermalZone.NORMAL, false, "sha256:3d18...9b12"),
        AtlasModuleSpec("atlas.wifi_scan_throttle", "1.1.0", "Escaneo Wi-Fi en segundo plano", FeatureCategory.RED, true, true, true, ThermalZone.NORMAL, false, "sha256:c04e...82d9"),
        AtlasModuleSpec("atlas.doze_wakelock_control", "1.1.4", "Doze y standby buckets", FeatureCategory.BATERIA, true, true, true, ThermalZone.NORMAL, false, "sha256:7f02...31aa", "Requiere UID 2000 para aplicar buckets."),
        AtlasModuleSpec("atlas.permission_sensor_audit", "1.3.0", "Auditoría de permisos y rastreadores", FeatureCategory.APPS, false, true, true, ThermalZone.NORMAL, false, "sha256:5b21...e702"),
        AtlasModuleSpec("atlas.telemetry_touch_storage_suite", "1.2.0", "Almacenamiento y sm fstrim", FeatureCategory.ALMACENAMIENTO, true, true, true, ThermalZone.NORMAL, false, "sha256:88a1...4d00"),
        AtlasModuleSpec("atlas.display_density_aod", "1.0.4", "DPI, AOD, luz cálida y toques", FeatureCategory.PANTALLA, true, true, true, ThermalZone.NORMAL, false, "sha256:9c44...10f8"),
        AtlasModuleSpec("atlas.art_profile_compile", "1.0.2", "Compilación ART speed-profile", FeatureCategory.LABORATORIO, true, true, false, ThermalZone.CAUTION, false, "sha256:44e7...7a21"),
        AtlasModuleSpec("atlas.lmkd_zram_control", "1.0.2", "LMKd y zRAM", FeatureCategory.LABORATORIO, true, true, true, ThermalZone.NORMAL, true, "sha256:1f99...c012", "Solo lectura / experimental hasta demostrar efecto OEM."),
        AtlasModuleSpec("atlas.gpu_driver_optin", "0.9.0", "Driver GPU / ANGLE", FeatureCategory.JUEGOS, true, true, true, ThermalZone.CAUTION, true, "sha256:d208...00fe", "Experimental opt-in; depende de soporte OEM.")
    )

    val parityMatrixV23 = listOf(
        ParityRow("Fase A", "Fix Shizuku 3 escalas + settings get global + causa exacta", "Optimizar / Diario", "Espejo", "Real (ShizukuBridge + PsevjEngine)", "Validar v2.3.0"),
        ParityRow("Fase A", "Migración allowlist sin perder reglas wl.anim_*", "Listas / Datos", "Real", "Real (mergeFactoryRules)", "Validar v2.3.0"),
        ParityRow("Fase A", "DNS privado redactado por defecto + toggle ver", "Inicio / Diagnóstico", "Real", "Real (maskPrivateDnsHost)", "Validar v2.3.0"),
        ParityRow("Fase A", "Perfil activo coherente con escala real", "Inicio / Optimizar", "Real", "Real (profileIdForAnimationScale)", "Validar v2.3.0"),
        ParityRow("Fase A", "Tarjetas FeatureCard universales + búsqueda + filtros", "Global", "Espejo", "Real (Compose M3)", "Validar v2.3.0"),
        ParityRow("Fase A", "9 perfiles con snapshot y restauración exacta", "Inicio / Optimizar", "Real", "Real (DataStore)", "Validar v2.3.0"),
        ParityRow("Fase A", "Temas día/noche + Material You + radio/fuente/tema propio", "Sistema", "Real", "Real (AtlasTheme)", "Validar v2.3.0"),
        ParityRow("Fase B", "Juegos: biblioteca, personalizado, GameManager, ART", "Juegos", "Espejo", "Real UID 2000 / solo lectura", "Pendiente"),
        ParityRow("Fase B", "Herramientas: Wi-Fi scan, fstrim, toques, AOD, luz cálida, DPI", "Herramientas", "Espejo", "Real UID 2000 + guardas", "Pendiente"),
        ParityRow("Fase B", "Benchmark CPU/IO real + sensores hardware reales", "Herramientas", "Vista previa", "Real (SensorManager / JVM)", "Pendiente"),
        ParityRow("Fase B", "Automatización con histéresis 120 s y pausa global", "Optimizar", "Vista previa", "Real (AutomationEngine)", "Pendiente"),
        ParityRow("Fase C", "IA neuronal local dinámica + chat que delega", "IA", "Server Gemini", "Real (LocalAiEngine)", "Pendiente"),
        ParityRow("Fase D", "Módulos declarativos SHA-256 + respaldo AES-GCM + canales", "Listas / Sistema", "Web Crypto", "Keystore + JSON cifrado", "Pendiente")
    )
}
