package com.atlascore.android.core.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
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
enum class PrivilegeMode { SHIZUKU_UID2000, WRITE_SECURE_SETTINGS, READ_ONLY_NO_SHIZUKU }

@Serializable
enum class ThemePreset(val displayName: String, val isDark: Boolean) {
    CARBON("Carbon", true),
    AMOLED("AMOLED", true),
    BOSQUE("Bosque nocturno", true),
    GRAFITO("Grafito", true),
    SINFONIA("Sinfonía Orgánica", false),
    CLARO("Auto claro expresivo", false),
    LAB("Lab", false),
    CANDY("Candy", false),
    MATERIAL_YOU("Material You", false)
}

@Serializable
enum class V4ThemePalette(
    val displayName: String,
    val primaryHex: String,
    val secondaryHex: String,
    val darkBgHex: String,
    val lightBgHex: String,
    val subtitle: String
) {
    APEX_CYBER(
        displayName = "Apex Cyber",
        primaryHex = "#00E5FF",
        secondaryHex = "#7C4DFF",
        darkBgHex = "#090D16",
        lightBgHex = "#F2F7FA",
        subtitle = "Cian eléctrico + Violeta sobre grafito profundo"
    ),
    EMERALD_PULSE(
        displayName = "Emerald Pulse",
        primaryHex = "#00E676",
        secondaryHex = "#1DE9B6",
        darkBgHex = "#07120E",
        lightBgHex = "#F1F9F4",
        subtitle = "Verde táctico bio-luminiscente"
    ),
    SOLAR_FLARE(
        displayName = "Solar Flare",
        primaryHex = "#FF6D00",
        secondaryHex = "#FFC400",
        darkBgHex = "#140D07",
        lightBgHex = "#FBF5EE",
        subtitle = "Ámbar volcánico de alto contraste"
    ),
    MONOCHROME_PRO(
        displayName = "Monochrome Pro",
        primaryHex = "#ECEFF1",
        secondaryHex = "#90A4AE",
        darkBgHex = "#0C0E10",
        lightBgHex = "#F6F7F8",
        subtitle = "Minimalismo puro de precisión"
    )
}

@Serializable
enum class AgentAutonomyMode(
    val label: String,
    val description: String
) {
    COPILOTO_SEGURO(
        label = "Copiloto Seguro",
        description = "Propone el plan y pide confirmación antes de ejecutar herramientas."
    ),
    PILOTO_INTELIGENTE(
        label = "Piloto Inteligente",
        description = "Ejecuta acciones seguras y reversibles automáticamente; confirma las avanzadas."
    ),
    GUARDIAN_AI(
        label = "Guardian AI",
        description = "Supervisión reactiva cada 15 s durante partidas (térmica, FPS y enfriamiento)."
    )
}

@Serializable
data class SessionBenchmark(
    val id: String,
    val packageName: String,
    val gameName: String,
    val startedAtIso: String,
    val durationSec: Long,
    val avgFps: Float,
    val onePercentLowFps: Float,
    val startTempC: Float,
    val peakTempC: Float,
    val batteryStartPct: Int,
    val batteryEndPct: Int,
    val profileUsed: String
) {
    val batteryDeltaPct: Int get() = (batteryEndPct - batteryStartPct)
}

@Serializable
data class DeviceBenchmarkRecord(
    val id: String,
    val timestampEpochMs: Long,
    val cpuDurationMs: Long,
    val cpuScoreOpsPerSec: Long,
    val ioWriteReadMs: Long,
    val networkTcpLatencyMs: Long? = null,
    val before: DeviceSnapshot = DeviceSnapshot(),
    val after: DeviceSnapshot = DeviceSnapshot()
)

@Serializable
data class RealBenchmarkHistoryEntry(
    val id: String,
    val measuredAtMs: Long,
    val measuredAtIso: String,
    val cpuMs: Double,
    val memoryMbPerSec: Double? = null,
    val storageWriteMbPerSec: Double? = null,
    val freeStorageGb: Double? = null,
    val refreshHz: Float = 60f,
    val tempCelsius: Float = 0f,
    val batteryPct: Int = 0
)

@Serializable
data class ThermalGuardConfig(
    val systemThermalGuardEnabled: Boolean = true,
    val systemWarnStatus: Int = 2,
    val systemRollbackStatus: Int = 4,
    val batteryGuardEnabled: Boolean = true,
    val batteryCriticalCelsius: Float = 44.0f,
    val coolingResumeCelsius: Float = 38.0f
)

@Serializable
enum class JournalActor(val label: String) {
    USER("Usuario"),
    AUTOMATION("Automatización"),
    AI_LOCAL("Regla local"),
    SYSTEM("Sistema")
}

@Serializable
data class OemSettingEntry(
    val namespace: String,
    val key: String,
    val value: String,
    val matchedKeyword: String
)

@Serializable
enum class ContextualTriggerKind(val label: String) {
    POWER_CONNECTED("Cargador conectado"),
    POWER_DISCONNECTED("Cargador desconectado"),
    PACKAGE_REPLACED("App / juego actualizado (Auto-AOT)")
}

@Serializable
data class ContextualRule(
    val id: String,
    val name: String,
    val trigger: ContextualTriggerKind,
    val enabled: Boolean = true,
    val actionProfileId: String? = null,
    val autoAotSpeedProfile: Boolean = false,
    val note: String = ""
)

@Serializable
data class StoreModuleSpec(
    val id: String,
    val version: String,
    val title: String,
    val category: String,
    val description: String,
    val author: String = "Price627-SAS",
    val requiresUid2000: Boolean = true,
    val readOnlyFallback: Boolean = true,
    val reversible: Boolean = true,
    val thermalLevel: String = "normal",
    val experimental: Boolean = false,
    val preconditions: List<String> = emptyList(),
    val snapshotKeys: List<String> = emptyList(),
    val rollbackStrategy: String = "Restaurar copia previa",
    val commands: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val sha256: String = "",
    val actionKey: String = "",
    val riskLevel: String = "Normal",
    val requiredBridge: String = "Asistente de permisos",
    val beginnerSummary: String = "",
    val advancedDetail: String = ""
)

@Serializable
enum class UxMode(val label: String) {
    PRINCIPIANTE("Principiante"),
    AVANZADO("Avanzado")
}

@Serializable
enum class ProtocolMode(val label: String) {
    SOLO_LECTURA("Solo lectura"),
    SEGURO("Seguro"),
    NORMAL("Normal"),
    AVANZADO("Avanzado"),
    RIESGO("Riesgo")
}

@Serializable
enum class ExecutionMode(val label: String) {
    MANUAL("Manual"),
    AUTOMATICO("Automático"),
    DISPARADOR("Disparador"),
    IA_LOCAL("Regla local")
}

@Serializable
enum class ProtocolScope(val label: String) {
    GLOBAL("Global"),
    PERFIL("Perfil"),
    JUEGO("Juego"),
    APP("App")
}

@Serializable
data class ProtocolConfig(
    val mode: ProtocolMode = ProtocolMode.SEGURO,
    val execution: ExecutionMode = ExecutionMode.MANUAL,
    val scope: ProtocolScope = ProtocolScope.GLOBAL,
    val paramPreset: String = "Óptimo"
)

@Serializable
enum class AnimationScale(val value: String, val floatValue: Float) {
    X00("0.0", 0.0f),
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
enum class StorageProbeStatus {
    NOT_APPLICABLE,
    APPLIED_NO_PROBE,
    VERIFIED_WITH_PROBE,
    PROBE_FAILED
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
    val probeStatus: StorageProbeStatus = StorageProbeStatus.NOT_APPLICABLE,
    val exitCode: Int? = null,
    val reversible: Boolean,
    val rolledBack: Boolean = false,
    val keyPath: String? = null,
    val beforeValue: String? = null,
    val afterValue: String? = null,
    val diagnosticDetail: String = "",
    val steps: List<JournalStepTrace>,
    val prevHash: String,
    val hash: String,
    val encrypted: EncryptedEnvelope? = null,
    val actor: JournalActor = JournalActor.USER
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

/**
 * Common declarative module contract (zero arbitrary code, zero free shell).
 */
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
    val preconditions: String = "Sin precondiciones especiales",
    val snapshotKeys: List<String> = emptyList(),
    val rollbackStrategy: String = "Restauración exacta del snapshot previo",
    val signer: String = "Price627-SAS (catálogo declarativo)",
    val publicKeyHint: String = "ed25519:atlas-core-pub-v2",
    val sha256Hint: String = "sha256:declarativo-verificado",
    val installed: Boolean = true,
    val updateAvailable: Boolean = false,
    val revoked: Boolean = false,
    val note: String = ""
)

@Serializable
data class FrozenAppRecord(
    val packageName: String,
    val label: String,
    val bridge: String,
    val frozenAtIso: String,
    val snapshotEnabledSetting: Int = 0,
    val wasSuspended: Boolean = false
)

@Serializable
data class AuditedAppInfo(
    val label: String,
    val packageName: String,
    val isSystem: Boolean,
    val hasBootCompleted: Boolean,
    val requestedDangerousCount: Int,
    val criticalExcluded: Boolean,
    val isLikelyGame: Boolean = false,
    val isFrozen: Boolean = false,
    val isSuspended: Boolean = false,
    val enabledStateCode: Int = 0,
    val freezeBridge: String = "",
    val criticalReason: String = ""
)

@Serializable
enum class GameMode(
    val cliValue: String,
    val numericCode: Int,
    val label: String
) {
    STANDARD("standard", 1, "Estándar"),
    PERFORMANCE("performance", 2, "Rendimiento"),
    BATTERY("battery", 3, "Ahorro");

    val numericString: String get() = numericCode.toString()

    companion object {
        fun fromRaw(raw: String): GameMode? = when (raw.trim().lowercase()) {
            "1", "standard", "estandar", "estándar" -> STANDARD
            "2", "performance", "rendimiento" -> PERFORMANCE
            "3", "battery", "ahorro" -> BATTERY
            else -> null
        }
    }
}

@Serializable
enum class ResolutionScalePreset(val percent: Int, val label: String) {
    NATIVE(100, "100% Nativo"),
    BALANCED_85(85, "85% Equilibrado"),
    APEX_75(75, "75% Máximo FPS");

    companion object {
        fun fromPercent(percent: Int): ResolutionScalePreset = when {
            percent <= 75 -> APEX_75
            percent <= 85 -> BALANCED_85
            else -> NATIVE
        }
    }
}

@Serializable
enum class CrosshairStyle(val label: String) {
    DOT("Punto"),
    CROSS("Cruz"),
    CIRCLE("Círculo")
}

@Serializable
data class CrosshairConfig(
    val enabled: Boolean = false,
    val style: CrosshairStyle = CrosshairStyle.CROSS,
    val colorHex: String = "#3DD6A4",
    val sizeDp: Int = 22
)

@Serializable
data class DisplayScalePlan(
    val targetWidth: Int,
    val targetHeight: Int,
    val targetDpi: Int,
    val percent: Int,
    val wmSizeCommand: String,
    val wmDensityCommand: String
)

@Serializable
data class ApexEngineConfig(
    val zeroTouchEnabled: Boolean = false,
    val overlayEnabled: Boolean = false,
    val overlayAnchorX: Int = 24,
    val overlayAnchorY: Int = 180,
    val crosshair: CrosshairConfig = CrosshairConfig(),
    val firewallPackages: Set<String> = emptySet(),
    val hibernationPackages: Set<String> = emptySet(),
    val masterSyncPausedBySession: Boolean = false,
    val oledPixelShiftEnabled: Boolean = true,
    val wifiLowLatencyEnabled: Boolean = true,
    val dndPolicyInGameEnabled: Boolean = true,
    val preferNativeGameOverlay: Boolean = true,
    val overlayOpacity: Float = 0.92f,
    val overlayScale: Float = 1.0f,
    val overlayCollapsed: Boolean = true,
    val overlayDisplayMode: String = "COMPACT",
    val overlaySnapEdges: Boolean = true
)

@Serializable
data class GameEntry(
    val packageName: String,
    val name: String,
    val region: String = "Global",
    val mode: String = GameMode.PERFORMANCE.cliValue,
    val renderScale: Float = 1.0f,
    val targetFps: Int = 60,
    val animationScale: AnimationScale = AnimationScale.X02,
    val targetHzLabel: String = "120 Hz",
    val dndEnabled: Boolean = true,
    val crosshairEnabled: Boolean = false,
    val artCompiled: Boolean = false,
    val isCustom: Boolean = false,
    val resolutionPercent: Int = 100,
    val autoOverlay: Boolean = false,
    val autoFirewall: Boolean = false,
    val useGameOverlay: Boolean = true,
    val aotCompiledMode: String? = null
) {
    val gameMode: GameMode
        get() = GameMode.fromRaw(mode) ?: GameMode.STANDARD
}

@Serializable
data class GameSessionSnapshot(
    val active: Boolean = false,
    val packageName: String? = null,
    val gameName: String? = null,
    val prevAnimationScale: String = "1.0",
    val prevDndZenMode: Int? = null,
    val prevWmSizeOverride: String? = null,
    val prevFixedPerformance: Boolean = false,
    val startedAtEpochMs: Long = 0L,
    val prevWmDensity: Int? = null,
    val prevMasterSync: Boolean? = null,
    val prevPeakRefreshRate: String? = null,
    val prevMinRefreshRate: String? = null,
    val overlayActive: Boolean = false,
    val firewallActive: Boolean = false,
    val thermalDegraded: Boolean = false,
    val prevInterruptionFilter: Int? = null,
    val usedGameOverlay: Boolean = false,
    val softHibernatedBuckets: Map<String, String> = emptyMap(),
    val wifiLockHeld: Boolean = false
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
data class SnapshotSample(
    val epochMs: Long,
    val batteryPct: Int,
    val charging: Boolean,
    val tempCelsius: Float,
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val storageUsedGb: Long,
    val storageTotalGb: Long
)

@Serializable
data class AiNeuralWeights(
    val wThermal: Float = -0.35f,
    val wBattery: Float = 0.28f,
    val wRamPressure: Float = -0.22f,
    val wStoragePressure: Float = -0.15f,
    val wCpuPerformance: Float = 0.18f,
    val wNetworkLatency: Float = -0.18f,
    val wSuccessFeedback: Float = 0.40f,
    val wRollbackPenalty: Float = -0.45f,
    val bias: Float = 0.10f,
    val samplesSeen: Int = 0,
    val helpfulVotes: Int = 0,
    val unhelpfulVotes: Int = 0
)

@Serializable
enum class AiProviderKind(
    val displayName: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    GEMINI("Gemini (Google AI)", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com"),
    GROQ("Groq", "llama-3.3-70b-versatile", "https://api.groq.com/openai/v1"),
    OPENAI_COMPATIBLE("Compatible OpenAI", "gpt-4o-mini", "https://api.openai.com/v1")
}

@Serializable
data class AiChatMessage(
    val id: String,
    val role: String, // "user" | "assistant" | "action"
    val text: String,
    val timestampIso: String,
    val delegatedAction: String? = null,
    val providerLabel: String? = null,
    val modelLabel: String? = null,
    val errorMessage: String? = null,
    val attachmentName: String? = null,
    val sourceKind: com.atlascore.android.core.ai.LilithSourceKind? = null,
    val citations: List<com.atlascore.android.core.ai.LilithCitation> = emptyList(),
    val dataTimestampLabel: String? = null
)

@Serializable
data class AiConversationThread(
    val id: String,
    val title: String,
    val updatedAtIso: String,
    val messages: List<AiChatMessage> = emptyList()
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
    val provider: String = "Gemini (Google AI)",
    val providerKind: AiProviderKind = AiProviderKind.GEMINI,
    val modelName: String = "gemini-3.5-flash-lite",
    val modelCustomized: Boolean = false,
    val enableWebSearchGrounding: Boolean = true,
    val endpointHint: String = "https://generativelanguage.googleapis.com",
    val customBaseUrl: String = "https://api.openai.com/v1",
    val keyConfiguredInKeystore: Boolean = false,
    val confirmBeforeEverySend: Boolean = true,
    val doNotAskSendAgain: Boolean = false,
    val sendDeviceSummary: Boolean = true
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
    val supportedRefreshRatesHz: List<Int> = emptyList(),
    val crossWindowBlurEnabled: Boolean? = null,
    val hasWriteSecureSettings: Boolean = false,
    val networkTransport: String = "Desconocido",
    val vpnActive: Boolean = false,
    val privilegeMode: PrivilegeMode = PrivilegeMode.READ_ONLY_NO_SHIZUKU,
    val shizukuInstalled: Boolean = false,
    val cachedAppsFreezer: String? = null,
    val fixedPerformanceMode: Boolean? = null,
    val lowPowerEnabled: Boolean? = null,
    val adaptiveBatteryEnabled: Boolean? = null,
    val dndZenMode: Int? = null,
    val wmSizeSummary: String? = null,
    val systemThermalStatus: Int? = null
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AtlasPersistedState(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val schemaVersion: Int = 29,
    val themePreset: ThemePreset = ThemePreset.CARBON,
    val darkModeOverride: Boolean? = true,
    val cornerRadiusDp: Int = 18,
    val fontScale: Float = 1.0f,
    val accentHex: String? = null,
    val customThemes: List<CustomThemeSpec> = emptyList(),
    val uxMode: UxMode = UxMode.PRINCIPIANTE,
    val activeProfileId: String = "equilibrado",
    val preferredAnimationScale: AnimationScale? = null,
    val savedExitAnimationScale: String? = null,
    val fstrimRetryWhenCool: Boolean = false,
    val customProfiles: List<AtlasProfile> = emptyList(),
    val allowlist: List<AllowlistRule> = AtlasDefaults.factoryAllowlist,
    val blacklist: List<BlacklistEntry> = AtlasDefaults.factoryBlacklist,
    val enabledFeatureIds: Set<String> = emptySet(),
    val enabledModuleIds: Set<String> = setOf(
        "atlas.animation_scale_override",
        "atlas.telemetry_touch_storage_suite",
        "atlas.autostart_boot_audit",
        "atlas.trigger_engine",
        "atlas.doze_wakelock_control",
        "atlas.permission_sensor_audit"
    ),
    val favoriteFeatureIds: Set<String> = setOf("feat.anim_scales", "feat.wifi_throttle", "feat.fstrim"),
    val recentFeatureIds: List<String> = emptyList(),
    val selectedDnsProfileId: String = "auto",
    val protocolConfigs: Map<String, ProtocolConfig> = emptyMap(),
    val games: List<GameEntry> = AtlasDefaults.defaultGames,
    val automationRules: List<AutomationRule> = AtlasDefaults.defaultAutomationRules,
    val automationsPaused: Boolean = false,
    val communitySources: List<String> = listOf("https://atlas-core.price627-sas.dev/catalog.json"),
    val revokedModuleIds: Set<String> = emptySet(),
    val snapshotHistory: List<SnapshotSample> = emptyList(),
    val aiWeights: AiNeuralWeights = AiNeuralWeights(),
    val aiAutonomy: AiAutonomyLevel = AiAutonomyLevel.SOLO_AVISAR,
    val aiChatHistory: List<AiChatMessage> = emptyList(),
    val aiConversations: List<AiConversationThread> = emptyList(),
    val activeAiConversationId: String? = null,
    val onlineAiConfig: OnlineAiConfig = OnlineAiConfig(),
    val updateChannel: UpdateChannel = UpdateChannel.BETA,
    val languageCode: String = "es",
    val safeModeEnabled: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    val keyInvalidationDetected: Boolean = false,
    val lastTodoListoMessage: String? = null,
    val onboardingCompleted: Boolean = true,
    val activeGameSession: GameSessionSnapshot? = null,
    val apexConfig: ApexEngineConfig = ApexEngineConfig(),
    val v4Palette: V4ThemePalette = V4ThemePalette.APEX_CYBER,
    val useV4ExpressiveTheme: Boolean = true,
    val activeCustomThemeId: String? = null,
    val oledBlackEnabled: Boolean = false,
    val highContrastEnabled: Boolean = false,
    val uiDensity: String = "comfortable",
    val adaptiveAccentEnabled: Boolean = true,
    val aiAutonomyMode: AgentAutonomyMode = AgentAutonomyMode.PILOTO_INTELIGENTE,
    val aiApiEndpoint: String = "",
    val aiModelName: String = "",
    val localLlmModelPath: String? = null,
    val installedStoreModuleIds: Set<String> = emptySet(),
    val sessionBenchmarks: List<SessionBenchmark> = emptyList(),
    val contextualRules: List<ContextualRule> = AtlasDefaults.defaultContextualRules,
    val heavyTasksPausedByThermal: Boolean = false,
    val sensitiveSettingsHidden: Boolean = false,
    val thermalGuardConfig: ThermalGuardConfig = ThermalGuardConfig(),
    val cleanerSafTreeUris: List<String> = emptyList(),
    val frozenAppRecords: List<FrozenAppRecord> = emptyList(),
    val lastCatalogSyncIso: String = "",
    val lastCatalogVersion: String = "4.2.9",
    val uiScale: Float = 1.0f,
    val launcherIconId: String = "default",
    val storeModuleSnapshots: Map<String, String> = emptyMap(),
    val realBenchmarkHistory: List<RealBenchmarkHistoryEntry> = emptyList(),
    val hwuiRendererOverride: String? = null,
    val smallestWidthOverrideDp: Int? = null,
    val previousSmallestWidthOverrideDp: Int? = null,
    val resolutionOverride: String? = null,
    val previousResolutionOverride: String? = null,
    val dpiOverride: Int? = null,
    val previousDpiOverride: Int? = null,
    val lastBootReapplySummary: String = "",
    val dailyPhrasesEnabled: Boolean = true,
    val lilithActionLog: List<com.atlascore.android.core.ai.LilithToolAuditEntry> = emptyList(),
    val lilithLowRiskAutoApproveToolIds: Set<String> = emptySet(),
    val lilithAdaptiveProfile: com.atlascore.android.core.ai.LilithAdaptiveProfileState = com.atlascore.android.core.ai.LilithAdaptiveProfileState()
)

data class HealthDeduction(
    val label: String,
    val fixHint: String,
    val points: Int
)

data class HealthReport(
    val score: Int,
    val explanation: String,
    val deductions: List<HealthDeduction>
)

data class ParityRow(
    val phase: String,
    val feature: String,
    val location: String,
    val webStatus: String,
    val apkStatus: String,
    val realPhoneStatus: String
)

enum class DiagnosticCheckStatus(val label: String) {
    OK("OK"),
    WARN("Aviso / OEM"),
    FAIL("Falló"),
    READ_ONLY("Solo lectura"),
    SKIPPED_RISK("Requiere confirmación")
}

data class DiagnosticCheckResult(
    val id: String,
    val label: String,
    val plainDescription: String,
    val beforeValue: String,
    val afterValue: String,
    val status: DiagnosticCheckStatus,
    val detail: String,
    val risk: RiskLevel = RiskLevel.SEGURO,
    val timestampIso: String = ""
)

object AtlasDefaults {
    const val GENESIS_HASH = "GENESIS_ATLAS_CORE_V2_9"

    /**
     * Computes proportional wm size + wm density for 100%, 85%, or 75% resolution scaling
     * while rounding dimensions to even integers and clamping DPI within safe bounds (160..640).
     */
    fun calculateProportionalScale(
        physicalWidth: Int,
        physicalHeight: Int,
        physicalDpi: Int,
        percent: Int
    ): DisplayScalePlan {
        val safeW = physicalWidth.coerceAtLeast(480)
        val safeH = physicalHeight.coerceAtLeast(800)
        val safeDpi = physicalDpi.coerceIn(160, 640)
        val safePct = when {
            percent <= 75 -> 75
            percent <= 85 -> 85
            else -> 100
        }
        if (safePct >= 100 || physicalWidth <= 0 || physicalHeight <= 0) {
            return DisplayScalePlan(
                targetWidth = safeW,
                targetHeight = safeH,
                targetDpi = safeDpi,
                percent = 100,
                wmSizeCommand = "wm size reset",
                wmDensityCommand = "wm density reset"
            )
        }
        val rawW = kotlin.math.round(safeW * (safePct / 100.0)).toInt()
        val rawH = kotlin.math.round(safeH * (safePct / 100.0)).toInt()
        val evenW = (rawW - (rawW % 2)).coerceIn(480, 2560)
        val evenH = (rawH - (rawH % 2)).coerceIn(800, 4096)
        val scaledDpi = kotlin.math.round(safeDpi * (safePct / 100.0)).toInt().coerceIn(160, 640)
        return DisplayScalePlan(
            targetWidth = evenW,
            targetHeight = evenH,
            targetDpi = scaledDpi,
            percent = safePct,
            wmSizeCommand = "wm size ${evenW}x${evenH}",
            wmDensityCommand = "wm density $scaledDpi"
        )
    }

    fun profileIdForAnimationScale(scale: Float): String = when {
        kotlin.math.abs(scale - 0.0f) < 0.03f -> "rendimiento"
        kotlin.math.abs(scale - 0.1f) < 0.03f -> "ahorro"
        kotlin.math.abs(scale - 0.2f) < 0.03f -> "diario"
        kotlin.math.abs(scale - 0.5f) < 0.03f -> "personalizado"
        else -> "equilibrado"
    }

    /**
     * Profile selection MUST remain durable: never overwrite the user's chosen profile
     * (Diario, Equilibrado, Ajuste automático, etc.) when probing system animation scales.
     */
    fun shouldSyncActiveProfileWithRealScale(@Suppress("UNUSED_PARAMETER") profileId: String): Boolean = false

    /**
     * Granular animation-scale adjustments MUST NOT overwrite the active preset profile
     * (e.g. Trabajo, Estudio, Noche) into Diario/Ahorro; they transition cleanly to "personalizado".
     */
    fun resolveProfileIdForGranularScale(targetProfileId: String?): String =
        targetProfileId ?: "personalizado"

    /**
     * Resolves the target animation scale for "Todo listo" strictly from the user's
     * active profile or explicit preferred scale — never imposing 0.5x.
     */
    fun resolveTodoListoTarget(state: AtlasPersistedState): AnimationScale {
        state.preferredAnimationScale?.let { return it }
        val profile = (builtInProfiles + state.customProfiles)
            .firstOrNull { it.id == state.activeProfileId }
        return profile?.animationScale ?: AnimationScale.X02
    }

    fun calculateHealthReport(snap: DeviceSnapshot): HealthReport {
        var score = 100
        val deductions = mutableListOf<HealthDeduction>()
        if (snap.tempCelsius >= 42f) {
            score -= 28
            deductions += HealthDeduction("Temperatura crítica (≥42 °C)", "Deja reposar el equipo; escrituras bloqueadas.", -28)
        } else if (snap.tempCelsius > 38f) {
            score -= 12
            deductions += HealthDeduction("Temperatura elevada (39–41 °C)", "fstrim e inferencia pesada en pausa.", -12)
        }
        if (snap.batteryPct in 1..20 && !snap.charging) {
            score -= 15
            deductions += HealthDeduction("Batería baja (${snap.batteryPct}%)", "Activa perfil Ahorro o conecta el cargador.", -15)
        }
        if (snap.ramTotalMb > 0) {
            val ramRatio = snap.ramUsedMb.toFloat() / snap.ramTotalMb.toFloat()
            if (ramRatio > 0.88f) {
                score -= 14
                deductions += HealthDeduction("RAM muy ocupada (${(ramRatio * 100).toInt()}%)", "Cierra apps pesadas en segundo plano.", -14)
            } else if (ramRatio > 0.78f) {
                score -= 6
                deductions += HealthDeduction("RAM moderada (${(ramRatio * 100).toInt()}%)", "Monitorea apps con autostart.", -6)
            }
        }
        if (snap.storageTotalGb > 0) {
            val diskRatio = snap.storageUsedGb.toFloat() / snap.storageTotalGb.toFloat()
            if (diskRatio > 0.90f) {
                score -= 14
                deductions += HealthDeduction("Almacenamiento casi lleno", "Libera espacio antes de ejecutar fstrim.", -14)
            } else if (diskRatio > 0.80f) {
                score -= 6
                deductions += HealthDeduction("Almacenamiento >80%", "Revisa descargas o archivos grandes.", -6)
            }
        }
        if (snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
            score -= 5
            deductions += HealthDeduction("Sin Shizuku autorizado", "Modo solo lectura UID 2000 activo.", -5)
        }
        val finalScore = score.coerceIn(0, 100)
        val explanation = if (deductions.isEmpty()) "Equilibrio térmico, memoria y energía óptimos."
        else deductions.joinToString(" · ") { it.label }
        return HealthReport(finalScore, explanation, deductions)
    }

    fun calculateHealthScore(snap: DeviceSnapshot): Pair<Int, String> {
        val r = calculateHealthReport(snap)
        return r.score to r.explanation
    }

    val factoryAllowlist = listOf(
        AllowlistRule("wl.anim_window", "settings put global", "window_animation_scale", "0.0 | 0.1 | 0.2 | 0.5 | 1.0", RiskLevel.SEGURO, true, "Escala de animación de ventanas con snapshot previo."),
        AllowlistRule("wl.anim_transition", "settings put global", "transition_animation_scale", "0.0 | 0.1 | 0.2 | 0.5 | 1.0", RiskLevel.SEGURO, true, "Escala de transición de pantallas."),
        AllowlistRule("wl.anim_animator", "settings put global", "animator_duration_scale", "0.0 | 0.1 | 0.2 | 0.5 | 1.0", RiskLevel.SEGURO, true, "Escala de duración de animadores."),
        AllowlistRule("wl.anim_get_global", "settings get global", "", "window/transition/animator_scale | wifi_scan_throttle_enabled | private_dns_mode | private_dns_specifier | disable_window_blurs | zen_mode | low_power | cached_apps_freezer | adaptive_battery_management_enabled", RiskLevel.SEGURO, true, "Lectura verificada de claves globales por shell UID 2000."),
        AllowlistRule("wl.settings_get_system", "settings get system", "", "screen_brightness | screen_brightness_mode | screen_off_timeout | show_touches | peak_refresh_rate | min_refresh_rate", RiskLevel.SEGURO, true, "Lectura de claves de pantalla/sistema permitidas."),
        AllowlistRule("wl.settings_get_secure", "settings get secure", "", "doze_always_on | night_display_activated | navigation_mode", RiskLevel.SEGURO, true, "Lectura de AOD, luz cálida y modo de navegación."),
        AllowlistRule("wl.settings_list", "settings list", "", "system | secure | global (solo lectura para Escáner OEM)", RiskLevel.SEGURO, true, "Lista claves de ajustes OEM para descubrimiento de tweaks ocultos."),
        AllowlistRule("wl.getprop_safe", "getprop", "", "debug.hwui.renderer | ro.hardware.egl | ro.hardware.vulkan | ro.product.cpu.abilist", RiskLevel.SEGURO, true, "Lectura segura de propiedades hardware/GPU."),
        AllowlistRule("wl.pidof_systemui", "pidof", "com.android.systemui", "(solo lectura)", RiskLevel.SEGURO, true, "Lectura real de PID SystemUI para verificación antes/después."),
        AllowlistRule("wl.get_standby_bucket", "am", "get-standby-bucket", "<paquete>", RiskLevel.SEGURO, true, "Lectura real de standby bucket para verificación."),
        AllowlistRule("wl.appops_get", "cmd appops", "get", "<paquete> (RUN_IN_BACKGROUND|RUN_ANY_IN_BACKGROUND)", RiskLevel.SEGURO, true, "Lectura real de App Ops para verificación."),
        AllowlistRule("wl.pm_list_disabled", "pm", "list packages -d", "(solo lectura)", RiskLevel.SEGURO, true, "Lista real de paquetes congelados para verificación."),
        AllowlistRule("wl.pm_list_all", "pm", "list packages", "(solo lectura | -3)", RiskLevel.SEGURO, true, "Respaldo Android 11+ para listar paquetes reales vía Shizuku UID 2000."),
        AllowlistRule("wl.wifi_throttle", "settings put global", "wifi_scan_throttle_enabled", "0 | 1", RiskLevel.SEGURO, true, "Limitación de escaneo Wi-Fi en segundo plano."),
        AllowlistRule("wl.window_blur", "settings put global", "disable_window_blurs", "0 | 1", RiskLevel.SEGURO, true, "Desactivar o activar desenfoque de ventanas."),
        AllowlistRule("wl.show_touches", "settings put system", "show_touches", "0 | 1", RiskLevel.SEGURO, true, "Indicador visual de toques en pantalla."),
        AllowlistRule("wl.pointer_location", "settings put system", "pointer_location", "0 | 1", RiskLevel.SEGURO, true, "Coordenadas y trazo de puntero en pantalla (Opciones de desarrollador)."),
        AllowlistRule("wl.stay_on_plugged", "settings put global", "stay_on_while_plugged_in", "0 | 3 | 7", RiskLevel.NORMAL, true, "Mantener pantalla activa mientras está cargando."),
        AllowlistRule("wl.force_rtl", "settings put global", "debug.force_rtl", "0 | 1", RiskLevel.NORMAL, true, "Forzar dirección de diseño derecha a izquierda."),
        AllowlistRule("wl.hwui_renderer", "setprop", "debug.hwui.renderer", "skiagl | skiavk | angle", RiskLevel.AVANZADO, true, "Motor de renderizado 2D HWUI (OpenGL ES / Vulkan / ANGLE)."),
        AllowlistRule("wl.accel_rotation", "settings put system", "accelerometer_rotation", "0 | 1", RiskLevel.SEGURO, true, "Alternar rotación automática."),
        AllowlistRule("wl.refresh_rate", "settings put system", "peak_refresh_rate", "60 | 90 | 120", RiskLevel.NORMAL, true, "Frecuencia máxima de pantalla según panel."),
        AllowlistRule("wl.min_refresh_rate", "settings put system", "min_refresh_rate", "60 | 90 | 120", RiskLevel.NORMAL, true, "Frecuencia mínima de pantalla (opcional según soporte LTPO/OEM)."),
        AllowlistRule("wl.statusbar_collapse", "cmd statusbar", "collapse", "(sin parámetros)", RiskLevel.SEGURO, true, "Contrae la cortina de notificaciones sin reiniciar SystemUI (alternativa segura sin root)."),
        AllowlistRule("wl.pm_grant_wss", "pm", "grant", "<paquete Atlas Core> android.permission.WRITE_SECURE_SETTINGS", RiskLevel.NORMAL, true, "Concede WRITE_SECURE_SETTINGS a Atlas Core desde Shizuku UID 2000."),
        AllowlistRule("wl.brightness_mode", "settings put system", "screen_brightness_mode", "0 (manual) | 1 (adaptativo)", RiskLevel.SEGURO, true, "Alternar brillo adaptativo/manual."),
        AllowlistRule("wl.brightness_level", "settings put system", "screen_brightness", "1..255", RiskLevel.SEGURO, true, "Nivel de brillo manual seguro."),
        AllowlistRule("wl.screen_timeout", "settings put system", "screen_off_timeout", "15000 | 30000 | 60000 | 120000 | 300000 | 600000", RiskLevel.SEGURO, true, "Tiempo de espera de pantalla."),
        AllowlistRule("wl.doze_aod", "settings put secure", "doze_always_on", "0 | 1", RiskLevel.NORMAL, true, "Always On Display reversible."),
        AllowlistRule("wl.night_display", "settings put secure", "night_display_activated", "0 | 1", RiskLevel.SEGURO, true, "Luz cálida / descanso visual."),
        AllowlistRule("wl.nav_mode", "settings put secure", "navigation_mode", "0 (3 botones) | 1 (2 botones) | 2 (gestos)", RiskLevel.NORMAL, true, "Modo de navegación reversible."),
        AllowlistRule("wl.private_dns_mode", "settings put global", "private_dns_mode", "off | opportunistic | hostname", RiskLevel.NORMAL, true, "Modo de DNS privado protegido."),
        AllowlistRule("wl.private_dns_specifier", "settings put global", "private_dns_specifier", "<hostname TLS válido>", RiskLevel.NORMAL, true, "Servidor DNS sobre TLS por perfil/situación."),
        AllowlistRule("wl.svc_toggle", "svc", "", "(wifi|data) (enable|disable)", RiskLevel.AVANZADO, true, "Reinicio controlado de Wi-Fi o datos móviles con confirmación."),
        AllowlistRule("wl.kill_all_bg", "am", "kill-all", "(sin parámetros)", RiskLevel.NORMAL, true, "Liberar apps en segundo plano sin tocar apps esenciales."),
        AllowlistRule("wl.am_force_stop", "am", "force-stop", "<paquete usuario no crítico>", RiskLevel.NORMAL, true, "Hibernación segura por paquete seleccionado en segundo plano."),
        AllowlistRule("wl.restart_systemui", "pkill", "-TERM com.android.systemui", "(sin parámetros; confirmación previa)", RiskLevel.AVANZADO, true, "Restablecer cortina y navegación sin reiniciar teléfono."),
        AllowlistRule("wl.standby_bucket", "am", "set-standby-bucket", "active | working_set | frequent | rare | restricted", RiskLevel.NORMAL, true, "Standby bucket reversible para Doze."),
        AllowlistRule("wl.game_mode", "cmd game", "mode", "(standard|performance|battery) <paquete>", RiskLevel.NORMAL, true, "GameManager oficial de Android."),
        AllowlistRule("wl.game_set", "cmd game", "set", "(--mode 1|2|3 | --fps ... | --downscale ...) <paquete>", RiskLevel.NORMAL, true, "Ajustar FPS y resolución en juegos (Android exige modo numérico: 1=estándar, 2=rendimiento, 3=batería)."),
        AllowlistRule("wl.dumpsys_game", "dumpsys", "game", "(solo lectura)", RiskLevel.SEGURO, true, "Lectura real del estado GameManager / game_overlay."),
        AllowlistRule("wl.dumpsys_gfxinfo", "dumpsys", "gfxinfo", "<paquete> framestats", RiskLevel.SEGURO, true, "Lectura real de frametimes y jank por paquete."),
        AllowlistRule("wl.surfaceflinger_timestats", "dumpsys", "SurfaceFlinger --timestats", "-clear -enable | -dump | -disable", RiskLevel.SEGURO, true, "Telemetría real de FPS presentados mediante SurfaceFlinger TimeStats (UID 2000)."),
        AllowlistRule("wl.device_config_game_overlay", "device_config", "put game_overlay", "<paquete> mode=2,downscaleFactor=...,fps=...", RiskLevel.NORMAL, true, "Downscale 3D y límite FPS nativo por paquete sin deformar UI (Android 12+)."),
        AllowlistRule("wl.device_config_game_overlay_del", "device_config", "delete game_overlay", "<paquete>", RiskLevel.SEGURO, true, "Elimina y revierte device_config game_overlay al salir de la partida."),
        AllowlistRule("wl.art_compile", "cmd package", "compile -m", "(speed-profile|everything) [-f] <paquete>", RiskLevel.AVANZADO, true, "Optimización ART bajo demanda por perfil o completa."),
        AllowlistRule("wl.bg_dexopt", "cmd package", "bg-dexopt-job", "(sin parámetros)", RiskLevel.AVANZADO, true, "Ejecutar trabajo ART bg-dexopt-job oficial de Android."),
        AllowlistRule("wl.wm_density", "wm", "density", "160..640 | reset", RiskLevel.NORMAL, true, "Densidad DPI reversible de pantalla proporcional."),
        AllowlistRule("wl.wm_size", "wm", "size", "reset | <ancho>x<alto>", RiskLevel.NORMAL, true, "Resolución reversible por sesión (Android 10-16)."),
        AllowlistRule("wl.cmd_power_fixed", "cmd power", "set-fixed-performance-mode-enabled", "true | false", RiskLevel.AVANZADO, true, "Modo de rendimiento sostenido sin root (Android 11+)."),
        AllowlistRule("wl.low_power", "settings put global", "low_power", "0 | 1", RiskLevel.NORMAL, true, "Ahorro de batería del sistema."),
        AllowlistRule("wl.adaptive_bat", "settings put global", "adaptive_battery_management_enabled", "0 | 1", RiskLevel.SEGURO, true, "Batería adaptativa del sistema."),
        AllowlistRule("wl.cached_freezer", "settings put global", "cached_apps_freezer", "enabled | disabled | device_default", RiskLevel.NORMAL, true, "Congelador nativo de procesos en caché (Android 11+)."),
        AllowlistRule("wl.pm_trim_caches", "pm", "trim-caches", "128M | 256M | 512M internal", RiskLevel.SEGURO, true, "Limpieza segura de cachés temporales del sistema."),
        AllowlistRule("wl.dnd_zen", "cmd notification", "set_dnd", "on | off | priority", RiskLevel.SEGURO, true, "Alternar No Molestar real durante sesiones de juego o estudio."),
        AllowlistRule("wl.doze_whitelist", "dumpsys", "deviceidle whitelist", "(lectura o (+|-)<paquete>)", RiskLevel.NORMAL, true, "Gestionar excepciones Doze por paquete."),
        AllowlistRule("wl.netpolicy_restrict", "cmd netpolicy", "", "(list restrict-background-blacklist | add/remove ... <uid>)", RiskLevel.AVANZADO, true, "Política de datos en segundo plano por UID."),
        AllowlistRule("wl.freeze_pkg", "pm", "disable-user --user 0", "<paquete no crítico>", RiskLevel.AVANZADO, true, "Congelación / debloat reversible usuario 0."),
        AllowlistRule("wl.unfreeze_pkg", "pm", "enable", "<paquete>", RiskLevel.NORMAL, true, "Reactivar paquete congelado."),
        AllowlistRule("wl.suspend_pkg", "cmd package", "suspend", "<paquete no crítico>", RiskLevel.AVANZADO, true, "Suspender paquete de usuario de forma reversible."),
        AllowlistRule("wl.unsuspend_pkg", "cmd package", "unsuspend", "<paquete>", RiskLevel.NORMAL, true, "Quitar suspensión de paquete."),
        AllowlistRule("wl.appops_bg", "cmd appops", "set", "<paquete> (RUN_IN_BACKGROUND|RUN_ANY_IN_BACKGROUND) (allow|ignore)", RiskLevel.AVANZADO, true, "Contención reversible por App Ops."),
        AllowlistRule("wl.fstrim", "sm", "fstrim", "(sin parámetros; temp ≤38 °C y batería ≥30% o carga)", RiskLevel.AVANZADO, true, "Mantenimiento TRIM de almacenamiento flash."),
        AllowlistRule("wl.device_config_lmkd", "device_config", "put", "lmkd_native", RiskLevel.EXPERTO, false, "Requiere root en la mayoría de OEMs (solo lectura UID 2000).")
    )

    val factoryBlacklist = listOf(
        BlacklistEntry("bl.systemui", "com.android.systemui", true, "Interfaz crítica del sistema."),
        BlacklistEntry("bl.telecom", "com.android.server.telecom", true, "Llamadas de emergencia y servicio telefónico."),
        BlacklistEntry("bl.settings", "com.android.settings", true, "Ajustes del sistema necesarios para recuperación."),
        BlacklistEntry("bl.talkback", "com.google.android.marvin.talkback", true, "Servicio de accesibilidad excluido por defecto."),
        BlacklistEntry("bl.shizuku", "moe.shizuku.privileged.api", true, "Puente de privilegios requerido para rollback."),
        BlacklistEntry("bl.atlas", "com.atlascore.android", true, "La propia aplicación Atlas Core está protegida contra congelado."),
        BlacklistEntry("bl.rm_rf", "rm -rf", false, "Eliminación recursiva sin snapshot prohibida por diseño.")
    )

    val builtInProfiles = listOf(
        AtlasProfile("diario", "Diario", "Animaciones 0.2x y equilibrio ágil diario.", AnimationScale.X02, true),
        AtlasProfile("jugar", "Jugar", "Animaciones 0.0x instantáneas, DND y 120 Hz.", AnimationScale.X00, true, dndEnabled = true, targetHzLabel = "120 Hz"),
        AtlasProfile("ahorro", "Ahorro", "Animaciones 0.1x y menor escaneo Wi-Fi.", AnimationScale.X01, true, targetHzLabel = "60 Hz"),
        AtlasProfile("equilibrado", "Equilibrado", "Escala estándar 1.0x de fábrica.", AnimationScale.X10, true),
        AtlasProfile("trabajo", "Trabajo", "0.2x fluido, sin interrupciones de fondo.", AnimationScale.X02, true),
        AtlasProfile("estudio", "Estudio", "0.2x, modo No Molestar y luz cálida.", AnimationScale.X02, true, dndEnabled = true, warmLightEnabled = true),
        AtlasProfile("viaje", "Viaje", "0.1x con enfoque de autonomía prolongada.", AnimationScale.X01, true, targetHzLabel = "60 Hz"),
        AtlasProfile("noche", "Noche", "0.1x, descanso visual cálido y bajo consumo.", AnimationScale.X01, true, dndEnabled = true, warmLightEnabled = true),
        AtlasProfile("privacidad", "Privacidad", "0.1x, DNS protegido y menor escaneo Wi-Fi.", AnimationScale.X01, true),
        AtlasProfile("rendimiento", "Rendimiento", "Animaciones 0.0x y máxima respuesta térmica.", AnimationScale.X00, true, targetHzLabel = "120 Hz"),
        AtlasProfile("personalizado", "Personalizado", "Respeta tu escala elegida (0.0x–1.0x).", AnimationScale.X02, true),
        AtlasProfile("modo_ia_lilith", "Ajuste automático", "Adapta algunos ajustes con reglas locales, dentro de límites seguros y con opción de revertir.", AnimationScale.X02, true, targetHzLabel = "90 Hz")
    )

    val defaultGames = listOf(
        GameEntry("com.activision.callofduty.shooter", "Call of Duty: Mobile", "Global", "performance", 1.0f, 120, AnimationScale.X02, "120 Hz", true),
        GameEntry("com.garena.game.codm", "Call of Duty: Mobile (Garena)", "SEA", "performance", 1.0f, 120, AnimationScale.X02, "120 Hz", true),
        GameEntry("com.tencent.ig", "PUBG Mobile", "Global", "performance", 0.9f, 90, AnimationScale.X02, "90 Hz", true),
        GameEntry("com.pubg.krmobile", "PUBG Mobile (KR)", "KR", "performance", 0.9f, 90, AnimationScale.X02, "90 Hz", true),
        GameEntry("com.miHoYo.GenshinImpact", "Genshin Impact", "Global", "performance", 0.85f, 60, AnimationScale.X02, "60 Hz", true),
        GameEntry("com.dts.freefireth", "Free Fire", "Global", "performance", 1.0f, 90, AnimationScale.X01, "90 Hz", true),
        GameEntry("com.dts.freefiremax", "Free Fire MAX", "Global", "performance", 0.9f, 90, AnimationScale.X01, "90 Hz", true),
        GameEntry("com.supercell.brawlstars", "Brawl Stars", "Global", "standard", 1.0f, 120, AnimationScale.X05, "120 Hz", false),
        GameEntry("com.mojang.minecraftpe", "Minecraft", "Global", "standard", 1.0f, 90, AnimationScale.X05, "90 Hz", false)
    )

    val defaultAutomationRules = listOf(
        AutomationRule("auto.low_bat", "Ahorro al bajar batería", TriggerType.BATERIA_BAJA, "20%", "ahorro", "Activar perfil Ahorro (0.1x)", true),
        AutomationRule("auto.high_temp", "Protección térmica", TriggerType.TEMPERATURA_ALTA, "40 °C", "ahorro", "Avisar y bajar carga a Ahorro", true),
        AutomationRule("auto.night", "Descanso nocturno", TriggerType.HORA_NOCTURNA, "23:00–07:00", "noche", "Activar perfil Noche con luz cálida", false)
    )

    val defaultContextualRules = listOf(
        ContextualRule(
            id = "ctx.power_connected_turbo",
            name = "Cargador conectado → Rendimiento térmico",
            trigger = ContextualTriggerKind.POWER_CONNECTED,
            enabled = false,
            actionProfileId = "equilibrado",
            note = "Cambia a perfil seguro al conectar corriente (evita sobrecalentamiento)."
        ),
        ContextualRule(
            id = "ctx.power_disconnected_save",
            name = "Cargador desconectado → Diario / Ahorro",
            trigger = ContextualTriggerKind.POWER_DISCONNECTED,
            enabled = false,
            actionProfileId = "diario",
            note = "Opcional: volver al perfil Diario al desconectar el cargador (desactivado por defecto para respetar tu perfil elegido)."
        ),
        ContextualRule(
            id = "ctx.pkg_replaced_auto_aot",
            name = "Auto-AOT tras actualización de juego",
            trigger = ContextualTriggerKind.PACKAGE_REPLACED,
            enabled = true,
            autoAotSpeedProfile = true,
            note = "Ejecuta cmd package compile -m speed-profile -f cuando se actualiza un juego registrado."
        )
    )

    val optionalAiRuntimes = listOf(
        AiRuntimeSpec("rt.atlas_tiny_mlp", "Atlas Neural Core (integrado)", "0 MB (nativo)", "< 4 MB RAM", "Apache-2.0", "integrado-sin-descarga", true),
        AiRuntimeSpec("rt.gemma_2b_int4", "Runtime local opcional (quantizado INT4)", "1.4 GB (solo bajo consentimiento)", "≥ 6 GB RAM recomendados", "Gemma Terms", "verificación-SHA256-requerida-al-descargar", false)
    )

    /**
     * All 10 declarative modules from the v2.2 master specification.
     */
    val declarativeModules = listOf(
        AtlasModuleSpec(
            id = "atlas.lmkd_zram_control", version = "1.0.2", title = "LMKd y zRAM",
            category = FeatureCategory.LABORATORIO, requiresUid2000 = true, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = true,
            preconditions = "OEM/SELinux debe permitir device_config", snapshotKeys = listOf("lmkd_native"),
            rollbackStrategy = "Restaurar valor original o mantener solo lectura",
            sha256Hint = "sha256:1f99...c012",
            note = "Experimental / solo lectura hasta demostrar efecto real en teléfono."
        ),
        AtlasModuleSpec(
            id = "atlas.animation_scale_override", version = "1.4.0", title = "Escalas de animación (3 claves)",
            category = FeatureCategory.OPTIMIZACION, requiresUid2000 = true, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = false,
            preconditions = "Shizuku UID 2000 o WRITE_SECURE_SETTINGS",
            snapshotKeys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale"),
            rollbackStrategy = "Reescribir 3 claves previas vía settings put global",
            sha256Hint = "sha256:a91c...f401"
        ),
        AtlasModuleSpec(
            id = "atlas.voice_noise_suppression", version = "1.0.0", title = "Supresión de ruido de voz",
            category = FeatureCategory.AUDIO, requiresUid2000 = false, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = true,
            preconditions = "NoiseSuppressor / AEC / AGC disponibles en hardware",
            snapshotKeys = listOf("audio.ns_enabled", "audio.aec_enabled", "audio.agc_enabled"),
            rollbackStrategy = "Liberar sesión de efectos nativos y restaurar estado",
            sha256Hint = "sha256:6b10...8a09",
            note = "Detección nativa real; exclusión de llamadas y accesibilidad. Experimental."
        ),
        AtlasModuleSpec(
            id = "atlas.audio_management", version = "1.0.0", title = "Gestión de audio (Dolby/EQ/BassBoost/Virtualizer)",
            category = FeatureCategory.AUDIO, requiresUid2000 = false, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = true,
            preconditions = "Salida activa compatible; excluye navegación/DND/llamadas",
            snapshotKeys = listOf("audio.eq_preset", "audio.bass_boost", "audio.virtualizer"),
            rollbackStrategy = "Snapshot atómico por salida activa",
            sha256Hint = "sha256:41dc...0e31",
            note = "Lectura real de salidas; efectos marcados experimentales hasta validar en OEM."
        ),
        AtlasModuleSpec(
            id = "atlas.audio_reverb", version = "1.0.0", title = "Reverb (Environmental / Preset)",
            category = FeatureCategory.AUDIO, requiresUid2000 = false, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = true,
            preconditions = "EnvironmentalReverb con respaldo PresetReverb",
            snapshotKeys = listOf("audio.reverb_preset"),
            rollbackStrategy = "Desactivar efecto y restaurar PresetReverb previo",
            sha256Hint = "sha256:72aa...5c44",
            note = "Excluye llamadas, accesibilidad, navegación y No Molestar."
        ),
        AtlasModuleSpec(
            id = "atlas.telemetry_touch_storage_suite", version = "1.2.0", title = "Telemetría, tacto y almacenamiento (fstrim)",
            category = FeatureCategory.ALMACENAMIENTO, requiresUid2000 = true, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = false,
            preconditions = "fstrim exige ≤38 °C y batería ≥30% o cargando",
            snapshotKeys = listOf("wifi_scan_throttle_enabled", "show_touches"),
            rollbackStrategy = "Revertir claves táctiles/red; fstrim es idempotente",
            sha256Hint = "sha256:88a1...4d00"
        ),
        AtlasModuleSpec(
            id = "atlas.autostart_boot_audit", version = "1.0.5", title = "Auditoría de autostart (BOOT_COMPLETED)",
            category = FeatureCategory.APPS, requiresUid2000 = false, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = false,
            preconditions = "PackageManager (sin permisos invasivos)",
            snapshotKeys = listOf("audit.boot_receivers"),
            rollbackStrategy = "Solo lectura / exclusión crítica garantizada",
            sha256Hint = "sha256:2f77...b801"
        ),
        AtlasModuleSpec(
            id = "atlas.trigger_engine", version = "1.1.0", title = "Motor de disparadores (histéresis 120 s)",
            category = FeatureCategory.AUTOMATIZACION, requiresUid2000 = false, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = false,
            preconditions = "Histéresis 120 s + pausa global + paso por AllowlistExecutor",
            snapshotKeys = listOf("triggers.rules", "triggers.last_epoch"),
            rollbackStrategy = "Pausa global o restauración de perfil anterior",
            sha256Hint = "sha256:9d50...13fe"
        ),
        AtlasModuleSpec(
            id = "atlas.doze_wakelock_control", version = "1.1.4", title = "Doze y wakelocks (dumpsys / App Ops)",
            category = FeatureCategory.BATERIA, requiresUid2000 = true, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = false,
            preconditions = "Excluye mensajería, telefonía y accesibilidad activa",
            snapshotKeys = listOf("doze.standby_bucket", "appops.run_in_bg"),
            rollbackStrategy = "Restaurar standby bucket y App Ops allow",
            sha256Hint = "sha256:7f02...31aa",
            note = "dumpsys deviceidle/power/batterystats exige UID 2000."
        ),
        AtlasModuleSpec(
            id = "atlas.permission_sensor_audit", version = "1.3.0", title = "Auditoría de permisos y sensores",
            category = FeatureCategory.SEGURIDAD, requiresUid2000 = false, readOnlyFallback = true,
            reversible = true, thermalLevel = ThermalZone.NORMAL, experimental = false,
            preconditions = "PackageManager y SensorManager",
            snapshotKeys = listOf("audit.dangerous_perms", "audit.sensors"),
            rollbackStrategy = "Solo lectura sin modificaciones",
            sha256Hint = "sha256:5b21...e702"
        )
    )

    val parityMatrixV402 = listOf(
        ParityRow("v4.1.0 CI Firma Verificada", "Workflow fail-closed: exige 4 secretos RELEASE_* (mapeados a ATLAS_RELEASE_*), rechaza unsigned, verifica firma con apksigner y badging (4100/4.1.0) con aapt2/aapt, publica .apk + .sha256", "Build / CI", "N/A (solo APK)", "Real (Actions v4.1.0)", "Secretos cargados"),
        ParityRow("v4.0.2 Auditoría Pública", "Tabla de paridad colapsable (oculta por defecto, preferencia persistida) y exportable desde Diagnóstico sin datos sensibles", "Sistema / Diagnóstico", "Real (acordeón + export)", "Real (Compose + SharedPrefs)", "Pendiente validar"),
        ParityRow("v4.0.2 Auditoría Pública", "HUD flotante con respeto de safe-area / status_bar_height, posición inicial bajo el header y límites de arrastre seguros", "Herramientas / HUD", "Real (clamp header + z-index)", "Real (AtlasOverlayService)", "Pendiente validar"),
        ParityRow("v4.0.2 Auditoría Pública", "Firma release estable sin fallback debug.keystore (env vars CI ATLAS_RELEASE_*), .gitignore endurecido y guía docs/SIGNING_AND_RELEASE.md", "Build / CI", "N/A (solo APK)", "Real (Gradle + Actions)", "Secretos cargados"),
        ParityRow("v4.0.2 Auditoría Pública", "Política de privacidad (PRIVACY.md + vista en app), avisos de riesgo Shizuku/UID 2000, CHANGELOG.md y comprobador real GitHub Releases", "Sistema / Repo", "Real (fetch HTTPS)", "Real (UpdateChecker HTTPS)", "Pendiente validar"),
        ParityRow("v4.0.2 Auditoría Pública", "Telemetría inicial honesta sin datos falsos (N/D / Simulado explícito) y temas claros con contraste WCAG AA (≥4.5:1)", "Global / Temas", "Real (null + WCAG AA)", "Real (ThemeEngine WCAG AA)", "Pendiente validar"),
        ParityRow("v4.0.1 Fix CI #20", "Alineación a la firma real de ShizukuBridge() (0 args) y executeViaUserServiceOrShell(argv: List<String>) en ContextualAutomationReceiver y OemSettingsScanner", "Automatización / OEM", "N/A (solo Kotlin)", "Real (firma verificada)", "Pendiente validar")
    )

    val parityMatrixV400 = listOf(
        ParityRow("v4.0.0 Apex Singularity", "Motor de Temas Material 3 Expressive: Material You + 4 paletas curadas (Apex Cyber, Emerald Pulse, Solar Flare, Monochrome Pro), OLED #000000 y acento adaptativo", "Global / Sistema", "1:1 Exacto", "Real (ThemeEngine + Compose)", "Pendiente validar"),
        ParityRow("v4.0.0 Apex Singularity", "FloatingNavBar cápsula translúcida (4 destinos: Panel, Juegos, Herramientas Bento Grid, Centro Core con Segmented Buttons)", "Global", "1:1 Exacto", "Real (Compose Spring + Haptics)", "Pendiente validar"),
        ParityRow("v4.0.0 Apex Singularity", "Agente IA Autónomo (ApexAiAgent + AgentToolRegistry 16 tools + GeminiAgentClient + OfflineRuleAndLlmEngine + 3 niveles autonomía)", "Centro Core / Agente IA", "1:1 Exacto (Offline Parser)", "Real (Keystore + Allowlist)", "Pendiente validar"),
        ParityRow("v4.0.0 Apex Singularity", "Tienda de Módulos v4.0 + docs/modules.json (6 packs curados con SHA-256 real + importación/exportación JSON verificada)", "Centro Core / Módulos", "1:1 Exacto (Web Crypto SHA-256)", "Real (DefaultModuleCatalog)", "Pendiente validar"),
        ParityRow("v4.0.0 Apex Singularity", "Benchmarks Post-Partida (SessionBenchmarkStore: avg FPS, 1% Low, pico térmico, Δ batería) + Escáner OEM (settings list)", "Juegos / Herramientas", "1:1 Exacto", "Real (Store + ShizukuBridge)", "Pendiente validar"),
        ParityRow("v4.0.0 Apex Singularity", "Automatización contextual (ContextualAutomationReceiver: cargador + Auto-AOT PACKAGE_REPLACED) y APK Release firmado en CI/CD", "Herramientas / CI", "Espejo honesto", "Real (Receiver + R8 Release)", "Pendiente validar")
    )

    val parityMatrixV310 = listOf(
        ParityRow("v3.1.0 Apex Ultra", "Telemetría real de FPS cuadro a cuadro (SurfaceFlingerFpsProbe --timestats) con degradación limpia a Hz del Display", "Herramientas / HUD", "1:1 Exacto (FPS reales)", "Real (TimeStats UID 2000)", "Pendiente validar"),
        ParityRow("v3.1.0 Apex Ultra", "Game Interventions nativas (device_config put game_overlay + rollback delete) sin deformar UI, con respaldo automático wm size", "Juegos / Pantalla", "1:1 Exacto", "Real (Allowlist + EffectVerifier)", "Pendiente validar"),
        ParityRow("v3.1.0 Apex Ultra", "Optimización AOT bajo demanda (cmd package compile -m speed-profile/everything -f) + hibernación suave Standby Buckets & AppOps", "Juegos / Sistema", "1:1 Exacto", "Real (Coordinator + Journal)", "Pendiente validar"),
        ParityRow("v3.1.0 Apex Ultra", "Red Wi-Fi Baja Latencia (WifiLock WIFI_MODE_FULL_LOW_LATENCY) + Bloqueo DND nativo (NotificationPolicyController) con rollback exacto", "Juegos / Red / Audio", "1:1 Exacto", "Real (WifiManager + DND API)", "Pendiente validar"),
        ParityRow("v3.1.0 Apex Ultra", "Protección anti-quemado OLED (PixelShiftCalculator ±2 px cada 45 s) en píldora HUD y Mira Táctica", "Herramientas / HUD", "1:1 Exacto", "Real (WindowManager Shift)", "Pendiente validar"),
        ParityRow("v3.1.0 Apex Ultra", "Quick Settings Tiles nativos (ApexModeTileService + HudOverlayTileService) registrados con BIND_QUICK_SETTINGS_TILE", "Sistema / Tiles", "Espejo informativo", "Real (TileService Android)", "Pendiente validar")
    )

    val parityMatrixV300 = listOf(
        ParityRow("v3.0.0 Apex Engine", "Detección Zero-Touch (GameDetectorAccessibilityService) con canRetrieveWindowContent=false + BootRecoveryReceiver", "Juegos / Automatización", "1:1 Exacto", "Real (Accessibility + Boot)", "Pendiente validar"),
        ParityRow("v3.0.0 Apex Engine", "Shizuku UserService AIDL (IAtlasShellService + AtlasShellUserService UID 2000) con validación AllowlistExecutor", "Sistema / Seguridad", "Espejo honesto", "Real (Binder AIDL + ProGuard)", "Pendiente validar"),
        ParityRow("v3.0.0 Apex Engine", "Escalado proporcional wm size + wm density (100% / 85% / 75%) con rollback exacto", "Juegos / Pantalla", "1:1 Exacto", "Real (Allowlist + Coordinator)", "Pendiente validar"),
        ParityRow("v3.0.0 Apex Engine", "HUD flotante en vivo Jetpack Compose (AtlasOverlayService specialUse + píldora/panel) + Mira Táctica FLAG_NOT_TOUCHABLE", "Herramientas / HUD", "1:1 Exacto (Preview interactivo)", "Real (WindowManager Compose)", "Pendiente validar"),
        ParityRow("v3.0.0 Apex Engine", "Firewall VPN local sin root (GameFirewallVpnService 10.0.0.2/32) + Lista de Hibernación Segura (am force-stop)", "Herramientas / Red", "1:1 Exacto", "Real (VpnService + Allowlist)", "Pendiente validar"),
        ParityRow("v3.0.0 Apex Engine", "ThermalGuard reactivo (>41 °C degradar a Equilibrado, >44 °C rollback preventivo automático)", "Seguridad / HUD", "1:1 Exacto", "Real (ThermalGuard + JUnit)", "Pendiente validar")
    )

    val parityMatrixV291 = listOf(
        ParityRow("v2.9.5 Fix CI #15", "Tests alineados a firma real validate(allowlist=...) y aserción numérica --mode 2 en V29RealDeviceFixesTest", "Tests / Seguridad", "1:1 Exacto", "Real (14 suites JVM auditadas)", "Pendiente validar"),
        ParityRow("v2.9.4 Fix CI #14", "EncryptedJournalStore.saveListAtomic alineado a retorno Unit (bloque explícito con Dispatchers.IO + Mutex + atomicWrite)", "Diario", "1:1 Exacto", "Real (override verificado)", "Pendiente validar"),
        ParityRow("v2.9.3 Fix CI #13", "Tipos reales JournalRepository (core.data) y GameMode (core.model) usados por producción y tests + V293JournalAndGameModeTest", "Diario / Juegos", "1:1 Exacto", "Real (Producción + JUnit)", "Pendiente validar"),
        ParityRow("v2.9.2 Fix Diario (CI #12)", "clearAll real en EncryptedJournalStore (Mutex) y AtlasViewModel + alias clearEntriesOnly / clearJournalOnly", "Diario", "1:1 Exacto", "Real (clearAll + clearEntriesOnly)", "Pendiente validar"),
        ParityRow("v2.9.1 Diario y Diagnóstico", "Botón Limpiar diario con confirmación y exportar antes (solo registros, no snapshot/claves)", "Diario", "1:1 Exacto", "Real (clearAll)", "Pendiente validar"),
        ParityRow("v2.9.1 Diario y Diagnóstico", "Botón Prueba / Diagnóstico seguro con antes/después, causa exacta y reporte redactado", "Inicio / Diario", "1:1 Exacto", "Real (sin tocar DNS/perfil)", "Pendiente validar"),
        ParityRow("v2.9.1 Correcciones video", "Game Intervention --mode numérico (1/2/3) evitando NumberFormatException performance", "Juegos", "1:1 Exacto", "Real (Allowlist + VM)", "Pendiente validar"),
        ParityRow("v2.9.1 Correcciones video", "ART bg-dexopt timeout extendido (90 s) y mensaje honesto si continúa en segundo plano", "Herramientas", "Espejo honesto", "Real (ShizukuBridge)", "Pendiente validar"),
        ParityRow("v2.9.1 Correcciones video", "Protección DNS privado: nunca cambia a automático sin confirmar y rollback real previo", "Herramientas", "1:1 Exacto", "Real (EffectVerifier)", "Pendiente validar"),
        ParityRow("v2.9.1 Correcciones video", "Temas claros realmente claros + modo Auto respetando sistema/hora", "Sistema", "1:1 Exacto", "Real (setTheme + Resolver)", "Pendiente validar"),
        ParityRow("v2.9.1 Correcciones video", "Auditoría Standby con antes/después honesto, Hz LTPO honesto, SystemUI alternativa y listas simples", "Global", "1:1 Exacto", "Real (Compose + VM)", "Pendiente validar")
    )

    val parityMatrixV29 = listOf(
        ParityRow("v2.9 Pruebas reales + No-Root", "Visibilidad paquetes Android 11+ (queries + QUERY_ALL_PACKAGES + Shizuku pm list)", "Juegos / Auditoría", "Espejo honesto", "Real (PM + Shizuku)", "Pendiente validar"),
        ParityRow("v2.9 Pruebas reales + No-Root", "Juegos personalizados validados contra PackageManager (solo accionables si instalados)", "Juegos", "1:1 Exacto", "Real (isPackageInstalled)", "Pendiente validar"),
        ParityRow("v2.9 Pruebas reales + No-Root", "Escala granular → Personalizado sin sobrescribir perfiles ni otros ajustes", "Inicio / Optimizar", "1:1 Exacto", "Real (AtlasViewModel)", "Pendiente validar"),
        ParityRow("v2.9 Pruebas reales + No-Root", "Encabezado Buscar / Todo listo limpio sin solapamiento de HUD ni barra estado", "Global / Juegos", "1:1 Exacto", "Real (Compose Scaffold)", "Pendiente validar"),
        ParityRow("v2.9 Pruebas reales + No-Root", "Game Intervention (cmd game set --fps --downscale) + gfxinfo framestats + Auto-reparación", "Juegos", "Espejo honesto", "Real (UID 2000)", "Pendiente validar"),
        ParityRow("v2.9 Pruebas reales + No-Root", "cached_apps_freezer, fixed-performance, trim-caches, Doze whitelist, netpolicy y Modo Banco", "Herramientas / Auditoría", "Espejo honesto", "Real (P-S-E-V-J)", "Pendiente validar")
    )

    val parityMatrixV28 = listOf(
        ParityRow("v2.8 Honor/MagicOS", "Verificación real Blur (WindowManager.isCrossWindowBlurEnabled)", "Herramientas", "Espejo", "Real (EffectVerifier)", "Pendiente validar"),
        ParityRow("v2.8 Honor/MagicOS", "Verificación real Hz (Display.refreshRate + supportedModes)", "Herramientas", "Espejo", "Real (EffectVerifier)", "Pendiente validar"),
        ParityRow("v2.8 Honor/MagicOS", "SystemUI honesto (exit=1 → Requiere root) + cmd statusbar collapse", "Herramientas", "Espejo", "Real (sin falsos OK)", "Pendiente validar"),
        ParityRow("v2.8 Honor/MagicOS", "Guía WRITE_SECURE_SETTINGS (1 toque Shizuku + comando ADB)", "Inicio / Sistema", "N/A", "Real (Clipboard + pm grant)", "Pendiente validar"),
        ParityRow("v2.8 Honor/MagicOS", "Puentes oficiales Shizuku (Play/GitHub) y Dhizuku (GitHub)", "Inicio / Sistema", "Real (guías)", "Real (PackageManager + Binder)", "Pendiente validar"),
        ParityRow("v2.8 Honor/MagicOS", "Alternativa Accesibilidad / Ajustes pantalla sin root", "Herramientas", "N/A", "Real (Intents nativos)", "Pendiente validar"),
        ParityRow("v2.8 Honor/MagicOS", "Etiqueta honesta «Requiere root» donde OEM/Android bloquea", "Global", "Espejo", "Real", "Pendiente validar")
    )

    val parityMatrixV27 = parityMatrixV28
    val parityMatrixV26 = parityMatrixV28
    val parityMatrixV25 = parityMatrixV28
    val parityMatrixV24 = parityMatrixV28
}
